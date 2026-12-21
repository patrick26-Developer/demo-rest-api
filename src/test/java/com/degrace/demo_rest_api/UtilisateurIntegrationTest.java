// Package racine : tests d'intégration de l'administration des utilisateurs, rôles et permissions
package com.degrace.demo_rest_api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration de l'administration des utilisateurs :
 * rôles et permissions du seed, liste et détail, création, changement de rôle pris en compte
 * immédiatement avec l'ancien jeton, réinitialisation de mot de passe, désactivation,
 * filtres, tri, garde-fous administrateur et suppression.
 */
class UtilisateurIntegrationTest extends AbstractIntegrationTest {

    // Construit un tableau JSON de noms de rôles
    private static String rolesJson(String... roles) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < roles.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(roles[i]).append('"');
        }
        return sb.toString();
    }

    // Corps JSON de création d'utilisateur ; actif null = champ omis (défaut true côté serveur)
    private static String corpsCreation(String nom, String prenom, String email, String motDePasse,
                                        Boolean actif, String... roles) {
        String actifJson = actif == null ? "" : ",\"actif\":" + actif;
        return ("{\"nom\":\"%s\",\"prenom\":\"%s\",\"email\":\"%s\",\"telephone\":\"0600000000\","
                + "\"motDePasse\":\"%s\",\"roles\":[%s]%s}")
                .formatted(nom, prenom, email, motDePasse, rolesJson(roles), actifJson);
    }

    // Corps JSON de modification d'utilisateur ; actif null = champ omis (pour tester le 400 de validation)
    private static String corpsModification(String nom, String prenom, String email, Boolean actif, String... roles) {
        String actifJson = actif == null ? "" : ",\"actif\":" + actif;
        return "{\"nom\":\"%s\",\"prenom\":\"%s\",\"email\":\"%s\",\"telephone\":\"0600000000\",\"roles\":[%s]%s}"
                .formatted(nom, prenom, email, rolesJson(roles), actifJson);
    }

    // Extrait les emails d'une page d'utilisateurs
    private static List<String> emails(JsonNode page) {
        List<String> resultat = new ArrayList<>();
        for (JsonNode utilisateur : page.get("contenu")) {
            resultat.add(utilisateur.get("email").asString());
        }
        return resultat;
    }

    // Extrait les valeurs texte d'un tableau JSON (ex. methodesAutorisees, permissions)
    private static List<String> textes(JsonNode tableau) {
        List<String> resultat = new ArrayList<>();
        for (JsonNode element : tableau) {
            resultat.add(element.asString());
        }
        return resultat;
    }

    // Liste les utilisateurs (statut 200 attendu) avec des paramètres alternés nom/valeur
    private JsonNode listerUtilisateurs(String jeton, String... parametres) throws Exception {
        MockHttpServletRequestBuilder requete = get("/api/v1/utilisateurs")
                .header(HttpHeaders.AUTHORIZATION, bearer(jeton));
        for (int i = 0; i + 1 < parametres.length; i += 2) {
            requete.param(parametres[i], parametres[i + 1]);
        }
        return json(mockMvc.perform(requete).andExpect(status().isOk()).andReturn());
    }

    // Crée un utilisateur via l'API avec le compte ADMIN (201 + Location attendus)
    private JsonNode creerUtilisateur(String nom, String prenom, String email, String motDePasse,
                                      Boolean actif, String... roles) throws Exception {
        MvcResult resultat = mockMvc.perform(post("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCreation(nom, prenom, email, motDePasse, actif, roles)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();
        JsonNode cree = json(resultat);
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("/api/v1/utilisateurs/" + cree.get("id").asLong());
        return cree;
    }

    @Test
    void roles_et_permissions_du_seed() throws Exception {
        String admin = jetonAdmin();

        // Catalogue des rôles avec leurs permissions
        JsonNode roles = json(mockMvc.perform(get("/api/v1/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(roles.isArray()).isTrue();
        assertThat(roles.size()).isEqualTo(3);
        Map<String, Integer> permissionsParRole = new HashMap<>();
        Long premierRoleId = null;
        for (JsonNode role : roles) {
            permissionsParRole.put(role.get("nom").asString(), role.get("permissions").size());
            assertThat(role.get("description").asString()).isNotBlank();
            if (premierRoleId == null) {
                premierRoleId = role.get("id").asLong();
            }
        }
        assertThat(permissionsParRole)
                .containsEntry("ADMIN", 19)
                .containsEntry("GESTIONNAIRE", 17)
                .containsEntry("LECTEUR", 4);

        JsonNode detailRole = json(mockMvc.perform(get("/api/v1/roles/" + premierRoleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(detailRole.get("id").asLong()).isEqualTo(premierRoleId);
        assertThat(detailRole.get("permissions").size()).isBetween(4, 19);

        // Catalogue des 19 permissions élémentaires
        JsonNode permissions = json(mockMvc.perform(get("/api/v1/permissions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(permissions.isArray()).isTrue();
        assertThat(permissions.size()).isEqualTo(19);
        Set<String> codes = new HashSet<>();
        for (JsonNode permission : permissions) {
            codes.add(permission.get("code").asString());
            assertThat(permission.get("description").asString()).isNotBlank();
            assertThat(permission.get("categorie").asString()).isNotBlank();
        }
        assertThat(codes).hasSize(19);
        assertThat(codes).contains("ARTICLE_READ", "UTILISATEUR_MANAGE", "FICHIER_UPLOAD");

        // Le gestionnaire peut consulter les référentiels, le lecteur non
        mockMvc.perform(get("/api/v1/roles").header(HttpHeaders.AUTHORIZATION, bearer(jetonGestionnaire())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/permissions").header(HttpHeaders.AUTHORIZATION, bearer(jetonGestionnaire())))
                .andExpect(status().isOk());
        for (String chemin : List.of("/api/v1/roles", "/api/v1/permissions")) {
            MvcResult refus = mockMvc.perform(get(chemin).header(HttpHeaders.AUTHORIZATION, bearer(jetonLecteur())))
                    .andExpect(status().isForbidden())
                    .andReturn();
            assertThat(json(refus).get("code").asString()).isEqualTo("ACCES_REFUSE");
        }

        // Rôle inexistant -> 404
        MvcResult inexistant = mockMvc.perform(get("/api/v1/roles/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void liste_et_detail_des_utilisateurs() throws Exception {
        String admin = jetonAdmin();

        JsonNode liste = listerUtilisateurs(admin);
        assertThat(liste.get("totalElements").asLong()).isEqualTo(3);
        assertThat(liste.get("contenu").size()).isEqualTo(3);

        Map<String, String> roleParEmail = new HashMap<>();
        Map<String, Integer> permissionsParEmail = new HashMap<>();
        for (JsonNode utilisateur : liste.get("contenu")) {
            // Le mot de passe et les jetons ne sont jamais exposés
            assertThat(utilisateur.has("motDePasse")).isFalse();
            assertThat(utilisateur.has("accessToken")).isFalse();
            assertThat(utilisateur.has("refreshToken")).isFalse();
            assertThat(utilisateur.get("actif").asBoolean()).isTrue();
            assertThat(utilisateur.get("nom").asString()).isNotBlank();
            assertThat(utilisateur.get("prenom").asString()).isNotBlank();
            assertThat(Instant.parse(utilisateur.get("createdAt").asString())).isNotNull();
            assertThat(Instant.parse(utilisateur.get("updatedAt").asString())).isNotNull();
            assertThat(utilisateur.get("roles").size()).isEqualTo(1);
            String email = utilisateur.get("email").asString();
            roleParEmail.put(email, utilisateur.get("roles").get(0).get("nom").asString());
            permissionsParEmail.put(email, utilisateur.get("permissions").size());
        }
        assertThat(roleParEmail)
                .containsEntry(EMAIL_ADMIN, "ADMIN")
                .containsEntry(EMAIL_GESTIONNAIRE, "GESTIONNAIRE")
                .containsEntry(EMAIL_LECTEUR, "LECTEUR");
        assertThat(permissionsParEmail)
                .containsEntry(EMAIL_ADMIN, 19)
                .containsEntry(EMAIL_GESTIONNAIRE, 17)
                .containsEntry(EMAIL_LECTEUR, 4);

        // Détail du compte admin
        JsonNode rechercheAdmin = listerUtilisateurs(admin, "recherche", EMAIL_ADMIN);
        assertThat(rechercheAdmin.get("totalElements").asLong()).isEqualTo(1);
        long idAdmin = rechercheAdmin.get("contenu").get(0).get("id").asLong();
        JsonNode detail = json(mockMvc.perform(get("/api/v1/utilisateurs/" + idAdmin)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(detail.get("email").asString()).isEqualTo(EMAIL_ADMIN);
        assertThat(detail.get("roles").get(0).get("nom").asString()).isEqualTo("ADMIN");
        assertThat(detail.get("permissions").size()).isEqualTo(19);
        assertThat(detail.has("motDePasse")).isFalse();

        // Utilisateur inexistant -> 404 ; identifiant non numérique -> 400
        MvcResult inexistant = mockMvc.perform(get("/api/v1/utilisateurs/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        MvcResult mauvaisId = mockMvc.perform(get("/api/v1/utilisateurs/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(mauvaisId).get("code").asString()).isEqualTo("PARAMETRE_INVALIDE");

        // Accès refusé pour le gestionnaire et le lecteur
        for (String jeton : List.of(jetonGestionnaire(), jetonLecteur())) {
            MvcResult refus = mockMvc.perform(get("/api/v1/utilisateurs")
                            .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                    .andExpect(status().isForbidden())
                    .andReturn();
            assertThat(json(refus).get("code").asString()).isEqualTo("ACCES_REFUSE");
        }
    }

    @Test
    void creation_utilisateur_par_admin_et_connexion() throws Exception {
        // Création avec rôle en minuscules (insensible à la casse), actif par défaut
        JsonNode cree = creerUtilisateur("  Nouvel  ", "Agent", "Nouvel.Agent@Example.CG", "Agent@1234", null, "lecteur");
        long id = cree.get("id").asLong();
        assertThat(cree.get("nom").asString()).isEqualTo("Nouvel");
        assertThat(cree.get("prenom").asString()).isEqualTo("Agent");
        assertThat(cree.get("email").asString()).isEqualTo("nouvel.agent@example.cg");
        assertThat(cree.get("telephone").asString()).isEqualTo("0600000000");
        assertThat(cree.get("actif").asBoolean()).isTrue();
        assertThat(cree.get("roles").size()).isEqualTo(1);
        assertThat(cree.get("roles").get(0).get("nom").asString()).isEqualTo("LECTEUR");
        assertThat(textes(cree.get("permissions"))).hasSize(4);
        assertThat(cree.has("motDePasse")).isFalse();
        assertThat(cree.has("accessToken")).isFalse();
        assertThat(cree.has("refreshToken")).isFalse();
        assertThat(Instant.parse(cree.get("createdAt").asString())).isNotNull();

        // Relu à l'URL Location
        JsonNode relu = json(mockMvc.perform(get("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(relu.get("email").asString()).isEqualTo("nouvel.agent@example.cg");

        // Le nouvel utilisateur se connecte et obtient le rôle LECTEUR (lecture seule)
        JsonNode connexion = connecter("nouvel.agent@example.cg", "Agent@1234");
        String jeton = connexion.get("accessToken").asString();
        assertThat(connexion.get("utilisateur").get("roles").get(0).get("nom").asString()).isEqualTo("LECTEUR");
        mockMvc.perform(get("/api/v1/articles").header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Interdit\",\"poids\":1,\"prix\":100,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isForbidden());

        // Création d'un compte inactif : connexion refusée
        JsonNode inactif = creerUtilisateur("Inactif", "Test", "inactif.utilisateur@example.cg",
                "Agent@1234", false, "LECTEUR");
        assertThat(inactif.get("actif").asBoolean()).isFalse();
        viderContexteJpa();
        MvcResult connexionRefusee = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "inactif.utilisateur@example.cg", "motDePasse", "Agent@1234"))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(connexionRefusee).get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");

        // Doublon (casse différente) -> 409
        MvcResult doublon = mockMvc.perform(post("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCreation("Autre", "Personne", "NOUVEL.AGENT@example.cg",
                                "Agent@1234", null, "LECTEUR")))
                .andExpect(status().isConflict())
                .andReturn();
        assertThat(json(doublon).get("code").asString()).isEqualTo("RESSOURCE_EN_DOUBLE");

        // Rôle inconnu -> 400 règle métier
        MvcResult roleInconnu = mockMvc.perform(post("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCreation("Role", "Inconnu", "role.inconnu@example.cg",
                                "Agent@1234", null, "SUPER_ADMIN")))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurRole = json(roleInconnu);
        assertThat(erreurRole.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurRole.get("detail").asString()).contains("Rôle(s) inconnu(s)").contains("SUPER_ADMIN");

        // Rôles vides -> 400 validation
        MvcResult rolesVides = mockMvc.perform(post("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCreation("Sans", "Role", "sans.role@example.cg", "Agent@1234", null)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(rolesVides).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(rolesVides).get("erreurs").has("roles")).isTrue();

        // Mot de passe faible -> 400 validation
        MvcResult mdpFaible = mockMvc.perform(post("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCreation("Mdp", "Faible", "mdp.faible@example.cg", "faible", null, "LECTEUR")))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurMdp = json(mdpFaible);
        assertThat(erreurMdp.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurMdp.get("erreurs").has("motDePasse")).isTrue();
    }

    @Test
    void changement_de_role_prend_effet_immediatement_avec_l_ancien_jeton() throws Exception {
        JsonNode cree = creerUtilisateur("Role", "Change", "role.change@example.cg", "Agent@1234", null, "LECTEUR");
        long id = cree.get("id").asLong();
        String ancienJeton = connecter("role.change@example.cg", "Agent@1234").get("accessToken").asString();

        // Avant : LECTEUR (lecture seule)
        mockMvc.perform(get("/api/v1/articles").header(HttpHeaders.AUTHORIZATION, bearer(ancienJeton)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ancienJeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Interdit\",\"poids\":1,\"prix\":100,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isForbidden());

        // Promotion en GESTIONNAIRE
        MvcResult promotion = mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Role", "Change", "role.change@example.cg", true, "GESTIONNAIRE")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode promu = json(promotion);
        assertThat(promu.get("roles").size()).isEqualTo(1);
        assertThat(promu.get("roles").get(0).get("nom").asString()).isEqualTo("GESTIONNAIRE");
        assertThat(promu.get("permissions").size()).isEqualTo(17);
        assertThat(promu.get("actif").asBoolean()).isTrue();

        // Sans reconnexion, l'ancien jeton porte immédiatement les nouveaux droits
        // (le filtre JWT recharge l'utilisateur et ses rôles en base à chaque requête)
        viderContexteJpa();
        long articleId = creerArticle(ancienJeton, "Article créé par le gestionnaire promu", "500", 2, "AUTRE");
        assertThat(articleId).isPositive();
        MvcResult adminRefuse = mockMvc.perform(get("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ancienJeton)))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(adminRefuse).get("code").asString()).isEqualTo("ACCES_REFUSE");

        // Retour au rôle LECTEUR : l'ancien jeton perd immédiatement les droits d'écriture
        mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Role", "Change", "role.change@example.cg", true, "LECTEUR")))
                .andExpect(status().isOk());
        viderContexteJpa();
        MvcResult ecritureRefusee = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ancienJeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Interdit\",\"poids\":1,\"prix\":100,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(ecritureRefusee).get("code").asString()).isEqualTo("ACCES_REFUSE");
        mockMvc.perform(get("/api/v1/articles").header(HttpHeaders.AUTHORIZATION, bearer(ancienJeton)))
                .andExpect(status().isOk());

        // Erreurs de modification : email déjà pris, rôle inconnu, statut actif manquant, utilisateur inexistant
        MvcResult emailPris = mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Role", "Change", EMAIL_ADMIN, true, "LECTEUR")))
                .andExpect(status().isConflict())
                .andReturn();
        assertThat(json(emailPris).get("code").asString()).isEqualTo("RESSOURCE_EN_DOUBLE");

        MvcResult roleInconnu = mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Role", "Change", "role.change@example.cg", true, "INCONNU")))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(roleInconnu).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");

        MvcResult actifManquant = mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Role", "Change", "role.change@example.cg", null, "LECTEUR")))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(actifManquant).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(actifManquant).get("erreurs").has("actif")).isTrue();

        MvcResult inexistant = mockMvc.perform(put("/api/v1/utilisateurs/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Fantome", "Utilisateur", "fantome.utilisateur@example.cg",
                                true, "LECTEUR")))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void reinitialisation_du_mot_de_passe_par_admin() throws Exception {
        JsonNode cree = creerUtilisateur("Reset", "MotDePasse", "reset.mdp@example.cg", "Agent@1234", null, "LECTEUR");
        long id = cree.get("id").asLong();
        String refresh = connecter("reset.mdp@example.cg", "Agent@1234").get("refreshToken").asString();

        // Réinitialisation par l'admin : 204 No Content
        mockMvc.perform(put("/api/v1/utilisateurs/" + id + "/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nouveauMotDePasse\":\"Reset@5678\"}"))
                .andExpect(status().isNoContent());

        // Les sessions existantes sont révoquées
        viderContexteJpa();
        MvcResult refreshRefuse = mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(refreshRefuse).get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");

        // Ancien mot de passe refusé, nouveau accepté
        MvcResult ancienRefuse = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "reset.mdp@example.cg", "motDePasse", "Agent@1234"))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(ancienRefuse).get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");
        JsonNode nouvelleSession = connecter("reset.mdp@example.cg", "Reset@5678");
        assertThat(nouvelleSession.get("utilisateur").get("email").asString()).isEqualTo("reset.mdp@example.cg");

        // Erreurs : utilisateur inexistant, mot de passe faible, gestionnaire non autorisé
        mockMvc.perform(put("/api/v1/utilisateurs/99999999/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nouveauMotDePasse\":\"Reset@5678\"}"))
                .andExpect(status().isNotFound());

        MvcResult faible = mockMvc.perform(put("/api/v1/utilisateurs/" + id + "/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nouveauMotDePasse\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(faible).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(faible).get("erreurs").has("nouveauMotDePasse")).isTrue();

        MvcResult gestionnaireRefuse = mockMvc.perform(put("/api/v1/utilisateurs/" + id + "/mot-de-passe")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonGestionnaire()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nouveauMotDePasse\":\"Reset@5678\"}"))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(gestionnaireRefuse).get("code").asString()).isEqualTo("ACCES_REFUSE");
    }

    @Test
    void desactivation_du_compte_revoque_les_sessions_et_bloque_la_connexion() throws Exception {
        JsonNode cree = creerUtilisateur("Desactive", "Compte", "desactivation@example.cg",
                "Agent@1234", null, "LECTEUR");
        long id = cree.get("id").asLong();
        JsonNode session = connecter("desactivation@example.cg", "Agent@1234");
        String acces = session.get("accessToken").asString();
        String refresh = session.get("refreshToken").asString();
        mockMvc.perform(get("/api/v1/auth/moi").header(HttpHeaders.AUTHORIZATION, bearer(acces)))
                .andExpect(status().isOk());

        // Désactivation par l'admin
        MvcResult desactivation = mockMvc.perform(put("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification("Desactive", "Compte", "desactivation@example.cg", false, "LECTEUR")))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(json(desactivation).get("actif").asBoolean()).isFalse();

        // Le jeton d'accès n'est plus accepté (compte rechargé à chaque requête par le filtre JWT)
        viderContexteJpa();
        MvcResult accesRefuse = mockMvc.perform(get("/api/v1/auth/moi")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces)))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(accesRefuse).get("code").asString()).isEqualTo("NON_AUTHENTIFIE");

        // Le jeton de rafraîchissement a été révoqué
        MvcResult refreshRefuse = mockMvc.perform(post("/api/v1/auth/rafraichir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", refresh))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(refreshRefuse).get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");

        // Connexion refusée
        MvcResult connexionRefusee = mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "desactivation@example.cg", "motDePasse", "Agent@1234"))))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(connexionRefusee).get("code").asString()).isEqualTo("AUTHENTIFICATION_ECHOUEE");
    }

    @Test
    void filtres_recherche_role_actif_et_tri() throws Exception {
        String admin = jetonAdmin();
        creerUtilisateur("Filtre", "Gestionnaire", "filtre.gestionnaire@example.cg",
                "Agent@1234", true, "GESTIONNAIRE");
        creerUtilisateur("Filtre", "Lecteur", "filtre.lecteur@example.cg", "Agent@1234", false, "LECTEUR");

        // 3 comptes du seed + 2 comptes créés
        assertThat(listerUtilisateurs(admin).get("totalElements").asLong()).isEqualTo(5);

        // Filtre sur le statut actif
        JsonNode actifs = listerUtilisateurs(admin, "actif", "true");
        assertThat(actifs.get("totalElements").asLong()).isEqualTo(4);
        for (JsonNode utilisateur : actifs.get("contenu")) {
            assertThat(utilisateur.get("actif").asBoolean()).isTrue();
        }
        JsonNode inactifs = listerUtilisateurs(admin, "actif", "false");
        assertThat(inactifs.get("totalElements").asLong()).isEqualTo(1);
        assertThat(inactifs.get("contenu").get(0).get("email").asString())
                .isEqualTo("filtre.lecteur@example.cg");

        // Filtre par rôle (insensible à la casse)
        JsonNode gestionnaires = listerUtilisateurs(admin, "role", "GESTIONNAIRE");
        assertThat(gestionnaires.get("totalElements").asLong()).isEqualTo(2);
        assertThat(emails(gestionnaires)).containsExactlyInAnyOrder(EMAIL_GESTIONNAIRE, "filtre.gestionnaire@example.cg");
        assertThat(listerUtilisateurs(admin, "role", "gestionnaire").get("totalElements").asLong()).isEqualTo(2);
        assertThat(listerUtilisateurs(admin, "role", "ADMIN").get("totalElements").asLong()).isEqualTo(1);
        assertThat(listerUtilisateurs(admin, "role", "LECTEUR").get("totalElements").asLong()).isEqualTo(2);

        // Recherche insensible à la casse sur nom, prénom et email
        JsonNode recherche = listerUtilisateurs(admin, "recherche", "FILTRE");
        assertThat(recherche.get("totalElements").asLong()).isEqualTo(2);
        assertThat(emails(recherche))
                .containsExactlyInAnyOrder("filtre.gestionnaire@example.cg", "filtre.lecteur@example.cg");

        // Tri par email décroissant
        JsonNode tries = listerUtilisateurs(admin, "sort", "email,desc");
        assertThat(emails(tries)).containsExactly(
                "lecteur@degrace.dev",
                "gestionnaire@degrace.dev",
                "filtre.lecteur@example.cg",
                "filtre.gestionnaire@example.cg",
                "admin@degrace.dev");

        // Champ de tri non autorisé -> 400 TRI_INVALIDE
        MvcResult triInvalide = mockMvc.perform(get("/api/v1/utilisateurs")
                        .param("sort", "inconnu,asc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(triInvalide).get("code").asString()).isEqualTo("TRI_INVALIDE");
    }

    @Test
    void garde_fous_un_admin_ne_peut_pas_se_supprimer_ni_se_desactiver() throws Exception {
        String admin = jetonAdmin();
        JsonNode moi = json(mockMvc.perform(get("/api/v1/auth/moi")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        long idAdmin = moi.get("id").asLong();
        String nom = moi.get("nom").asString();
        String prenom = moi.get("prenom").asString();

        // Auto-suppression interdite
        MvcResult autoSuppression = mockMvc.perform(delete("/api/v1/utilisateurs/" + idAdmin)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurSuppression = json(autoSuppression);
        assertThat(erreurSuppression.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurSuppression.get("detail").asString()).contains("supprimer votre propre compte");

        // Auto-désactivation interdite
        MvcResult autoDesactivation = mockMvc.perform(put("/api/v1/utilisateurs/" + idAdmin)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification(nom, prenom, EMAIL_ADMIN, false, "ADMIN")))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurDesactivation = json(autoDesactivation);
        assertThat(erreurDesactivation.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurDesactivation.get("detail").asString()).contains("désactiver votre propre compte");

        // Retrait de son propre rôle ADMIN interdit
        MvcResult retraitAdmin = mockMvc.perform(put("/api/v1/utilisateurs/" + idAdmin)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsModification(nom, prenom, EMAIL_ADMIN, true, "LECTEUR")))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(retraitAdmin).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(retraitAdmin).get("detail").asString()).contains("désactiver votre propre compte");

        // Le compte admin est resté intact
        JsonNode adminRelu = json(mockMvc.perform(get("/api/v1/utilisateurs/" + idAdmin)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(adminRelu.get("actif").asBoolean()).isTrue();
        assertThat(adminRelu.get("roles").get(0).get("nom").asString()).isEqualTo("ADMIN");
        assertThat(adminRelu.get("permissions").size()).isEqualTo(19);
    }

    @Test
    void suppression_d_un_utilisateur_par_admin() throws Exception {
        JsonNode cree = creerUtilisateur("Supprime", "Utilisateur", "suppression.utilisateur@example.cg",
                "Agent@1234", null, "LECTEUR");
        long id = cree.get("id").asLong();
        String acces = connecter("suppression.utilisateur@example.cg", "Agent@1234").get("accessToken").asString();
        mockMvc.perform(get("/api/v1/auth/moi").header(HttpHeaders.AUTHORIZATION, bearer(acces)))
                .andExpect(status().isOk());

        // Vide le contexte JPA partagé par le test : le jeton créé par la connexion y était encore
        // managé et référençait l'utilisateur, ce qui ferait échouer la suppression côté Hibernate.
        viderContexteJpa();

        // Suppression par l'admin : 204 puis 404
        mockMvc.perform(delete("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isNoContent());
        viderContexteJpa();
        mockMvc.perform(get("/api/v1/utilisateurs/" + id).header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isNotFound());

        // Le jeton d'accès de l'utilisateur supprimé n'est plus accepté et la connexion échoue
        MvcResult jetonRefuse = mockMvc.perform(get("/api/v1/auth/moi")
                        .header(HttpHeaders.AUTHORIZATION, bearer(acces)))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(jetonRefuse).get("code").asString()).isEqualTo("NON_AUTHENTIFIE");
        mockMvc.perform(post("/api/v1/auth/connexion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", "suppression.utilisateur@example.cg", "motDePasse", "Agent@1234"))))
                .andExpect(status().isUnauthorized());

        // Un gestionnaire ne peut pas supprimer d'utilisateur
        MvcResult refus = mockMvc.perform(delete("/api/v1/utilisateurs/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonGestionnaire())))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(refus).get("code").asString()).isEqualTo("ACCES_REFUSE");
    }
}
