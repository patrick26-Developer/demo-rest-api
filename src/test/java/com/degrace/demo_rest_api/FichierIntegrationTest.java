// Package racine : tests d'intégration des fichiers et des images d'articles
package com.degrace.demo_rest_api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration des fichiers et des images d'articles :
 * upload multipart avec détection du type réel, métadonnées, affichage inline,
 * téléchargement en pièce jointe, liste/recherche/filtre/tri, gestion de l'image
 * d'un article (dépôt, remplacement, suppression) et contrôles de permissions.
 */
class FichierIntegrationTest extends AbstractIntegrationTest {

    // Image PNG valide minimale (1 x 1 pixel) encodée en base 64
    private static final byte[] CONTENU_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=");
    // Variante plus lourde du même PNG (octets ajoutés après la signature) pour tester le tri par taille
    private static final byte[] CONTENU_PNG_V2 = concatener(CONTENU_PNG, "v2".getBytes(StandardCharsets.US_ASCII));
    // En-tête GIF minimal : la détection ne se base que sur la signature binaire
    private static final byte[] CONTENU_GIF = "GIF89a-donnees-de-test".getBytes(StandardCharsets.US_ASCII);

    // Concatène deux tableaux d'octets
    private static byte[] concatener(byte[] debut, byte[] fin) {
        byte[] resultat = new byte[debut.length + fin.length];
        System.arraycopy(debut, 0, resultat, 0, debut.length);
        System.arraycopy(fin, 0, resultat, debut.length, fin.length);
        return resultat;
    }

    // Calcule l'empreinte SHA-256 hexadécimale attendue d'un contenu
    private static String sha256Hex(byte[] octets) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }

    // Construit la partie multipart "fichier" attendue par les contrôleurs
    private static MockMultipartFile partie(String nomFichier, String typeDeclare, byte[] contenu) {
        return new MockMultipartFile("fichier", nomFichier, typeDeclare, contenu);
    }

    // Dépose un fichier via l'API générique (201 attendu) et retourne la réponse JSON
    private JsonNode deposer(String jeton, String nomFichier, String typeDeclare, byte[] contenu) throws Exception {
        MvcResult resultat = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie(nomFichier, typeDeclare, contenu))
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();
        JsonNode reponse = json(resultat);
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("/api/v1/fichiers/" + reponse.get("id").asLong());
        return reponse;
    }

    // Dépose une image sur un article (200 attendu) et retourne l'article JSON mis à jour
    private JsonNode deposerImageArticle(String jeton, long articleId, String nomFichier,
                                         String typeDeclare, byte[] contenu) throws Exception {
        MvcResult resultat = mockMvc.perform(multipart("/api/v1/articles/" + articleId + "/image")
                        .file(partie(nomFichier, typeDeclare, contenu))
                        .header(HttpHeaders.AUTHORIZATION, bearer(jeton)))
                .andExpect(status().isOk())
                .andReturn();
        return json(resultat);
    }

    @Test
    void upload_metadonnees_affichage_inline_et_telechargement() throws Exception {
        String admin = jetonAdmin();
        String lecteur = jetonLecteur();

        MvcResult resultat = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("photo.png", "image/png", CONTENU_PNG))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn();
        JsonNode cree = json(resultat);
        long id = cree.get("id").asLong();

        // Métadonnées complètes : nom, type réel, taille, empreinte, auteur et URL d'accès
        assertThat(resultat.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/v1/fichiers/" + id);
        assertThat(cree.get("nomOriginal").asString()).isEqualTo("photo.png");
        assertThat(cree.get("typeContenu").asString()).isEqualTo("image/png");
        assertThat(cree.get("taille").asLong()).isEqualTo(CONTENU_PNG.length);
        assertThat(cree.get("hashSha256").asString()).isEqualTo(sha256Hex(CONTENU_PNG)).matches("[0-9a-f]{64}");
        assertThat(cree.get("uploadePar").asString()).isEqualTo(EMAIL_ADMIN);
        assertThat(cree.get("urlContenu").asString()).isEqualTo("/api/v1/fichiers/" + id + "/contenu");
        assertThat(cree.get("urlTelechargement").asString()).isEqualTo("/api/v1/fichiers/" + id + "/telecharger");
        assertThat(Instant.parse(cree.get("createdAt").asString())).isNotNull();

        // Métadonnées relues par un simple lecteur
        JsonNode lues = json(mockMvc.perform(get("/api/v1/fichiers/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(lues.get("id").asLong()).isEqualTo(id);
        assertThat(lues.get("nomOriginal").asString()).isEqualTo("photo.png");
        assertThat(lues.get("hashSha256").asString()).isEqualTo(sha256Hex(CONTENU_PNG));

        // Affichage inline : type réel, longueur, disposition inline, cache privé
        MvcResult contenu = mockMvc.perform(get("/api/v1/fichiers/" + id + "/contenu")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/png")))
                .andExpect(header().string(HttpHeaders.CONTENT_LENGTH, String.valueOf(CONTENU_PNG.length)))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("inline")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-cache")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andReturn();
        assertThat(contenu.getResponse().getContentAsByteArray()).isEqualTo(CONTENU_PNG);

        // Téléchargement en pièce jointe
        MvcResult telechargement = mockMvc.perform(get("/api/v1/fichiers/" + id + "/telecharger")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/png")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("photo.png")))
                .andReturn();
        assertThat(telechargement.getResponse().getContentAsByteArray()).isEqualTo(CONTENU_PNG);

        // Fichier inexistant : métadonnées, contenu et téléchargement -> 404 ProblemDetail
        for (String chemin : List.of("/api/v1/fichiers/99999999", "/api/v1/fichiers/99999999/contenu",
                "/api/v1/fichiers/99999999/telecharger")) {
            MvcResult inexistant = mockMvc.perform(get(chemin)
                            .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/problem+json")))
                    .andReturn();
            assertThat(json(inexistant).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        }
    }

    @Test
    void nom_original_nettoye_et_type_declare_ignore() throws Exception {
        String admin = jetonAdmin();

        // Chemin Windows dans le nom d'origine : seul le nom du fichier est conservé
        JsonNode windows = deposer(admin, "..\\..\\evil.png", "application/octet-stream", CONTENU_PNG);
        assertThat(windows.get("nomOriginal").asString()).isEqualTo("evil.png");
        // La signature binaire réelle (PNG) prime sur le type déclaré par le client
        assertThat(windows.get("typeContenu").asString()).isEqualTo("image/png");

        // Chemin Unix dans le nom d'origine
        JsonNode unix = deposer(admin, "/tmp/dossier/photo.png", "image/png", CONTENU_PNG);
        assertThat(unix.get("nomOriginal").asString()).isEqualTo("photo.png");

        // GIF déclaré en JPEG : détecté par sa signature réelle
        JsonNode gif = deposer(admin, "animation.bin", "image/jpeg", CONTENU_GIF);
        assertThat(gif.get("typeContenu").asString()).isEqualTo("image/gif");
        assertThat(gif.get("taille").asLong()).isEqualTo(CONTENU_GIF.length);
        assertThat(gif.get("urlContenu").asString()).endsWith("/contenu");
    }

    @Test
    void liste_recherche_filtre_type_et_tri_par_taille() throws Exception {
        String admin = jetonAdmin();
        String lecteur = jetonLecteur();
        deposer(admin, "alpha.png", "image/png", CONTENU_PNG);
        deposer(admin, "beta.gif", "image/gif", CONTENU_GIF);
        deposer(admin, "gamma.png", "image/png", CONTENU_PNG_V2);

        // Recherche insensible à la casse sur le nom d'origine
        JsonNode recherche = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("recherche", "ALPHA")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(recherche.get("totalElements").asLong()).isEqualTo(1);
        assertThat(recherche.get("contenu").get(0).get("nomOriginal").asString()).isEqualTo("alpha.png");

        // Filtre sur le type MIME (casse ignorée côté filtre)
        JsonNode gif = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("typeContenu", "IMAGE/GIF")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(gif.get("totalElements").asLong()).isEqualTo(1);
        assertThat(gif.get("contenu").get(0).get("typeContenu").asString()).isEqualTo("image/gif");

        JsonNode png = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("typeContenu", "image/png")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(png.get("totalElements").asLong()).isEqualTo(2);
        for (JsonNode fichier : png.get("contenu")) {
            assertThat(fichier.get("typeContenu").asString()).isEqualTo("image/png");
        }

        // Tri par taille décroissante : gamma.png (variante agrandie), alpha.png, beta.gif
        JsonNode triee = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("sort", "taille,desc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(triee.get("totalElements").asLong()).isEqualTo(3);
        assertThat(triee.get("contenu").size()).isEqualTo(3);
        List<String> noms = new ArrayList<>();
        long taillePrecedente = Long.MAX_VALUE;
        for (JsonNode fichier : triee.get("contenu")) {
            noms.add(fichier.get("nomOriginal").asString());
            long taille = fichier.get("taille").asLong();
            assertThat(taille).isLessThanOrEqualTo(taillePrecedente);
            taillePrecedente = taille;
        }
        assertThat(noms).containsExactly("gamma.png", "alpha.png", "beta.gif");

        // Aucun résultat ; le caractère % est échappé et ne sert pas de joker
        JsonNode vide = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("recherche", "zzz")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(vide.get("totalElements").asLong()).isZero();
        assertThat(vide.get("vide").asBoolean()).isTrue();

        JsonNode joker = json(mockMvc.perform(get("/api/v1/fichiers")
                        .param("recherche", "%")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(joker.get("totalElements").asLong()).isZero();
    }

    @Test
    void image_d_article_upload_remplacement_et_suppression() throws Exception {
        String admin = jetonAdmin();
        String lecteur = jetonLecteur();
        long articleId = creerArticle(admin, "Article avec image", "1500", 5, "FOURNITURES");

        // Dépôt de l'image principale de l'article
        JsonNode article = deposerImageArticle(admin, articleId, "illustration.png", "image/png", CONTENU_PNG);
        assertThat(article.get("id").asLong()).isEqualTo(articleId);
        JsonNode image = article.get("image");
        assertThat(image.isNull()).isFalse();
        long premiereImageId = image.get("id").asLong();
        assertThat(image.get("nomOriginal").asString()).isEqualTo("illustration.png");
        assertThat(image.get("typeContenu").asString()).isEqualTo("image/png");
        assertThat(image.get("taille").asLong()).isEqualTo(CONTENU_PNG.length);
        assertThat(image.get("uploadePar").asString()).isEqualTo(EMAIL_ADMIN);
        assertThat(image.get("urlContenu").asString()).isEqualTo("/api/v1/fichiers/" + premiereImageId + "/contenu");

        // Lecture de l'image de l'article par un lecteur (affichage inline)
        MvcResult imageLue = mockMvc.perform(get("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("image/png")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("inline")))
                .andReturn();
        assertThat(imageLue.getResponse().getContentAsByteArray()).isEqualTo(CONTENU_PNG);

        JsonNode articleRelu = json(mockMvc.perform(get("/api/v1/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(articleRelu.get("image").get("id").asLong()).isEqualTo(premiereImageId);

        // Remplacement de l'image : nouvelle image associée, ancienne supprimée
        JsonNode articleRemplace = deposerImageArticle(admin, articleId, "nouvelle-image.png", "image/png",
                CONTENU_PNG_V2);
        JsonNode nouvelleImage = articleRemplace.get("image");
        long secondeImageId = nouvelleImage.get("id").asLong();
        assertThat(secondeImageId).isNotEqualTo(premiereImageId);
        assertThat(nouvelleImage.get("nomOriginal").asString()).isEqualTo("nouvelle-image.png");
        assertThat(nouvelleImage.get("taille").asLong()).isEqualTo(CONTENU_PNG_V2.length);

        viderContexteJpa();
        JsonNode ancienne = json(mockMvc.perform(get("/api/v1/fichiers/" + premiereImageId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andReturn());
        assertThat(ancienne.get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");

        MvcResult imageRemplacee = mockMvc.perform(get("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(imageRemplacee.getResponse().getContentAsByteArray()).isEqualTo(CONTENU_PNG_V2);

        // Suppression de l'image de l'article : l'article reste, sans image, le fichier disparaît
        mockMvc.perform(delete("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        viderContexteJpa();
        JsonNode articleSansImage = json(mockMvc.perform(get("/api/v1/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(articleSansImage.get("image").isNull()).isTrue();
        mockMvc.perform(get("/api/v1/fichiers/" + secondeImageId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        MvcResult sansImage = mockMvc.perform(get("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isNotFound())
                .andReturn();
        assertThat(json(sansImage).get("code").asString()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(json(sansImage).get("detail").asString()).contains("Aucune image");

        // Un fichier utilisé comme image d'un article ne peut pas être supprimé via l'API générique
        JsonNode articleReillustre = deposerImageArticle(admin, articleId, "protegee.png", "image/png", CONTENU_PNG);
        long imageProtegeeId = articleReillustre.get("image").get("id").asLong();
        MvcResult refus = mockMvc.perform(delete("/api/v1/fichiers/" + imageProtegeeId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurRefus = json(refus);
        assertThat(erreurRefus.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurRefus.get("detail").asString()).contains("utilisé comme image par un article");

        // Supprimer une image déjà absente -> 404
        mockMvc.perform(delete("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/articles/" + articleId + "/image")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void suppression_d_un_article_supprime_son_image() throws Exception {
        String admin = jetonAdmin();
        long articleId = creerArticle(admin, "Article à supprimer avec image", "900", 3, "AUTRE");
        JsonNode article = deposerImageArticle(admin, articleId, "vignette.png", "image/png", CONTENU_PNG);
        long imageId = article.get("image").get("id").asLong();

        mockMvc.perform(delete("/api/v1/articles/" + articleId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        viderContexteJpa();

        // L'article et son image ont disparu (métadonnées et contenu)
        mockMvc.perform(get("/api/v1/articles/" + articleId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/fichiers/" + imageId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/fichiers/" + imageId + "/contenu")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void suppression_d_un_fichier_generique_et_permissions() throws Exception {
        String admin = jetonAdmin();
        String gestionnaire = jetonGestionnaire();
        String lecteur = jetonLecteur();

        // Sans jeton -> 401
        MvcResult sansJeton = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("anonyme.png", "image/png", CONTENU_PNG)))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(json(sansJeton).get("code").asString()).isEqualTo("NON_AUTHENTIFIE");

        // LECTEUR : upload interdit
        MvcResult lecteurUpload = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("lecteur.png", "image/png", CONTENU_PNG))
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(lecteurUpload).get("code").asString()).isEqualTo("ACCES_REFUSE");

        // GESTIONNAIRE : autorisé à déposer un fichier
        JsonNode depose = deposer(gestionnaire, "gestionnaire.gif", "image/gif", CONTENU_GIF);
        long id = depose.get("id").asLong();
        assertThat(depose.get("uploadePar").asString()).isEqualTo(EMAIL_GESTIONNAIRE);
        assertThat(depose.get("typeContenu").asString()).isEqualTo("image/gif");

        // LECTEUR : suppression interdite
        MvcResult lecteurSuppression = mockMvc.perform(delete("/api/v1/fichiers/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(lecteur)))
                .andExpect(status().isForbidden())
                .andReturn();
        assertThat(json(lecteurSuppression).get("code").asString()).isEqualTo("ACCES_REFUSE");

        // Suppression autorisée pour le gestionnaire : 204 puis 404
        mockMvc.perform(delete("/api/v1/fichiers/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(gestionnaire)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/fichiers/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/fichiers/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void uploads_invalides_refuses() throws Exception {
        String admin = jetonAdmin();

        // Contenu HTML déguisé en PNG : signature binaire non reconnue
        MvcResult fauxPng = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("faux.png", "image/png",
                                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurFaux = json(fauxPng);
        assertThat(erreurFaux.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurFaux.get("detail").asString()).contains("Type de fichier non reconnu");

        // Fichier vide
        MvcResult vide = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("vide.png", "image/png", new byte[0]))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        assertThat(json(vide).get("detail").asString()).contains("vide ou absent");

        // Fichier de plus de 5 Mo (refusé par FichierService ; le 413 du conteneur est vérifié dans ErreursIntegrationTest)
        byte[] tropGrand = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(CONTENU_PNG, 0, tropGrand, 0, CONTENU_PNG.length);
        MvcResult volumineux = mockMvc.perform(multipart("/api/v1/fichiers")
                        .file(partie("enorme.png", "image/png", tropGrand))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurVolumineux = json(volumineux);
        assertThat(erreurVolumineux.get("code").asString()).isEqualTo("REGLE_METIER_NON_RESPECTEE");
        assertThat(erreurVolumineux.get("detail").asString())
                .contains("dépasse la taille maximale autorisée de 5 Mo");

        // Partie "fichier" absente de la requête multipart
        MvcResult partieManquante = mockMvc.perform(multipart("/api/v1/fichiers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andReturn();
        JsonNode erreurPartie = json(partieManquante);
        assertThat(erreurPartie.get("code").asString()).isEqualTo("PARTIE_MANQUANTE");
        assertThat(erreurPartie.get("detail").asString()).contains("fichier");
    }
}
