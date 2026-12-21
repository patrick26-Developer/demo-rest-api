// Package racine : tests d'intégration des commandes
package com.degrace.demo_rest_api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration des commandes : résumés et détails, filtres, création avec contrôle
 * et décrément du stock, historisation des prix, modification, machine à états des statuts,
 * annulation, suppression et restauration du stock.
 */
class CommandeIntegrationTest extends AbstractIntegrationTest {

    // Construit le corps JSON d'une commande à partir d'une liste de lignes JSON
    private static String corpsCommande(long clientId, String lignesJson) {
        return "{\"clientId\":%d,\"lignes\":[%s]}".formatted(clientId, lignesJson);
    }

    // Construit une ligne de commande JSON
    private static String ligne(long articleId, int quantite) {
        return "{\"articleId\":%d,\"quantite\":%d}".formatted(articleId, quantite);
    }

    // Liste les commandes (statut 200 attendu) avec des paramètres alternés nom/valeur
    private JsonNode listerCommandes(String jeton, String... parametres) throws Exception {
        MockHttpServletRequestBuilder requete = get("/api/v1/commandes")
                .header(HttpHeaders.AUTHORIZATION, bearer(jeton));
        for (int i = 0; i + 1 < parametres.length; i += 2) {
            requete.param(parametres[i], parametres[i + 1]);
        }
        return json(mockMvc.perform(requete).andExpect(status().isOk()).andReturn());
    }

    // Crée une commande d'une seule ligne (statut 201 attendu) et retourne la réponse
    private JsonNode creerCommande(String jeton, long clientId, long articleId, int quantite) throws Exception {
        MvcResult resultat = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, quantite))))
                .andExpect(status().isCreated())
                .andReturn();
        return json(resultat);
    }

    // Récupère le détail d'une commande (statut 200 attendu)
    private JsonNode obtenirCommande(String jeton, long id) throws Exception {
        return json(mockMvc.perform(get("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isOk())
                .andReturn());
    }

    // Lit le stock courant d'un article via l'API
    private int stockArticle(String jeton, long articleId) throws Exception {
        return json(mockMvc.perform(get("/api/v1/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isOk())
                .andReturn()).get("stock").asInt();
    }

    // Prépare un changement de statut (PATCH partiel)
    private ResultActions changerStatut(String jeton, long commandeId, String statut) throws Exception {
        return mockMvc.perform(patch("/api/v1/commandes/" + commandeId + "/statut")
                .header(HttpHeaders.AUTHORIZATION, bearer(jeton))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statut\":\"" + statut + "\"}"));
    }

    @Test
    void liste_resumes_sans_lignes_et_details_coherents() throws Exception {
        String admin = jetonAdmin();

        JsonNode liste = listerCommandes(admin);
        assertThat(liste.get("totalElements").asLong()).isEqualTo(3);
        for (JsonNode resume : liste.get("contenu")) {
            // Un résumé ne contient ni les lignes ni l'email du client
            assertThat(resume.has("lignes")).isFalse();
            assertThat(resume.has("clientEmail")).isFalse();
            assertThat(resume.get("reference").asString()).matches("^CMD-\\d{4}-\\d{6}$");
            assertThat(Instant.parse(resume.get("dateCommande").asString())).isNotNull();
            assertThat(resume.get("montantTotal").decimalValue()).isPositive();
            assertThat(resume.get("clientNomComplet").asString()).isNotBlank();
        }

        // Tri explicite par identifiant croissant : ordre déterministe des 3 commandes du seed
        JsonNode triee = listerCommandes(admin, "sort", "id,asc");
        List<String> references = new ArrayList<>();
        List<String> statuts = new ArrayList<>();
        for (JsonNode resume : triee.get("contenu")) {
            long id = resume.get("id").asLong();
            references.add(resume.get("reference").asString());
            statuts.add(resume.get("statut").asString());

            // Détail : lignes présentes, chaque sous-total = prix × quantité, somme = montant total
            JsonNode detail = obtenirCommande(admin, id);
            assertThat(detail.get("reference").asString()).isEqualTo(resume.get("reference").asString());
            assertThat(detail.get("clientEmail").asString()).isNotBlank();
            JsonNode lignes = detail.get("lignes");
            assertThat(lignes.size()).isPositive();
            BigDecimal somme = BigDecimal.ZERO;
            for (JsonNode ligne : lignes) {
                BigDecimal attendu = ligne.get("prixUnitaire").decimalValue()
                        .multiply(BigDecimal.valueOf(ligne.get("quantite").asLong()));
                assertThat(ligne.get("sousTotal").decimalValue()).isEqualByComparingTo(attendu);
                somme = somme.add(ligne.get("sousTotal").decimalValue());
            }
            assertThat(somme).isEqualByComparingTo(detail.get("montantTotal").decimalValue());
            assertThat(detail.get("montantTotal").decimalValue())
                    .isEqualByComparingTo(resume.get("montantTotal").decimalValue());
        }
        assertThat(references).hasSize(3);
        for (String reference : references) {
            assertThat(reference).matches("^CMD-\\d{4}-\\d{6}$");
        }
        assertThat(statuts).containsExactlyInAnyOrder("EN_ATTENTE", "CONFIRMEE", "EN_PREPARATION");
        assertThat(references.get(0)).endsWith("000001");
        assertThat(references.get(1)).endsWith("000002");
        assertThat(references.get(2)).endsWith("000003");

        // Commande inexistante -> 404
        MvcResult inexistant = mockMvc.perform(get("/api/v1/commandes/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void filtres_statut_recherche_client_et_periode() throws Exception {
        String admin = jetonAdmin();

        // Filtre par statut
        assertThat(listerCommandes(admin, "statut", "EN_ATTENTE").get("totalElements").asLong()).isEqualTo(1);
        assertThat(listerCommandes(admin, "statut", "CONFIRMEE").get("totalElements").asLong()).isEqualTo(1);
        assertThat(listerCommandes(admin, "statut", "EN_PREPARATION").get("totalElements").asLong()).isEqualTo(1);
        JsonNode livree = listerCommandes(admin, "statut", "LIVREE");
        assertThat(livree.get("totalElements").asLong()).isZero();
        assertThat(livree.get("vide").asBoolean()).isTrue();

        // Recherche sur le nom du client, l'email ou la référence
        assertThat(listerCommandes(admin, "recherche", "makosso").get("totalElements").asLong()).isEqualTo(1);
        assertThat(listerCommandes(admin, "recherche", "mouanda.sophie@example.cg").get("totalElements").asLong())
                .isEqualTo(1);
        assertThat(listerCommandes(admin, "recherche", "CMD-").get("totalElements").asLong()).isEqualTo(3);

        // Filtre par client
        long idMakosso = listerCommandes(admin, "recherche", "makosso")
                .get("contenu").get(0).get("clientId").asLong();
        JsonNode parClient = listerCommandes(admin, "clientId", String.valueOf(idMakosso));
        assertThat(parClient.get("totalElements").asLong()).isEqualTo(1);
        assertThat(parClient.get("contenu").get(0).get("clientId").asLong()).isEqualTo(idMakosso);

        // Période : les 3 commandes du seed ont été créées le même jour (date extraite de l'une d'elles)
        JsonNode uneCommande = listerCommandes(admin, "size", "1");
        LocalDate jour = Instant.parse(uneCommande.get("contenu").get(0).get("dateCommande").asString())
                .atZone(ZoneOffset.UTC).toLocalDate();
        String date = jour.toString();
        assertThat(listerCommandes(admin, "dateDebut", date, "dateFin", date).get("totalElements").asLong())
                .isEqualTo(3);
        assertThat(listerCommandes(admin, "dateDebut", jour.plusDays(1).toString()).get("totalElements").asLong())
                .isZero();
        assertThat(listerCommandes(admin, "dateFin", jour.minusDays(1).toString()).get("totalElements").asLong())
                .isZero();

        // Période incohérente (début après la fin) -> 400 règle métier
        MvcResult incoherente = mockMvc.perform(get("/api/v1/commandes")
                        .param("dateDebut", jour.plusDays(1).toString())
                        .param("dateFin", date)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurPeriode = json(incoherente);
        assertThat(erreurPeriode.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurPeriode.get("detail").asString()).contains("date de début");

        // Statut inconnu -> 400 validation de liaison
        MvcResult statutInconnu = mockMvc.perform(get("/api/v1/commandes")
                        .param("statut", "INCONNU")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(statutInconnu).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(statutInconnu).get("erreurs").has("statut")).isTrue();
    }

    @Test
    void creation_decremente_le_stock_et_historise_le_prix() throws Exception {
        String admin = jetonAdmin();
        long clientId = creerClient(admin, "commande.creation@example.cg");
        long articleA = creerArticle(admin, "Article commande A", "2000.50", 10, "FOURNITURES");
        long articleB = creerArticle(admin, "Article commande B", "300.00", 5, "FOURNITURES");

        MvcResult resultat = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleA, 3))))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();
        JsonNode cree = json(resultat);
        long id = cree.get("id").asLong();
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/v1/commandes/" + id);
        assertThat(cree.get("reference").asString()).matches("^CMD-\\d{4}-\\d{6}$");
        assertThat(cree.get("statut").asString()).isEqualTo("EN_ATTENTE");
        assertThat(cree.get("clientId").asLong()).isEqualTo(clientId);
        assertThat(cree.get("clientNomComplet").asString()).isEqualTo("Test Client");
        assertThat(cree.get("clientEmail").asString()).isEqualTo("commande.creation@example.cg");
        assertThat(cree.get("montantTotal").decimalValue()).isEqualByComparingTo("6001.50");
        assertThat(Instant.parse(cree.get("dateCommande").asString())).isNotNull();
        assertThat(Instant.parse(cree.get("createdAt").asString())).isNotNull();
        assertThat(cree.get("lignes").size()).isEqualTo(1);
        JsonNode ligneCree = cree.get("lignes").get(0);
        assertThat(ligneCree.get("articleId").asLong()).isEqualTo(articleA);
        assertThat(ligneCree.get("articleLibelle").asString()).isEqualTo("Article commande A");
        assertThat(ligneCree.get("quantite").asInt()).isEqualTo(3);
        assertThat(ligneCree.get("prixUnitaire").decimalValue()).isEqualByComparingTo("2000.50");
        assertThat(ligneCree.get("sousTotal").decimalValue()).isEqualByComparingTo("6001.50");

        // Stock décrémenté pour l'article commandé, inchangé pour l'autre
        assertThat(stockArticle(admin, articleA)).isEqualTo(7);
        assertThat(stockArticle(admin, articleB)).isEqualTo(5);

        // Changement du prix courant de l'article : le prix historisé dans la commande reste figé
        mockMvc.perform(put("/api/v1/articles/" + articleA)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle":"Article commande A","poids":0.5,"prix":2500.00,"stock":7,"categorie":"FOURNITURES"}
                                """))
                .andExpect(status().isOk());
        JsonNode detail = obtenirCommande(admin, id);
        assertThat(detail.get("lignes").get(0).get("prixUnitaire").decimalValue())
                .isEqualByComparingTo("2000.50");
        assertThat(detail.get("montantTotal").decimalValue()).isEqualByComparingTo("6001.50");
    }

    @Test
    void creation_refusee_stock_insuffisant_et_validations() throws Exception {
        String admin = jetonAdmin();
        long clientId = creerClient(admin, "commande.refus@example.cg");
        long articleId = creerArticle(admin, "Article rare", "500", 2, "FOURNITURES");

        // Stock insuffisant (2 disponibles, 3 demandés) -> 400 règle métier, stock inchangé
        MvcResult stockInsuffisant = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, 3))))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurStock = json(stockInsuffisant);
        assertThat(erreurStock.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurStock.get("detail").asString()).contains("Stock insuffisant").contains("Article rare");
        assertThat(stockArticle(admin, articleId)).isEqualTo(2);

        // Client inexistant -> 404
        MvcResult clientInconnu = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(99999999L, ligne(articleId, 1))))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(clientInconnu).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(json(clientInconnu).get("detail").asString()).contains("Client introuvable");

        // Article inexistant -> 404
        MvcResult articleInconnu = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(99999999L, 1))))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(articleInconnu).get("detail").asString()).contains("Article introuvable");

        // Même article en double dans les lignes -> 400 règle métier
        MvcResult doublon = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, 1) + "," + ligne(articleId, 1))))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(doublon).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(doublon).get("detail").asString()).contains("apparaît plusieurs fois");

        // Lignes vides -> 400 validation
        MvcResult lignesVides = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":" + clientId + ",\"lignes\":[]}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurVide = json(lignesVides);
        assertThat(erreurVide.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurVide.get("erreurs").has("lignes")).isTrue();

        // Quantité nulle -> 400 validation sur le champ imbriqué
        MvcResult quantiteNulle = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, 0))))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurQuantite = json(quantiteNulle);
        assertThat(erreurQuantite.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurQuantite.get("erreurs").has("lignes[0].quantite")).isTrue();

        // Client obligatoire manquant -> 400 validation
        MvcResult clientManquant = mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lignes\":[" + ligne(articleId, 1) + "]}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(clientManquant).get("erreurs").has("clientId")).isTrue();
    }

    @Test
    void modification_commande_en_attente() throws Exception {
        String admin = jetonAdmin();
        long clientId = creerClient(admin, "commande.modif@example.cg");
        long autreClientId = creerClient(admin, "commande.modif.autre@example.cg");
        long articleA = creerArticle(admin, "Article modif A", "2000.50", 10, "FOURNITURES");
        long articleB = creerArticle(admin, "Article modif B", "500.00", 10, "FOURNITURES");

        JsonNode cree = creerCommande(admin, clientId, articleA, 3);
        long id = cree.get("id").asLong();
        assertThat(stockArticle(admin, articleA)).isEqualTo(7);

        // Modification des lignes : stock restauré puis re-réservé (10 - 4 = 6), montant recalculé
        JsonNode modifiee = json(mockMvc.perform(put("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleA, 4))))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(modifiee.get("montantTotal").decimalValue()).isEqualByComparingTo("8002.00");
        assertThat(modifiee.get("lignes").size()).isEqualTo(1);
        assertThat(modifiee.get("lignes").get(0).get("quantite").asInt()).isEqualTo(4);
        assertThat(stockArticle(admin, articleA)).isEqualTo(6);

        // Nouveau client et nouvelle ligne : l'ancien article est intégralement restitué
        JsonNode modifiee2 = json(mockMvc.perform(put("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(autreClientId, ligne(articleB, 2))))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(modifiee2.get("clientId").asLong()).isEqualTo(autreClientId);
        assertThat(modifiee2.get("montantTotal").decimalValue()).isEqualByComparingTo("1000.00");
        assertThat(stockArticle(admin, articleA)).isEqualTo(10);
        assertThat(stockArticle(admin, articleB)).isEqualTo(8);

        // Stock insuffisant lors de la modification d'une autre commande -> 400 règle métier
        JsonNode autreCommande = creerCommande(admin, clientId, articleA, 1);
        MvcResult refus = mockMvc.perform(put("/api/v1/commandes/" + autreCommande.get("id").asLong())
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleB, 11))))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(refus).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(refus).get("detail").asString()).contains("Stock insuffisant");

        // Commande confirmée : modification interdite
        changerStatut(admin, id, "CONFIRMEE").andExpect(status().isOk());
        MvcResult apresConfirmation = mockMvc.perform(put("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(autreClientId, ligne(articleB, 1))))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(apresConfirmation).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(apresConfirmation).get("detail").asString()).contains("EN_ATTENTE");

        // Commande inexistante -> 404
        MvcResult inexistante = mockMvc.perform(put("/api/v1/commandes/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleA, 1))))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistante).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void machine_a_etats_des_statuts() throws Exception {
        String admin = jetonAdmin();
        long clientId = creerClient(admin, "commande.statuts@example.cg");
        long articleId = creerArticle(admin, "Article statuts", "1000", 10, "FOURNITURES");
        JsonNode cree = creerCommande(admin, clientId, articleId, 2);
        long id = cree.get("id").asLong();
        assertThat(stockArticle(admin, articleId)).isEqualTo(8);

        // Même statut -> 400
        MvcResult memeStatut = changerStatut(admin, id, "EN_ATTENTE")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(memeStatut).get("detail").asString()).contains("déjà au statut EN_ATTENTE");

        // Transition interdite EN_ATTENTE -> EXPEDIEE -> 400
        MvcResult transitionInterdite = changerStatut(admin, id, "EXPEDIEE")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(transitionInterdite).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(transitionInterdite).get("detail").asString()).contains("Transition de statut invalide");

        // Statut inconnu (enum JSON invalide) -> 400 CORPS_REQUETE_INVALIDE
        MvcResult statutInconnu = changerStatut(admin, id, "INCONNU")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(statutInconnu).get("code").asString()).isEqualTo("CORPS_REQUETE_INVALIDE");

        // Statut absent -> 400 VALIDATION_ECHOUEE
        MvcResult statutAbsent = mockMvc.perform(patch("/api/v1/commandes/" + id + "/statut")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(statutAbsent).get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(json(statutAbsent).get("erreurs").has("statut")).isTrue();

        // Cycle nominal : EN_ATTENTE -> CONFIRMEE -> EN_PREPARATION -> EXPEDIEE -> LIVREE
        for (String etape : List.of("CONFIRMEE", "EN_PREPARATION", "EXPEDIEE", "LIVREE")) {
            JsonNode etat = json(changerStatut(admin, id, etape)
                    .andExpect(status().isOk()).andReturn());
            assertThat(etat.get("statut").asString()).isEqualTo(etape);
        }

        // LIVREE est terminal : plus aucune transition possible
        MvcResult terminal = changerStatut(admin, id, "ANNULEE")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(terminal).get("detail").asString()).contains("statut terminal");
        MvcResult dejaLivree = changerStatut(admin, id, "LIVREE")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(dejaLivree).get("detail").asString()).contains("déjà au statut LIVREE");

        // Une commande livrée ne peut plus être modifiée ni supprimée ; le stock reste réservé
        MvcResult modificationRefusee = mockMvc.perform(put("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, 1))))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(modificationRefusee).get("detail").asString()).contains("EN_ATTENTE");
        MvcResult suppressionRefusee = mockMvc.perform(delete("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(suppressionRefusee).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(json(suppressionRefusee).get("detail").asString()).contains("EN_ATTENTE ou ANNULEE");
        assertThat(stockArticle(admin, articleId)).isEqualTo(8);
    }

    @Test
    void annulation_restaure_le_stock_et_suppression_selon_statut() throws Exception {
        String admin = jetonAdmin();
        long clientId = creerClient(admin, "commande.annulation@example.cg");
        long articleId = creerArticle(admin, "Article annulation", "1000", 10, "FOURNITURES");

        // Création (stock 10 -> 7) puis annulation (stock restauré à 10)
        JsonNode commande = creerCommande(admin, clientId, articleId, 3);
        long id = commande.get("id").asLong();
        assertThat(stockArticle(admin, articleId)).isEqualTo(7);
        JsonNode annulee = json(changerStatut(admin, id, "ANNULEE")
                .andExpect(status().isOk()).andReturn());
        assertThat(annulee.get("statut").asString()).isEqualTo("ANNULEE");
        assertThat(stockArticle(admin, articleId)).isEqualTo(10);

        // ANNULEE est terminal et ne peut plus être modifiée ni re-confirmée
        MvcResult reConfirmation = changerStatut(admin, id, "CONFIRMEE")
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(json(reConfirmation).get("detail").asString()).contains("statut terminal");
        mockMvc.perform(put("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpsCommande(clientId, ligne(articleId, 1))))
                .andExpect(status().isBadRequest());

        // Suppression d'une commande ANNULEE : 204, le stock n'est pas restauré une seconde fois
        mockMvc.perform(delete("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/commandes/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        assertThat(stockArticle(admin, articleId)).isEqualTo(10);

        // Suppression d'une commande EN_ATTENTE : le stock réservé est restauré
        JsonNode commande2 = creerCommande(admin, clientId, articleId, 4);
        long id2 = commande2.get("id").asLong();
        assertThat(stockArticle(admin, articleId)).isEqualTo(6);
        mockMvc.perform(delete("/api/v1/commandes/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/commandes/" + id2)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        assertThat(stockArticle(admin, articleId)).isEqualTo(10);

        // Suppression impossible pour une commande CONFIRMEE ; le stock reste réservé
        JsonNode commande3 = creerCommande(admin, clientId, articleId, 2);
        long id3 = commande3.get("id").asLong();
        changerStatut(admin, id3, "CONFIRMEE").andExpect(status().isOk());
        MvcResult refus = mockMvc.perform(delete("/api/v1/commandes/" + id3)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(refus).get("detail").asString()).contains("EN_ATTENTE ou ANNULEE");
        assertThat(stockArticle(admin, articleId)).isEqualTo(8);

        // Commande inexistante -> 404
        mockMvc.perform(delete("/api/v1/commandes/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }
}
