// Package racine : tests d'intégration des clients
package com.degrace.demo_rest_api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration des clients : liste du seed, tri, filtre VIP, recherche, CRUD,
 * validation et contraintes de suppression.
 * Le seed fournit 6 clients (identifiants 1 à 6 sur une base vierge).
 */
class ClientIntegrationTest extends AbstractIntegrationTest {

    // Extrait les noms des clients d'une page
    private static List<String> noms(JsonNode page) {
        List<String> resultat = new ArrayList<>();
        for (JsonNode client : page.get("contenu")) {
            resultat.add(client.get("nom").asString());
        }
        return resultat;
    }

    @Test
    void liste_seed_tri_defaut_filtre_vip_et_recherche() throws Exception {
        String admin = jetonAdmin();

        // Tri par défaut : nom,asc (Makosso, Mouanda, Ngoma, Nzaba, Okemba, Tsiba)
        JsonNode liste = json(mockMvc.perform(get("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(liste.get("totalElements").asLong()).isEqualTo(6);
        assertThat(noms(liste)).containsExactly("Makosso", "Mouanda", "Ngoma", "Nzaba", "Okemba", "Tsiba");
        JsonNode premier = liste.get("contenu").get(0);
        assertThat(premier.get("prenom").asString()).isEqualTo("Jean");
        assertThat(premier.get("email").asString()).isEqualTo("makosso.jean@example.cg");
        assertThat(premier.get("vip").asBoolean()).isFalse();
        assertThat(Instant.parse(premier.get("createdAt").asString())).isNotNull();

        // Tri explicite descendant
        JsonNode descendant = json(mockMvc.perform(get("/api/v1/clients")
                        .param("sort", "nom,desc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(noms(descendant)).containsExactly("Tsiba", "Okemba", "Nzaba", "Ngoma", "Mouanda", "Makosso");

        // Filtre VIP : 2 clients VIP (Mouanda Sophie, Tsiba Clarisse), 4 non VIP
        JsonNode vip = json(mockMvc.perform(get("/api/v1/clients")
                        .param("vip", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(vip.get("totalElements").asLong()).isEqualTo(2);
        assertThat(noms(vip)).containsExactly("Mouanda", "Tsiba");
        assertThat(vip.get("contenu").get(0).get("vip").asBoolean()).isTrue();

        JsonNode nonVip = json(mockMvc.perform(get("/api/v1/clients")
                        .param("vip", "false")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(nonVip.get("totalElements").asLong()).isEqualTo(4);
        for (JsonNode client : nonVip.get("contenu")) {
            assertThat(client.get("vip").asBoolean()).isFalse();
        }

        // Recherche insensible à la casse sur nom, prénom, email, téléphone et adresse
        JsonNode recherche = json(mockMvc.perform(get("/api/v1/clients")
                        .param("recherche", "mouanda")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(recherche.get("totalElements").asLong()).isEqualTo(1);
        assertThat(recherche.get("contenu").get(0).get("prenom").asString()).isEqualTo("Sophie");

        JsonNode rechercheEmail = json(mockMvc.perform(get("/api/v1/clients")
                        .param("recherche", "EXAMPLE.CG")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(rechercheEmail.get("totalElements").asLong()).isEqualTo(6);

        // Client inexistant -> 404 ; identifiant invalide -> 400
        MvcResult inexistant = mockMvc.perform(get("/api/v1/clients/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");

        MvcResult mauvaisId = mockMvc.perform(get("/api/v1/clients/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(mauvaisId).get("code").asString()).isEqualTo("PARAMETRE_INVALIDE");
    }

    @Test
    void creation_client_vip_normalisation_et_champ_vip_absent() throws Exception {
        String admin = jetonAdmin();

        // Création avec vip=true : email normalisé en minuscules, 201 + Location
        MvcResult resultat = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"  Kimbembe  ","prenom":"Alain","email":"Alain.Kimbembe@Example.CG",
                                 "telephone":"+242 06 000 00 00","adresse":"Brazzaville","vip":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();
        JsonNode cree = json(resultat);
        long id = cree.get("id").asLong();
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/v1/clients/" + id);
        assertThat(cree.get("nom").asString()).isEqualTo("Kimbembe");
        assertThat(cree.get("email").asString()).isEqualTo("alain.kimbembe@example.cg");
        assertThat(cree.get("vip").asBoolean()).isTrue();
        assertThat(Instant.parse(cree.get("createdAt").asString())).isNotNull();

        // Régression Jackson 3 : champ "vip" absents du JSON -> false (pas d'erreur de primitive nulle)
        MvcResult sansVip = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Sans","prenom":"Vip","email":"sans.vip@example.cg",
                                 "telephone":"0600000001","adresse":"Rue X"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(json(sansVip).get("vip").asBoolean()).isFalse();

        // Champs optionnels omis : telephone et adresse restent nuls
        MvcResult minimal = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Minimal\",\"prenom\":\"Client\",\"email\":\"minimal.client@example.cg\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode clientMinimal = json(minimal);
        assertThat(clientMinimal.get("vip").asBoolean()).isFalse();
        assertThat(clientMinimal.get("telephone").isNull()).isTrue();
        assertThat(clientMinimal.get("adresse").isNull()).isTrue();

        // Doublon (même email avec une casse différente) -> 409
        MvcResult doublon = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Autre\",\"prenom\":\"Personne\",\"email\":\"ALAIN.KIMBEMBE@example.cg\"}"))
                .andExpect(status().isConflict())
                .andReturn();
        assertThat(json(doublon).get("code").asString()).isEqualTo("RESSOURCE_EN_DOUBLE");

        // Validation : nom, prénom, email et téléphone en erreur
        MvcResult invalide = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"","prenom":"","email":"pas-un-email",
                                 "telephone":"1234567890123456789012345678901234567890"}
                                """))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreur = json(invalide);
        assertThat(erreur.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        for (String champ : List.of("nom", "prenom", "email", "telephone")) {
            assertThat(erreur.get("erreurs").has(champ)).as("champ %s en erreur", champ).isTrue();
        }
    }

    @Test
    void modification_client_et_doublon_email() throws Exception {
        String admin = jetonAdmin();
        long id = creerClient(admin, "client.a.modifier@example.cg");

        // Modification complète (y compris email et vip)
        JsonNode modifie = json(mockMvc.perform(put("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Modifié","prenom":"Client","email":"client.modifie@example.cg",
                                 "telephone":"0699999999","adresse":"Nouvelle adresse","vip":true}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(modifie.get("id").asLong()).isEqualTo(id);
        assertThat(modifie.get("nom").asString()).isEqualTo("Modifié");
        assertThat(modifie.get("email").asString()).isEqualTo("client.modifie@example.cg");
        assertThat(modifie.get("adresse").asString()).isEqualTo("Nouvelle adresse");
        assertThat(modifie.get("vip").asBoolean()).isTrue();

        // Modification en conservant le même email : pas de faux doublon
        mockMvc.perform(put("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Modifié","prenom":"Client","email":"CLIENT.MODIFIE@example.cg",
                                 "telephone":"0699999999","adresse":"Nouvelle adresse","vip":false}
                                """))
                .andExpect(status().isOk());

        // Email déjà utilisé par un autre client -> 409
        MvcResult doublon = mockMvc.perform(put("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nom":"Modifié","prenom":"Client","email":"makosso.jean@example.cg",
                                 "telephone":"0699999999","adresse":"Nouvelle adresse","vip":false}
                                """))
                .andExpect(status().isConflict())
                .andReturn();
        assertThat(json(doublon).get("code").asString()).isEqualTo("RESSOURCE_EN_DOUBLE");

        // Client inexistant -> 404
        MvcResult inexistant = mockMvc.perform(put("/api/v1/clients/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Fantôme\",\"prenom\":\"Client\",\"email\":\"fantome@example.cg\"}"))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void suppression_client_et_client_avec_commande() throws Exception {
        String admin = jetonAdmin();

        // Suppression d'un client sans commande : 204 puis 404
        long id = creerClient(admin, "client.a.supprimer@example.cg");
        mockMvc.perform(delete("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/clients/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());

        // Client propriétaire d'une commande : suppression refusée
        long clientId = creerClient(admin, "client.avec.commande@example.cg");
        long articleId = creerArticle(admin, "Article pour client", "1000", 10, "FOURNITURES");
        mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":%d,\"lignes\":[{\"articleId\":%d,\"quantite\":1}]}"
                                .formatted(clientId, articleId)))
                .andExpect(status().isCreated());

        MvcResult refus = mockMvc.perform(delete("/api/v1/clients/" + clientId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreur = json(refus);
        assertThat(erreur.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreur.get("detail").asString()).contains("possède au moins une commande");

        // Client du seed propriétaire de la commande de démonstration n°1 (Makosso Jean) : refusé
        long idMakosso = json(mockMvc.perform(get("/api/v1/clients")
                        .param("recherche", "makosso")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn()).get("contenu").get(0).get("id").asLong();
        MvcResult refusSeed = mockMvc.perform(delete("/api/v1/clients/" + idMakosso)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(refusSeed).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
    }
}
