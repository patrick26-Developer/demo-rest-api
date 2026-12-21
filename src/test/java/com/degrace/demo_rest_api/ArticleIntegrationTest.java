// Package racine : tests d'intégration du catalogue des articles
package com.degrace.demo_rest_api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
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
 * Tests d'intégration des articles : liste du seed, pagination, tri simple et multi-champs,
 * filtres combinés, CRUD, validation et contraintes de suppression.
 * Le seed fournit 10 articles (identifiants 1 à 10 sur une base vierge).
 */
class ArticleIntegrationTest extends AbstractIntegrationTest {

    // Liste les libellés d'une page d'articles
    private static List<String> libelles(JsonNode page) {
        List<String> resultat = new ArrayList<>();
        for (JsonNode article : page.get("contenu")) {
            resultat.add(article.get("libelle").asString());
        }
        return resultat;
    }

    // Liste les identifiants d'une page d'articles
    private static List<Long> identifiants(JsonNode page) {
        List<Long> resultat = new ArrayList<>();
        for (JsonNode article : page.get("contenu")) {
            resultat.add(article.get("id").asLong());
        }
        return resultat;
    }

    // Appelle GET /api/v1/articles avec des paramètres alternés nom/valeur et vérifie le statut 200
    private JsonNode lister(String jeton, String... parametres) throws Exception {
        MockHttpServletRequestBuilder requete = get("/api/v1/articles")
                .header(HttpHeaders.AUTHORIZATION, bearer(jeton));
        for (int i = 0; i + 1 < parametres.length; i += 2) {
            requete.param(parametres[i], parametres[i + 1]);
        }
        MvcResult resultat = mockMvc.perform(requete).andExpect(status().isOk()).andReturn();
        return json(resultat);
    }

    @Test
    void liste_seed_tri_par_defaut_et_pagination() throws Exception {
        String admin = jetonAdmin();

        // Page 0 sur 3 (10 articles, taille 4)
        JsonNode page0 = lister(admin, "size", "4");
        assertThat(page0.get("page").asInt()).isZero();
        assertThat(page0.get("taille").asInt()).isEqualTo(4);
        assertThat(page0.get("totalElements").asLong()).isEqualTo(10);
        assertThat(page0.get("totalPages").asInt()).isEqualTo(3);
        assertThat(page0.get("nombreElements").asInt()).isEqualTo(4);
        assertThat(page0.get("premiere").asBoolean()).isTrue();
        assertThat(page0.get("derniere").asBoolean()).isFalse();
        assertThat(page0.get("vide").asBoolean()).isFalse();
        assertThat(page0.get("contenu").size()).isEqualTo(4);

        // Page 1 : ni première ni dernière
        JsonNode page1 = lister(admin, "page", "1", "size", "4");
        assertThat(page1.get("page").asInt()).isEqualTo(1);
        assertThat(page1.get("nombreElements").asInt()).isEqualTo(4);
        assertThat(page1.get("premiere").asBoolean()).isFalse();
        assertThat(page1.get("derniere").asBoolean()).isFalse();

        // Page 2 : dernière page partielle (2 éléments)
        JsonNode page2 = lister(admin, "page", "2", "size", "4");
        assertThat(page2.get("contenu").size()).isEqualTo(2);
        assertThat(page2.get("nombreElements").asInt()).isEqualTo(2);
        assertThat(page2.get("premiere").asBoolean()).isFalse();
        assertThat(page2.get("derniere").asBoolean()).isTrue();

        // Page au-delà de la dernière : page vide cohérente
        JsonNode page5 = lister(admin, "page", "5", "size", "4");
        assertThat(page5.get("contenu").size()).isZero();
        assertThat(page5.get("vide").asBoolean()).isTrue();
        assertThat(page5.get("nombreElements").asInt()).isZero();
        assertThat(page5.get("totalElements").asLong()).isEqualTo(10);

        // Toutes les pages cumulées couvrent les 10 articles sans doublon
        List<Long> tous = new ArrayList<>();
        for (int page = 0; page <= 2; page++) {
            tous.addAll(identifiants(lister(admin, "page", String.valueOf(page), "size", "4")));
        }
        assertThat(tous).hasSize(10);
        assertThat(new HashSet<>(tous)).hasSize(10);

        // Le tri par défaut est libelle,asc : identique à un tri explicite
        JsonNode parDefaut = lister(admin, "size", "100");
        JsonNode triExplicite = lister(admin, "size", "100", "sort", "libelle,asc");
        assertThat(identifiants(parDefaut)).containsExactlyElementsOf(identifiants(triExplicite));

        // Pagination de 3 par page : 4 pages, la dernière contient 1 élément
        JsonNode dernierePage = lister(admin, "page", "3", "size", "3");
        assertThat(dernierePage.get("totalPages").asInt()).isEqualTo(4);
        assertThat(dernierePage.get("nombreElements").asInt()).isEqualTo(1);
        assertThat(dernierePage.get("derniere").asBoolean()).isTrue();
    }

    @Test
    void tri_par_prix_descendant_multi_tri_et_tri_invalide() throws Exception {
        String admin = jetonAdmin();

        // Tri simple éclaté par Spring MVC : sort=prix,desc arrive sous la forme ["prix", "desc"]
        // Le second tri (libelle,asc) départage les deux articles à 500.
        JsonNode parPrix = lister(admin, "size", "100", "sort", "prix,desc", "sort", "libelle,asc");
        assertThat(parPrix.get("contenu").size()).isEqualTo(10);
        assertThat(libelles(parPrix).get(0)).isEqualTo("Sac à dos");      // 12000
        assertThat(libelles(parPrix).get(1)).isEqualTo("Calculatrice");   // 8500
        assertThat(libelles(parPrix).get(2)).isEqualTo("Trousse");        // 3500
        assertThat(libelles(parPrix).get(9)).isEqualTo("Gomme");          // 250
        assertThat(libelles(parPrix).indexOf("Stylo")).isLessThan(libelles(parPrix).indexOf("Stylo rouge"));
        List<BigDecimal> prix = new ArrayList<>();
        for (JsonNode article : parPrix.get("contenu")) {
            prix.add(article.get("prix").decimalValue());
        }
        for (int i = 1; i < prix.size(); i++) {
            assertThat(prix.get(i - 1)).isGreaterThanOrEqualTo(prix.get(i));
        }

        // Multi-tri : catégorie croissante puis prix décroissant
        // Catégories (texte) : FOURNITURES (3), INFORMATIQUE (1), PAPETERIE (6)
        JsonNode multi = lister(admin, "size", "100", "sort", "categorie,asc", "sort", "prix,desc");
        List<String> categories = new ArrayList<>();
        for (JsonNode article : multi.get("contenu")) {
            categories.add(article.get("categorie").asString());
        }
        assertThat(categories).containsExactly(
                "FOURNITURES", "FOURNITURES", "FOURNITURES", "INFORMATIQUE",
                "PAPETERIE", "PAPETERIE", "PAPETERIE", "PAPETERIE", "PAPETERIE", "PAPETERIE");
        List<String> libellesMulti = libelles(multi);
        assertThat(libellesMulti.subList(0, 5))
                .containsExactly("Sac à dos", "Trousse", "Règle 30 cm", "Calculatrice", "Classeur");
        assertThat(libellesMulti.subList(5, 7)).containsExactly("Cahier 200p", "Cahier 100p");
        assertThat(libellesMulti.subList(7, 9)).containsExactlyInAnyOrder("Stylo", "Stylo rouge");
        assertThat(libellesMulti.get(9)).isEqualTo("Gomme");

        // Champ seul : direction par défaut asc ; les stocks du seed sont tous distincts
        JsonNode parStock = lister(admin, "size", "100", "sort", "stock");
        List<Integer> stocks = new ArrayList<>();
        for (JsonNode article : parStock.get("contenu")) {
            stocks.add(article.get("stock").asInt());
        }
        assertThat(stocks).containsExactly(14, 24, 35, 39, 60, 79, 116, 148, 198, 298);
        assertThat(libelles(parStock).get(0)).isEqualTo("Calculatrice");
        assertThat(libelles(parStock).get(9)).isEqualTo("Gomme");

        // Champ non autorisé, direction inconnue ou format invalide -> 400 TRI_INVALIDE
        for (String tri : List.of("inconnu,asc", "prix,descendant", "prix,asc,extra")) {
            MvcResult resultat = mockMvc.perform(get("/api/v1/articles")
                            .param("sort", tri)
                            .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                    .andExpect(status().isBadRequest())
                    .andReturn();
            assertThat(json(resultat).get("code").asString())
                    .as("tri '%s'", tri)
                    .isEqualTo("TRI_INVALIDE");
        }
    }

    @Test
    void filtres_recherche_categorie_prix_et_stock() throws Exception {
        String admin = jetonAdmin();

        // Filtre par catégorie
        assertThat(lister(admin, "categorie", "PAPETERIE").get("totalElements").asLong()).isEqualTo(6);
        assertThat(lister(admin, "categorie", "FOURNITURES").get("totalElements").asLong()).isEqualTo(3);
        JsonNode informatique = lister(admin, "categorie", "INFORMATIQUE");
        assertThat(informatique.get("totalElements").asLong()).isEqualTo(1);
        assertThat(libelles(informatique)).containsExactly("Calculatrice");

        // Plage de prix [1000, 4000] : Cahier 200p (1500), Classeur (2000), Trousse (3500)
        JsonNode plagePrix = lister(admin, "prixMin", "1000", "prixMax", "4000");
        assertThat(plagePrix.get("totalElements").asLong()).isEqualTo(3);
        assertThat(libelles(plagePrix)).containsExactlyInAnyOrder("Cahier 200p", "Classeur", "Trousse");

        // Plage de stock [10, 20] : seule la Calculatrice (stock 14)
        JsonNode plageStock = lister(admin, "stockMin", "10", "stockMax", "20");
        assertThat(plageStock.get("totalElements").asLong()).isEqualTo(1);
        assertThat(libelles(plageStock)).containsExactly("Calculatrice");
        assertThat(plageStock.get("contenu").get(0).get("stock").asInt()).isEqualTo(14);

        // Recherche insensible à la casse sur le libellé
        JsonNode recherche = lister(admin, "recherche", "STYLO");
        assertThat(recherche.get("totalElements").asLong()).isEqualTo(2);
        assertThat(libelles(recherche)).containsExactlyInAnyOrder("Stylo", "Stylo rouge");

        // Recherche sur la description
        JsonNode rechercheDescription = lister(admin, "recherche", "scientifique");
        assertThat(rechercheDescription.get("totalElements").asLong()).isEqualTo(1);
        assertThat(libelles(rechercheDescription)).containsExactly("Calculatrice");

        // Filtres combinés (ET logique) : FOURNITURES à 5000 maximum -> Règle (300) et Trousse (3500)
        JsonNode combine = lister(admin, "categorie", "FOURNITURES", "prixMax", "5000");
        assertThat(combine.get("totalElements").asLong()).isEqualTo(2);
        assertThat(libelles(combine)).containsExactlyInAnyOrder("Règle 30 cm", "Trousse");

        // enStock=true exclut un article en rupture créé pour le test
        creerArticle(admin, "Article en rupture", "100", 0, "AUTRE");
        assertThat(lister(admin, "size", "100").get("totalElements").asLong()).isEqualTo(11);
        JsonNode enStock = lister(admin, "size", "100", "enStock", "true");
        assertThat(enStock.get("totalElements").asLong()).isEqualTo(10);
        assertThat(libelles(enStock)).doesNotContain("Article en rupture");

        // Catégorie inconnue -> 400 avec erreur de liaison sur le champ
        MvcResult categorieInvalide = mockMvc.perform(get("/api/v1/articles")
                        .param("categorie", "INCONNUE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurCategorie = json(categorieInvalide);
        assertThat(erreurCategorie.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurCategorie.get("erreurs").has("categorie")).isTrue();

        // Pagination invalide -> 400 règle métier
        for (String[] parametre : List.of(new String[]{"page", "-1"}, new String[]{"size", "0"},
                new String[]{"size", "101"})) {
            MvcResult pagination = mockMvc.perform(get("/api/v1/articles")
                            .param(parametre[0], parametre[1])
                            .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                    .andExpect(status().isBadRequest())
                    .andReturn();
            assertThat(json(pagination).get("code").asString())
                    .as("%s=%s", parametre[0], parametre[1])
                    .isEqualTo("REGLE_METIER_NON_RESPECTEE");
        }
    }

    @Test
    void obtenir_article_404_parametre_invalide_et_methode_non_supporte() throws Exception {
        String admin = jetonAdmin();

        // Article du seed : Stylo (id 1), stock 200 - 2 réservés par la commande de démonstration
        JsonNode stylo = json(mockMvc.perform(get("/api/v1/articles/1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(stylo.get("id").asLong()).isEqualTo(1L);
        assertThat(stylo.get("libelle").asString()).isEqualTo("Stylo");
        assertThat(stylo.get("description").asString()).isEqualTo("Stylo à bille bleu");
        assertThat(stylo.get("poids").asDouble()).isEqualTo(0.02);
        assertThat(stylo.get("prix").decimalValue()).isEqualByComparingTo("500");
        assertThat(stylo.get("stock").asInt()).isEqualTo(198);
        assertThat(stylo.get("categorie").asString()).isEqualTo("PAPETERIE");
        assertThat(stylo.get("image").isNull()).isTrue();
        assertThat(Instant.parse(stylo.get("createdAt").asString())).isNotNull();
        assertThat(Instant.parse(stylo.get("updatedAt").asString())).isNotNull();

        // Article inexistant -> 404 ProblemDetail
        MvcResult inexistant = mockMvc.perform(get("/api/v1/articles/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn();
        JsonNode erreur404 = json(inexistant);
        assertThat(erreur404.get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(erreur404.get("detail").asString()).contains("99999999");
        assertThat(erreur404.get("instance").asString()).isEqualTo("/api/v1/articles/99999999");

        // Identifiant non numérique -> 400 PARAMETRE_INVALIDE
        MvcResult mauvaisId = mockMvc.perform(get("/api/v1/articles/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreur400 = json(mauvaisId);
        assertThat(erreur400.get("code").asString()).isEqualTo("PARAMETRE_INVALIDE");
        assertThat(erreur400.get("detail").asString()).contains("id");

        // Méthode PATCH non supportée sur la ressource -> 405 + méthodes autorisées
        MvcResult methode = mockMvc.perform(patch("/api/v1/articles/1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, org.hamcrest.Matchers.containsString("GET")))
                .andReturn();
        JsonNode erreur405 = json(methode);
        assertThat(erreur405.get("code").asString()).isEqualTo("METHODE_NON_SUPPORTEE");
        assertThat(erreur405.get("methodesAutorisees").isArray()).isTrue();
        assertThat(erreur405.get("methodesAutorisees").size()).isPositive();
    }

    @Test
    void creation_article_201_location_et_validation() throws Exception {
        String admin = jetonAdmin();

        MvcResult resultat = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle":"  Marqueur permanent  ","description":"Encre bleue","poids":0.03,
                                 "prix":750.50,"stock":40,"categorie":"PAPETERIE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();

        JsonNode cree = json(resultat);
        long id = cree.get("id").asLong();
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/v1/articles/" + id);
        assertThat(cree.get("libelle").asString()).isEqualTo("Marqueur permanent");
        assertThat(cree.get("description").asString()).isEqualTo("Encre bleue");
        assertThat(cree.get("poids").asDouble()).isEqualTo(0.03);
        assertThat(cree.get("prix").decimalValue()).isEqualByComparingTo("750.50");
        assertThat(cree.get("stock").asInt()).isEqualTo(40);
        assertThat(cree.get("categorie").asString()).isEqualTo("PAPETERIE");
        assertThat(cree.get("image").isNull()).isTrue();
        assertThat(Instant.parse(cree.get("createdAt").asString())).isNotNull();
        assertThat(Instant.parse(cree.get("updatedAt").asString())).isNotNull();

        // La ressource est accessible à l'URL de l'en-tête Location
        JsonNode relu = json(mockMvc.perform(get(resultat.getResponse().getHeader(HttpHeaders.LOCATION))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(relu.get("id").asLong()).isEqualTo(id);

        // Validation : chaque champ obligatoire en erreur est listé dans "erreurs"
        MvcResult invalide = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"\",\"poids\":null,\"prix\":-5,\"stock\":-1,\"categorie\":null}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreur = json(invalide);
        assertThat(erreur.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        for (String champ : List.of("libelle", "poids", "prix", "stock", "categorie")) {
            assertThat(erreur.get("erreurs").has(champ)).as("champ %s en erreur", champ).isTrue();
        }

        // Prix avec plus de 2 décimales -> 400 validation sur le champ prix
        MvcResult decimales = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Prix invalide\",\"poids\":1,\"prix\":10.123,\"stock\":1,\"categorie\":\"AUTRE\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(decimales).get("erreurs").has("prix")).isTrue();
    }

    @Test
    void modification_article_et_article_inexistant() throws Exception {
        String admin = jetonAdmin();
        long id = creerArticle(admin, "Article à modifier", "1000", 5, "FOURNITURES");
        JsonNode avant = json(mockMvc.perform(get("/api/v1/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());

        MvcResult resultat = mockMvc.perform(put("/api/v1/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle":"Article modifié","poids":1.25,"prix":2500.75,"stock":12,"categorie":"INFORMATIQUE"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode modifie = json(resultat);
        assertThat(modifie.get("id").asLong()).isEqualTo(id);
        assertThat(modifie.get("libelle").asString()).isEqualTo("Article modifié");
        assertThat(modifie.get("description").isNull()).isTrue();
        assertThat(modifie.get("poids").asDouble()).isEqualTo(1.25);
        assertThat(modifie.get("prix").decimalValue()).isEqualByComparingTo("2500.75");
        assertThat(modifie.get("stock").asInt()).isEqualTo(12);
        assertThat(modifie.get("categorie").asString()).isEqualTo("INFORMATIQUE");
        assertThat(modifie.get("createdAt").asString()).isEqualTo(avant.get("createdAt").asString());
        assertThat(modifie.get("updatedAt").asString()).isNotBlank();

        // Modification d'un article inexistant -> 404
        MvcResult inexistant = mockMvc.perform(put("/api/v1/articles/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"libelle":"Fantôme","poids":1,"prix":100,"stock":1,"categorie":"AUTRE"}
                                """))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
    }

    @Test
    void suppression_article_et_article_utilise_dans_une_commande() throws Exception {
        String admin = jetonAdmin();

        // Suppression d'un article libre : 204 puis 404
        long id = creerArticle(admin, "Article à supprimer", "100", 1, "AUTRE");
        mockMvc.perform(delete("/api/v1/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/articles/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());

        // Article référencé par une commande : suppression refusée (intégrité historique)
        long clientId = creerClient(admin, "suppression.article@example.cg");
        long articleId = creerArticle(admin, "Article commandé", "1000", 10, "FOURNITURES");
        mockMvc.perform(post("/api/v1/commandes")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":%d,\"lignes\":[{\"articleId\":%d,\"quantite\":1}]}"
                                .formatted(clientId, articleId)))
                .andExpect(status().isCreated());

        MvcResult refus = mockMvc.perform(delete("/api/v1/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreur = json(refus);
        assertThat(erreur.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreur.get("detail").asString()).contains("utilisé dans une ou plusieurs commandes");

        // Article du seed utilisé par la commande de démonstration n°1 : Stylo (id 1)
        MvcResult refusSeed = mockMvc.perform(delete("/api/v1/articles/1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(refusSeed).get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
    }
}
