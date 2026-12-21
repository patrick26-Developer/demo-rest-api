// Package racine : tests d'intégration de l'authentification, des jetons et de la sécurité
package com.degrace.demo_rest_api;

import com.degrace.demo_rest_api.entities.RefreshToken;
import com.degrace.demo_rest_api.repository.RefreshTokenRepository;
import com.degrace.demo_rest_api.service.RefreshTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration de l'authentification et de la sécurité :
 * connexion des comptes du seed, inscription publique, rotation et détection de
 * réutilisation des jetons de rafraîchissement, déconnexion, changement de mot de passe,
 * contrôle d'accès par permissions (RBAC), CORS, accueil et santé.
 */
class AuthSecuriteIntegrationTest extends AbstractIntegrationTest {

    // Repository des jetons de rafraîchissement (vérification du stockage haché)
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    // Construit le corps JSON d'une demande d'inscription publique
    private static String corpsInscription(String email, String motDePasse, String confirmation) {
        return """
                {"nom":"Nouveau","prenom":"Lecteur","email":"%s","telephone":"0600000000",
                 "motDePasse":"%s","confirmationMotDePasse":"%s"}
                """.formatted(email, motDePasse, confirmation);
    }

    @Test
    void connexion_des_trois_comptes_seed_retourne_jetons_et_permissions() throws Exception {
        record CompteAttendu(String email, String motDePasse, String role, int permissions) {
        }
        List<CompteAttendu> comptes = List.of(
                new CompteAttendu(EMAIL_ADMIN, MOT_DE_PASSE_ADMIN, "ADMIN", 19),
                new CompteAttendu(EMAIL_GESTIONNAIRE, MOT_DE_PASSE_GESTIONNAIRE, "GESTIONNAIRE", 17),
                new CompteAttendu(EMAIL_LECTEUR, MOT_DE_PASSE_LECTEUR, "LECTEUR", 4));

        for (CompteAttendu compte : comptes) {
            JsonNode reponse = connecter(compte.email(), compte.motDePasse());

            // Jetons émis : JWT d'accès (15 minutes) + jeton de rafraîchissement opaque
            assertThat(reponse.get("tokenType").asString()).isEqualTo("Bearer");
            assertThat(reponse.get("accessToken").asString()).isNotBlank();
            assertThat(reponse.get("refreshToken").asString()).isNotBlank();
            assertThat(reponse.get("expiresIn").asLong()).isEqualTo(900L);

            // Profil : rôles et permissions effectives, jamais le mot de passe
            JsonNode utilisateur = reponse.get("utilisateur");
            assertThat(utilisateur.get("email").asString()).isEqualTo(compte.email());
            assertThat(utilisateur.get("actif").asBoolean()).isTrue();
            assertThat(utilisateur.has("motDePasse")).isFalse();
            assertThat(utilisateur.get("roles").size()).isEqualTo(1);
            assertThat(utilisateur.get("roles").get(0).get("nom").asString()).isEqualTo(compte.role());
            assertThat(utilisateur.get("permissions").size()).isEqualTo(compte.permissions());
        }
    }

    @Test
    void connexion_echouee_mauvais_mot_de_passe_ou_email_inconnu_message_identique() throws Exception {
        // Mauvais mot de passe sur un compte existant
        MvcResult mauvaisMotDePasse = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", EMAIL_ADMIN, "motDePasse", "Mauvais@123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
        JsonNode erreurMotDePasse = json(mauvaisMotDePasse);
        assertThat(erreurMotDePasse.get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");

        // Email inconnu : même code, même message (aucune info sur l'existence du compte)
        MvcResult emailInconnu = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "inconnu@example.cg", "motDePasse", "Mauvais@123"))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        JsonNode erreurEmail = json(emailInconnu);

        assertThat(erreurEmail.get("code").asString()).isEqualTo(erreurMotDePasse.get("code").asString());
        assertThat(erreurEmail.get("detail").asString())
                .isEqualTo(erreurMotDePasse.get("detail").asString())
                .isEqualTo("Email ou mot de passe incorrect, ou compte désactivé.");
    }

    @Test
    void connexion_invalide_renvoie_400_avec_erreurs_par_champ() throws Exception {
        MvcResult resultat = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pas-un-email\",\"motDePasse\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode erreur = json(resultat);
        assertThat(erreur.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreur.get("detail").asString())
                .isEqualTo("Un ou plusieurs champs de la requête sont invalides.");
        assertThat(erreur.get("erreurs").has("email")).isTrue();
        assertThat(erreur.get("erreurs").has("motDePasse")).isTrue();
    }

    @Test
    void profil_moi_retourne_les_droits_de_l_utilisateur_connecte() throws Exception {
        // Compte LECTEUR : 4 permissions de lecture
        JsonNode profilLecteur = json(mockMvc.perform(get("/api/v1/auth/moi")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonLecteur())))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(profilLecteur.get("email").asString()).isEqualTo(EMAIL_LECTEUR);
        assertThat(profilLecteur.get("roles").size()).isEqualTo(1);
        assertThat(profilLecteur.get("roles").get(0).get("nom").asString()).isEqualTo("LECTEUR");
        assertThat(profilLecteur.get("permissions").size()).isEqualTo(4);
        assertThat(profilLecteur.has("motDePasse")).isFalse();

        // Compte ADMIN : toutes les permissions
        JsonNode profilAdmin = json(mockMvc.perform(get("/api/v1/auth/moi")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(profilAdmin.get("email").asString()).isEqualTo(EMAIL_ADMIN);
        assertThat(profilAdmin.get("roles").get(0).get("nom").asString()).isEqualTo("ADMIN");
        assertThat(profilAdmin.get("permissions").size()).isEqualTo(19);
    }

    @Test
    void requete_sans_jeton_renvoie_401_problemdetail_avec_x_request_id() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/v1/articles"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().exists("X-Request-Id"))
                .andReturn();

        // L'identifiant de requête généré est un UUID et se retrouve dans le corps et l'en-tête
        String requestId = resultat.getResponse().getHeader("X-Request-Id");
        assertThat(requestId).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

        JsonNode erreur = json(resultat);
        assertThat(erreur.get("status").asInt()).isEqualTo(401);
        assertThat(erreur.get("type").asString()).isEqualTo("about:blank");
        assertThat(erreur.get("title").asString()).isEqualTo("Authentification requise");
        assertThat(erreur.get("code").asString()).isEqualTo("NON_AUTHENTIFIE");
        assertThat(erreur.get("instance").asString()).isEqualTo("/api/v1/articles");
        assertThat(erreur.get("requestId").asString()).isEqualTo(requestId);
        assertThat(Instant.parse(erreur.get("timestamp").asString())).isNotNull();
    }

    @Test
    void x_request_id_fourni_par_le_client_est_respecte() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/actuator/health")
                        .header("X-Request-Id", "client-trace-12345"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "client-trace-12345"))
                .andReturn();

        assertThat(json(resultat).get("status").asString()).isEqualTo("UP");
    }

    @Test
    void jeton_jwt_invalide_ou_malforme_renvoie_401() throws Exception {
        String jetonAdmin = jetonAdmin();
        // Signature altérée : le jeton n'est plus vérifiable
        String signatureAlteree = jetonAdmin.substring(0, jetonAdmin.lastIndexOf('.') + 1) + "signature-invalide";

        for (String entete : List.of("Bearer jeton.invalide.abc", "Bearer ", "Basic abc", "Bearer " + signatureAlteree)) {
            MvcResult resultat = mockMvc.perform(get("/api/v1/articles")
                            .header(HttpHeaders.AUTHORIZATION, entete))
                    .andExpect(status().isUnauthorized())
                    .andReturn();
            assertThat(json(resultat).get("code").asString()).isEqualTo("NON_AUTHENTIFIE");
        }
    }

    @Test
    void inscription_publique_cree_un_lecteur_et_connecte_immediatement() throws Exception {
        String email = "nouveau.lecteur@example.cg";
        MvcResult resultat = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsInscription(email, "Test@1234", "Test@1234")))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode reponse = json(resultat);
        String jeton = reponse.get("accessToken").asString();
        assertThat(jeton).isNotBlank();
        assertThat(reponse.get("refreshToken").asString()).isNotBlank();
        assertThat(reponse.get("tokenType").asString()).isEqualTo("Bearer");

        // Le rôle attribué est toujours LECTEUR (jamais choisi par le client)
        JsonNode utilisateur = reponse.get("utilisateur");
        assertThat(utilisateur.get("email").asString()).isEqualTo(email);
        assertThat(utilisateur.get("actif").asBoolean()).isTrue();
        assertThat(utilisateur.get("roles").size()).isEqualTo(1);
        assertThat(utilisateur.get("roles").get(0).get("nom").asString()).isEqualTo("LECTEUR");
        assertThat(utilisateur.get("permissions").size()).isEqualTo(4);

        // Le jeton émis permet de lire, mais pas de créer
        mockMvc.perform(get("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isOk());
        MvcResult creationRefusee = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Interdit\",\"poids\":1,\"prix\":100,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(creationRefusee).get("code").asString()).isEqualTo("ACCES_REFUSE");

        // Inscription en double -> 409 Conflict
        MvcResult doublon = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsInscription(email, "Test@1234", "Test@1234")))
                .andExpect(status().isConflict())
                .andReturn();
        assertThat(json(doublon).get("code").asString()).isEqualTo("RESSOURCE_EN_DOUBLE");
    }

    @Test
    void inscription_confirmation_differente_ou_mot_de_passe_faible_refusee() throws Exception {
        // Confirmation différente -> 400 règle métier
        MvcResult confirmation = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsInscription("confirmation@example.cg", "Test@1234", "Autre@1234")))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurConfirmation = json(confirmation);
        assertThat(erreurConfirmation.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurConfirmation.get("detail").asString()).contains("confirmation");

        // Mot de passe trop faible -> 400 validation avec erreur par champ
        MvcResult faible = mockMvc.perform(post("/api/v1/auth/inscription")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsInscription("faible@example.cg", "faible", "faible")))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurFaible = json(faible);
        assertThat(erreurFaible.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurFaible.get("erreurs").has("motDePasse")).isTrue();
    }

    @Test
    void rafraichissement_effectue_une_rotation_et_detecte_la_reutilisation() throws Exception {
        JsonNode inscription = inscrire("rotation@example.cg", "Test@1234");
        String refresh1 = inscription.get("refreshToken").asString();

        // Le jeton en clair n'est jamais stocké : seule son empreinte SHA-256 figure en base
        assertThat(refreshTokenRepository.findByTokenHash(refresh1)).isEmpty();
        RefreshToken entite1 = refreshTokenRepository
                .findByTokenHash(RefreshTokenService.hacherSha256(refresh1)).orElseThrow();
        assertThat(entite1.isRevoque()).isFalse();
        assertThat(entite1.getDateExpiration()).isAfter(Instant.now());

        // Rotation : nouveau jeton d'accès + nouveau jeton de rafraîchissement
        MvcResult rotation = mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh1))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode reponseRotation = json(rotation);
        String refresh2 = reponseRotation.get("refreshToken").asString();
        assertThat(refresh2).isNotBlank().isNotEqualTo(refresh1);
        assertThat(reponseRotation.get("accessToken").asString()).isNotBlank();
        assertThat(reponseRotation.get("utilisateur").get("email").asString()).isEqualTo("rotation@example.cg");

        // L'ancien jeton est révoqué, le nouveau est actif
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hacherSha256(refresh1))
                .orElseThrow().isRevoque()).isTrue();
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hacherSha256(refresh2))
                .orElseThrow().isRevoque()).isFalse();

        // Réutilisation d'un jeton déjà consommé : toutes les sessions sont révoquées
        viderContexteJpa();
        MvcResult reutilisation = mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh1))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        JsonNode erreurReutilisation = json(reutilisation);
        assertThat(erreurReutilisation.get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");
        assertThat(erreurReutilisation.get("detail").asString()).contains("déjà utilisé");

        // Le jeton issu de la rotation est désormais révoqué lui aussi
        viderContexteJpa();
        mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh2))))
                .andExpect(status().isUnauthorized());

        // Jeton inconnu -> 401
        mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"jeton-inconnu\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deconnexion_revoque_le_jeton_de_rafraichissement() throws Exception {
        JsonNode compte = inscrire("deconnexion@example.cg", "Test@1234");
        String acces = compte.get("accessToken").asString();
        String refresh = compte.get("refreshToken").asString();

        // Sans jeton d'accès, la déconnexion exige une authentification
        mockMvc.perform(post("/api/v1/auth/deconnexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());

        // Déconnexion authentifiée -> 204 No Content
        mockMvc.perform(post("/api/v1/auth/deconnexion")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isNoContent());

        // Le jeton révoqué ne permet plus de rafraîchir
        viderContexteJpa();
        mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changement_de_mot_de_passe_revoque_les_sessions_et_remplace_le_mot_de_passe() throws Exception {
        String email = "motdepasse@example.cg";
        JsonNode compte = inscrire(email, "Test@1234");
        String acces = compte.get("accessToken").asString();
        String refresh = compte.get("refreshToken").asString();

        // Sans authentification -> 401
        mockMvc.perform(put("/api/v1/auth/mot-de-passe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancienMotDePasse\":\"Test@1234\",\"nouveauMotDePasse\":\"Nouveau@5678\"}"))
                .andExpect(status().isUnauthorized());

        // Ancien mot de passe incorrect -> 400 règle métier
        MvcResult ancienFaux = mockMvc.perform(put("/api/v1/auth/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancienMotDePasse\":\"Faux@1234\",\"nouveauMotDePasse\":\"Nouveau@5678\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(ancienFaux).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(ancienFaux).get("detail").asString()).contains("ancien mot de passe");

        // Nouveau mot de passe identique à l'ancien -> 400
        mockMvc.perform(put("/api/v1/auth/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancienMotDePasse\":\"Test@1234\",\"nouveauMotDePasse\":\"Test@1234\"}"))
                .andExpect(status().isBadRequest());

        // Nouveau mot de passe trop faible -> 400 validation
        MvcResult faible = mockMvc.perform(put("/api/v1/auth/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancienMotDePasse\":\"Test@1234\",\"nouveauMotDePasse\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(faible).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(faible).get("erreurs").has("nouveauMotDePasse")).isTrue();

        // Changement valide -> 204 No Content
        mockMvc.perform(put("/api/v1/auth/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ancienMotDePasse\":\"Test@1234\",\"nouveauMotDePasse\":\"Nouveau@5678\"}"))
                .andExpect(status().isNoContent());

        // Toutes les sessions de rafraîchissement sont révoquées
        viderContexteJpa();
        mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized());

        // L'ancien mot de passe ne fonctionne plus, le nouveau oui
        mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "motDePasse", "Test@1234"))))
                .andExpect(status().isUnauthorized());
        JsonNode reconnexion = connecter(email, "Nouveau@5678");
        assertThat(reconnexion.get("utilisateur").get("email").asString()).isEqualTo(email);
    }

    @Test
    void rbac_les_permissions_sont_controlees_par_role() throws Exception {
        String lecteur = jetonLecteur();
        String gestionnaire = jetonGestionnaire();
        String admin = jetonAdmin();

        // LECTEUR : les 4 lectures sont autorisées
        for (String chemin : List.of("/api/v1/articles", "/api/v1/clients", "/api/v1/commandes", "/api/v1/fichiers")) {
            mockMvc.perform(get(chemin).header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                    .andExpect(status().isOk());
        }
        // ... mais ni l'administration, ni les référentiels, ni les écritures
        mockMvc.perform(get("/api/v1/utilisateurs").header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/permissions").header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/articles/1").header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden());
        MvcResult refusCreation = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Interdit\",\"poids\":1,\"prix\":100,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(refusCreation).get("code").asString()).isEqualTo("ACCES_REFUSE");

        // GESTIONNAIRE : référentiels en lecture et catalogue en écriture, mais pas les utilisateurs
        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, bearer(gestionnaire)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/permissions").header(HttpHeaders.AUTHORIZATION, bearer(gestionnaire)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/utilisateurs").header(HttpHeaders.AUTHORIZATION, bearer(gestionnaire)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/utilisateurs/1").header(HttpHeaders.AUTHORIZATION, bearer(gestionnaire)))
                .andExpect(status().isForbidden());
        long articleId = creerArticle(gestionnaire, "Article créé par le gestionnaire", "500", 2, "AUTRE");
        assertThat(articleId).isPositive();

        // ADMIN : accès complet, y compris l'administration des comptes
        mockMvc.perform(get("/api/v1/utilisateurs").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void cors_preflight_autorise_les_origines_configurees() throws Exception {
        // Pré-vérification CORS depuis une origine autorisée (application front locale)
        mockMvc.perform(options("/api/v1/articles")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString("GET")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                        org.hamcrest.Matchers.containsString("Authorization")));

        // Origine non autorisée : refusée par le processeur CORS (403)
        mockMvc.perform(options("/api/v1/articles")
                        .header(HttpHeaders.ORIGIN, "http://origine-inconnue.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void accueil_et_sante_sont_publics() throws Exception {
        // Endpoint de santé Actuator (supervision)
        JsonNode sante = json(mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(sante.get("status").asString()).isEqualTo("UP");

        // Point d'entrée public de l'API
        JsonNode accueil = json(mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(accueil.get("nom").asString()).isEqualTo("demo-rest-api");
        assertThat(accueil.get("version").asString()).isEqualTo("v1");
        assertThat(accueil.get("documentation").asString()).isEqualTo("/swagger-ui.html");
        assertThat(accueil.get("sante").asString()).isEqualTo("/actuator/health");
        assertThat(accueil.get("description").asString()).isNotBlank();
    }
}
