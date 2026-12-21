// Package racine : tests d'intégration du format normalisé des erreurs (RFC 9457)
package com.degrace.demo_rest_api;

import com.degrace.demo_rest_api.config.RequestIdFilter;
import com.degrace.demo_rest_api.exception.GlobalExceptionHandler;
import com.degrace.demo_rest_api.exception.StorageException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration du format normalisé des erreurs :
 * structure ProblemDetail (RFC 9457) avec extensions code, timestamp, requestId et erreurs,
 * absence de fuite technique, en-tête X-Request-Id (fourni, généré ou remplacé),
 * erreurs de protocole (404, 405, 415) et de requête (400).
 * Les handlers 413, 409 (intégrité / concurrence) et 500 sont vérifiés par appel direct
 * du gestionnaire central, car ils ne sont pas déclenchables via MockMvc sans conteneur.
 */
class ErreursIntegrationTest extends AbstractIntegrationTest {

    // Format d'un UUID généré par RequestIdFilter
    private static final String REGEX_UUID =
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";

    // Gestionnaire central des exceptions (testé directement pour les cas hors MockMvc)
    @Autowired
    private GlobalExceptionHandler gestionnaireErreurs;

    // Extrait les valeurs texte d'un tableau JSON
    private static List<String> textes(JsonNode tableau) {
        List<String> resultat = new ArrayList<>();
        for (JsonNode element : tableau) {
            resultat.add(element.asString());
        }
        return resultat;
    }

    // Exécute un appel du gestionnaire d'erreurs avec un traceId MDC simulé (comme le ferait RequestIdFilter)
    private static ProblemDetail avecTraceId(String traceId, Supplier<ProblemDetail> appel) {
        MDC.put(RequestIdFilter.MDC_CLE, traceId);
        try {
            return appel.get();
        } finally {
            MDC.remove(RequestIdFilter.MDC_CLE);
        }
    }

    @Test
    void chemin_inconnu_404_authentifie_et_401_sans_jeton() throws Exception {
        // Chemin inconnu avec jeton valide : 404 ProblemDetail
        MvcResult resultat = mockMvc.perform(get("/api/v1/chemin-inexistant")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin())))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
        JsonNode erreur = json(resultat);
        assertThat(erreur.get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(erreur.get("title").asString()).isEqualTo("Ressource introuvable");
        assertThat(erreur.get("detail").asString()).contains("/api/v1/chemin-inexistant");
        assertThat(erreur.get("instance").asString()).isEqualTo("/api/v1/chemin-inexistant");
        assertThat(erreur.get("requestId").asString()).isEqualTo(resultat.getResponse().getHeader("X-Request-Id"));

        // Sans jeton, la chaîne de sécurité répond avant le routage : 401 ProblemDetail
        MvcResult sansJeton = mockMvc.perform(get("/api/v1/chemin-inexistant"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
        JsonNode erreur401 = json(sansJeton);
        assertThat(erreur401.get("code").asString()).isEqualTo("NON_AUTHENTIFIE");
        assertThat(erreur401.get("instance").asString()).isEqualTo("/api/v1/chemin-inexistant");
    }

    @Test
    void methode_non_supportee_405_et_type_media_non_supporte_415() throws Exception {
        String admin = jetonAdmin();

        // PATCH non supporté sur /api/v1/articles/{id} : 405 + méthodes autorisées
        MvcResult methode = mockMvc.perform(patch("/api/v1/articles/1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andReturn();
        JsonNode erreur405 = json(methode);
        assertThat(erreur405.get("code").asString()).isEqualTo("METHODE_NON_SUPPORTEE");
        assertThat(erreur405.get("title").asString()).isEqualTo("Méthode HTTP non supportée");
        assertThat(erreur405.get("detail").asString()).contains("PATCH");
        assertThat(erreur405.get("instance").asString()).isEqualTo("/api/v1/articles/1");
        assertThat(textes(erreur405.get("methodesAutorisees"))).contains("GET", "PUT", "DELETE");

        // Corps XML envoyé à un endpoint JSON : 415
        MvcResult media = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_XML)
                        .content("<article><libelle>Test</libelle></article>"))
                .andExpect(status().isUnsupportedMediaType())
                .andReturn();
        JsonNode erreur415 = json(media);
        assertThat(erreur415.get("code").asString()).isEqualTo("TYPE_MEDIA_NON_SUPPORTE");
        assertThat(erreur415.get("title").asString()).isEqualTo("Type de média non supporté");
        assertThat(erreur415.get("detail").asString()).contains("application/json");
        assertThat(erreur415.has("erreurs")).isFalse();
    }

    @Test
    void corps_json_invalide_renvoie_400_sans_detail_technique() throws Exception {
        String admin = jetonAdmin();

        // JSON syntaxiquement mal formé
        MvcResult malForme = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Test\","))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurMalForme = json(malForme);
        assertThat(erreurMalForme.get("code").asString()).isEqualTo("CORPS_REQUETE_INVALIDE");
        assertThat(erreurMalForme.get("title").asString()).isEqualTo("Corps de requête invalide");
        assertThat(erreurMalForme.get("detail").asString()).contains("absent ou mal formé");
        assertThat(erreurMalForme.has("erreurs")).isFalse();

        // Type de valeur incorrect (booléen attendu pour vip)
        MvcResult mauvaisType = mockMvc.perform(post("/api/v1/clients")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Type\",\"prenom\":\"Invalide\",\"email\":\"type.invalide@example.cg\","
                                + "\"vip\":\"peut-etre\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(mauvaisType).get("code").asString()).isEqualTo("CORPS_REQUETE_INVALIDE");

        // Valeur d'énumération inconnue
        MvcResult enumInconnu = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"libelle\":\"Enum\",\"poids\":1,\"prix\":10,\"stock\":1,\"categorie\":\"INCONNUE\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(enumInconnu).get("code").asString()).isEqualTo("CORPS_REQUETE_INVALIDE");

        // Corps absent
        MvcResult corpsAbsent = mockMvc.perform(post("/api/v1/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(corpsAbsent).get("code").asString()).isEqualTo("CORPS_REQUETE_INVALIDE");
    }

    @Test
    void parametres_de_requete_invalides_renvoient_400() throws Exception {
        String admin = jetonAdmin();

        // Identifiant non numérique -> PARAMETRE_INVALIDE
        MvcResult mauvaisId = mockMvc.perform(get("/api/v1/articles/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurId = json(mauvaisId);
        assertThat(erreurId.get("code").asString()).isEqualTo("PARAMETRE_INVALIDE");
        assertThat(erreurId.get("title").asString()).isEqualTo("Paramètre invalide");
        assertThat(erreurId.get("detail").asString()).contains("'id'").contains("Long");

        // Énumération inconnue dans un filtre -> VALIDATION_ECHOUEE avec erreurs par champ
        MvcResult categorie = mockMvc.perform(get("/api/v1/articles")
                        .param("categorie", "INCONNUE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurCategorie = json(categorie);
        assertThat(erreurCategorie.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurCategorie.get("title").asString()).isEqualTo("Données invalides");
        assertThat(erreurCategorie.get("erreurs").has("categorie")).isTrue();
        assertThat(erreurCategorie.get("erreurs").get("categorie").asString()).isNotBlank();

        // Date invalide dans un filtre
        MvcResult date = mockMvc.perform(get("/api/v1/commandes")
                        .param("dateDebut", "pas-une-date")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurDate = json(date);
        assertThat(erreurDate.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurDate.get("erreurs").has("dateDebut")).isTrue();

        // Nombre invalide dans un filtre
        MvcResult nombre = mockMvc.perform(get("/api/v1/articles")
                        .param("prixMin", "beaucoup")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurNombre = json(nombre);
        assertThat(erreurNombre.get("code").asString()).isEqualTo("VALIDATION_ECHOUEE");
        assertThat(erreurNombre.get("erreurs").has("prixMin")).isTrue();
    }

    @Test
    void structure_problemdetail_et_absence_de_fuite_technique() throws Exception {
        MvcResult resultat = mockMvc.perform(get("/api/v1/articles/99999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonAdmin()))
                        .header("X-Request-Id", "trace-test-0001"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string("X-Request-Id", "trace-test-0001"))
                .andReturn();

        // Type de contenu précis conforme au format ProblemDetail
        assertThat(resultat.getResponse().getContentType()).startsWith("application/problem+json");

        JsonNode erreur = json(resultat);
        assertThat(erreur.get("type").asString()).isEqualTo("about:blank");
        assertThat(erreur.get("title").asString()).isEqualTo("Ressource introuvable");
        assertThat(erreur.get("status").asInt()).isEqualTo(404);
        assertThat(erreur.get("detail").asString()).isEqualTo("Article introuvable : 99999999");
        assertThat(erreur.get("instance").asString()).isEqualTo("/api/v1/articles/99999999");
        assertThat(erreur.get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(Instant.parse(erreur.get("timestamp").asString())).isNotNull();
        assertThat(erreur.get("requestId").asString()).isEqualTo("trace-test-0001");

        // Champs exacts : ni trace d'exécution, ni message technique, ni carte d'erreurs hors validation
        assertThat(erreur.has("erreurs")).isFalse();
        for (String interdit : List.of("trace", "exception", "stackTrace", "errors", "message", "path", "error")) {
            assertThat(erreur.has(interdit)).as("champ interdit %s", interdit).isFalse();
        }
        assertThat(new ArrayList<>(erreur.propertyNames()))
                .containsExactlyInAnyOrder("type", "title", "status", "detail", "instance", "code", "timestamp",
                        "requestId");
    }

    @Test
    void x_request_id_genere_respecte_et_remplace_si_invalide() throws Exception {
        // Fourni et valide : conservé tel quel
        MvcResult fourni = mockMvc.perform(get("/actuator/health").header("X-Request-Id", "trace-test-0001"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "trace-test-0001"))
                .andReturn();
        assertThat(json(fourni).get("status").asString()).isEqualTo("UP");

        // Absent : UUID généré, différent à chaque requête
        String premier = mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-Id"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        String second = mockMvc.perform(get("/actuator/health"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertThat(premier).matches(REGEX_UUID);
        assertThat(second).matches(REGEX_UUID).isNotEqualTo(premier);

        // Fourni mais invalide (trop court, espaces, trop long) : remplacé par un UUID
        for (String invalide : List.of("court", "trace avec espaces", "a".repeat(65))) {
            MvcResult resultat = mockMvc.perform(get("/actuator/health").header("X-Request-Id", invalide))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("X-Request-Id"))
                    .andReturn();
            assertThat(resultat.getResponse().getHeader("X-Request-Id"))
                    .as("en-tête %s", invalide)
                    .matches(REGEX_UUID)
                    .isNotEqualTo(invalide);
        }

        // Le requestId de l'en-tête est repris dans le corps des erreurs 401 (filtre de sécurité)
        MvcResult erreur401 = mockMvc.perform(get("/api/v1/articles").header("X-Request-Id", "trace-401-0001"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", "trace-401-0001"))
                .andReturn();
        JsonNode corps401 = json(erreur401);
        assertThat(corps401.get("requestId").asString()).isEqualTo("trace-401-0001");
        assertThat(corps401.get("code").asString()).isEqualTo("NON_AUTHENTIFIE");

        // En-tête invalide sur une erreur : l'UUID généré se retrouve dans l'en-tête et dans le corps
        MvcResult erreur401Invalide = mockMvc.perform(get("/api/v1/articles").header("X-Request-Id", "mauvais"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        String uuidGenere = erreur401Invalide.getResponse().getHeader("X-Request-Id");
        assertThat(uuidGenere).matches(REGEX_UUID).isNotEqualTo("mauvais");
        assertThat(json(erreur401Invalide).get("requestId").asString()).isEqualTo(uuidGenere);

        // 403 par règle @PreAuthorize : même corrélation par X-Request-Id
        MvcResult erreur403 = mockMvc.perform(get("/api/v1/utilisateurs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(jetonLecteur()))
                        .header("X-Request-Id", "trace-403-0001"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("X-Request-Id", "trace-403-0001"))
                .andReturn();
        JsonNode corps403 = json(erreur403);
        assertThat(corps403.get("code").asString()).isEqualTo("ACCES_REFUSE");
        assertThat(corps403.get("requestId").asString()).isEqualTo("trace-403-0001");
    }

    @Test
    void gestionnaires_directs_413_409_et_500_sans_fuite() {
        // 413 : dépassement de la taille multipart (rejeté par le conteneur en production, hors MockMvc)
        MockHttpServletRequest requeteUpload = new MockHttpServletRequest("POST", "/api/v1/fichiers");
        ProblemDetail probleme413 = avecTraceId("direct-413-0001",
                () -> gestionnaireErreurs.gererFichierTropVolumineux(
                        new MaxUploadSizeExceededException(5L * 1024 * 1024), requeteUpload));
        assertThat(probleme413.getStatus()).isEqualTo(413);
        assertThat(probleme413.getStatus()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE.value());
        assertThat(probleme413.getTitle()).isEqualTo("Fichier trop volumineux");
        assertThat(probleme413.getDetail()).isEqualTo("Le fichier envoyé dépasse la taille maximale autorisée.");
        assertThat(probleme413.getInstance()).isEqualTo(URI.create("/api/v1/fichiers"));
        Map<String, Object> props413 = probleme413.getProperties();
        assertThat(props413).isNotNull();
        assertThat(props413.get("code")).isEqualTo("FICHIER_TROP_VOLUMINEUX");
        assertThat(props413.get("timestamp")).isInstanceOf(Instant.class);
        assertThat(props413.get("requestId")).isEqualTo("direct-413-0001");
        assertThat(props413).doesNotContainKey("erreurs");

        // 409 : violation d'intégrité (filet de sécurité base de données), message interne non divulgué
        MockHttpServletRequest requeteConflit = new MockHttpServletRequest("POST", "/api/v1/clients");
        ProblemDetail probleme409 = gestionnaireErreurs.gererViolationIntegrite(
                new DataIntegrityViolationException("duplicate key value violates unique constraint secret"),
                requeteConflit);
        assertThat(probleme409.getStatus()).isEqualTo(409);
        assertThat(probleme409.getTitle()).isEqualTo("Conflit de données");
        assertThat(probleme409.getProperties().get("code")).isEqualTo("CONFLIT_DONNEES");
        assertThat(probleme409.getDetail()).doesNotContain("duplicate key").doesNotContain("secret");

        // 409 : conflit de concurrence (verrou optimiste @Version)
        ProblemDetail problemeConcurrence = gestionnaireErreurs.gererConflitConcurrence(
                new OptimisticLockingFailureException("row was updated by another transaction"), requeteConflit);
        assertThat(problemeConcurrence.getStatus()).isEqualTo(409);
        assertThat(problemeConcurrence.getTitle()).isEqualTo("Conflit de concurrence");
        assertThat(problemeConcurrence.getProperties().get("code")).isEqualTo("CONFLIT_CONCURRENCE");
        assertThat(problemeConcurrence.getDetail()).contains("Rechargez les données");

        // 500 : erreur de stockage, chemin interne non divulgué
        MockHttpServletRequest requeteFichier = new MockHttpServletRequest("GET", "/api/v1/fichiers/1/contenu");
        ProblemDetail problemeStockage = gestionnaireErreurs.gererErreurStockage(
                new StorageException("Chemin interne introuvable : /var/secret/fichier"), requeteFichier);
        assertThat(problemeStockage.getStatus()).isEqualTo(500);
        assertThat(problemeStockage.getTitle()).isEqualTo("Erreur de stockage");
        assertThat(problemeStockage.getProperties().get("code")).isEqualTo("ERREUR_STOCKAGE");
        assertThat(problemeStockage.getDetail()).doesNotContain("/var/secret").doesNotContain("Chemin interne");

        // 500 : exception inattendue, message générique et requestId journalisé côté serveur
        MockHttpServletRequest requeteArticles = new MockHttpServletRequest("GET", "/api/v1/articles/42");
        ProblemDetail probleme500 = avecTraceId("direct-500-0001",
                () -> gestionnaireErreurs.gererErreurInattendue(
                        new IllegalStateException("secret interne"), requeteArticles));
        assertThat(probleme500.getStatus()).isEqualTo(500);
        assertThat(probleme500.getTitle()).isEqualTo("Erreur interne du serveur");
        assertThat(probleme500.getDetail()).doesNotContain("secret interne").contains("identifiant de requête");
        assertThat(probleme500.getInstance()).isEqualTo(URI.create("/api/v1/articles/42"));
        assertThat(probleme500.getProperties().get("code")).isEqualTo("ERREUR_INTERNE");
        assertThat(probleme500.getProperties().get("timestamp")).isInstanceOf(Instant.class);
        assertThat(probleme500.getProperties().get("requestId")).isEqualTo("direct-500-0001");
    }
}
