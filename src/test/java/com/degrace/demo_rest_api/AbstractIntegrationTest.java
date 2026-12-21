// Package racine : classe de base commune aux tests d'intégration
package com.degrace.demo_rest_api;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Classe de base commune à tous les tests d'intégration.
 * <p>
 * Principes retenus :
 * <ul>
 *   <li>{@code @SpringBootTest} démarre le contexte complet (services, sécurité, JPA, Flyway, seed) ;</li>
 *   <li>{@code @AutoConfigureMockMvc} fournit un {@link MockMvc} qui traverse toute la chaîne
 *       Spring MVC et les filtres de sécurité, sans ouvrir de port réseau ;</li>
 *   <li>{@code @ActiveProfiles("test")} cible la base dédiée {@code demo_rest_api_test}
 *       (voir {@code application-test.properties}) : la base de développement n'est jamais touchée ;</li>
 *   <li>{@code @Transactional} exécute chaque test dans une transaction annulée à la fin
 *       (rollback) : les données du seed restent intactes d'un test à l'autre.</li>
 * </ul>
 * Les connexions passent par la vraie API d'authentification (pas de contournement du filtre JWT),
 * ce qui vérifie aussi le câblage complet sécurité / base de données.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class AbstractIntegrationTest {

    // Comptes de démonstration créés par le seed (profil test uniquement)
    protected static final String EMAIL_ADMIN = "admin@degrace.dev";
    protected static final String MOT_DE_PASSE_ADMIN = "Admin@123!";
    protected static final String EMAIL_GESTIONNAIRE = "gestionnaire@degrace.dev";
    protected static final String MOT_DE_PASSE_GESTIONNAIRE = "Gestion@123!";
    protected static final String EMAIL_LECTEUR = "lecteur@degrace.dev";
    protected static final String MOT_DE_PASSE_LECTEUR = "Lecteur@123!";

    // Client HTTP simulé traversant les filtres (RequestIdFilter, Spring Security...) puis Spring MVC
    @Autowired
    protected MockMvc mockMvc;

    // Sérialiseur / désérialiseur JSON de Spring Boot 4 (Jackson 3)
    @Autowired
    protected ObjectMapper objectMapper;

    // Contexte de persistance JPA partagé par la transaction de test
    @PersistenceContext
    protected EntityManager entityManager;

    // Jetons d'accès des comptes de démonstration, mis en cache pour toute la JVM de test.
    // Un JWT est sans état : le filtre recharge l'utilisateur en base à chaque requête, donc
    // un jeton reste valable même si la transaction qui a servi à le créer a été annulée.
    private static String jetonAdmin;
    private static String jetonGestionnaire;
    private static String jetonLecteur;

    // Construit la valeur de l'en-tête Authorization pour un jeton d'accès
    protected static String bearer(String jeton) {
        return "Bearer " + jeton;
    }

    // Extrait l'arbre JSON d'une réponse MockMvc (décodage systématique en UTF-8)
    protected JsonNode json(MvcResult resultat) throws Exception {
        return objectMapper.readTree(resultat.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /**
     * Vide le contexte de persistance JPA après avoir écrit les modifications en base.
     * <p>
     * En production, chaque requête HTTP a sa propre transaction et donc un contexte neuf.
     * Dans un test {@code @Transactional}, toutes les requêtes partagent le même contexte :
     * sans ce vidage, une entité déjà chargée pourrait rester en mémoire avec un état périmé
     * après une mise à jour groupée (ex. révocation de jetons), ce qui masquerait le comportement
     * réel de la requête suivante.
     */
    protected void viderContexteJpa() {
        entityManager.flush();
        entityManager.clear();
    }

    // Appelle le vrai endpoint de connexion et retourne la réponse JSON complète
    protected JsonNode connecter(String email, String motDePasse) throws Exception {
        String corps = objectMapper.writeValueAsString(Map.of("email", email, "motDePasse", motDePasse));
        MvcResult resultat = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andExpect(status().isOk())
                .andReturn();
        return json(resultat);
    }

    // Jeton d'accès du compte ADMIN (seed)
    protected String jetonAdmin() throws Exception {
        if (jetonAdmin == null) {
            jetonAdmin = connecter(EMAIL_ADMIN, MOT_DE_PASSE_ADMIN).get("accessToken").asString();
        }
        return jetonAdmin;
    }

    // Jeton d'accès du compte GESTIONNAIRE (seed)
    protected String jetonGestionnaire() throws Exception {
        if (jetonGestionnaire == null) {
            jetonGestionnaire = connecter(EMAIL_GESTIONNAIRE, MOT_DE_PASSE_GESTIONNAIRE).get("accessToken").asString();
        }
        return jetonGestionnaire;
    }

    // Jeton d'accès du compte LECTEUR (seed)
    protected String jetonLecteur() throws Exception {
        if (jetonLecteur == null) {
            jetonLecteur = connecter(EMAIL_LECTEUR, MOT_DE_PASSE_LECTEUR).get("accessToken").asString();
        }
        return jetonLecteur;
    }

    // Inscrit un nouveau compte public (rôle LECTEUR) et retourne la réponse d'authentification
    protected JsonNode inscrire(String email, String motDePasse) throws Exception {
        String corps = """
                {"nom":"Test","prenom":"Utilisateur","email":"%s","motDePasse":"%s","confirmationMotDePasse":"%s"}
                """.formatted(email, motDePasse, motDePasse);
        MvcResult resultat = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andExpect(status().isCreated())
                .andReturn();
        return json(resultat);
    }

    // Crée un article via l'API (compte fourni) et retourne son identifiant
    protected long creerArticle(String jeton, String libelle, String prix, int stock, String categorie) throws Exception {
        String corps = """
                {"libelle":"%s","description":"Article de test","poids":0.5,"prix":%s,"stock":%d,"categorie":"%s"}
                """.formatted(libelle, prix, stock, categorie);
        MvcResult resultat = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andExpect(status().isCreated())
                .andReturn();
        return json(resultat).get("id").asLong();
    }

    // Crée un client non VIP via l'API (compte fourni) et retourne son identifiant
    protected long creerClient(String jeton, String email) throws Exception {
        String corps = """
                {"nom":"Test","prenom":"Client","email":"%s","telephone":"0600000000","adresse":"Rue de test","vip":false}
                """.formatted(email);
        MvcResult resultat = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corps))
                .andExpect(status().isCreated())
                .andReturn();
        return json(resultat).get("id").asLong();
    }
}
