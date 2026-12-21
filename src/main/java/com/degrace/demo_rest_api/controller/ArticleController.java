// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.filter.ArticleFilter;
import com.degrace.demo_rest_api.dto.request.ArticleRequest;
import com.degrace.demo_rest_api.dto.response.ArticleResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.service.ArticleService;
import com.degrace.demo_rest_api.util.ReponseFichierUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

/**
 * Contrôleur REST des articles (base : {@code /api/v1/articles}).
 * <p>
 * Le contrôleur ne contient aucune logique métier : il valide l'entrée, délègue au service,
 * positionne le code HTTP et l'en-tête Location, puis renvoie des DTO (jamais d'entité JPA).
 * Chaque opération est protégée par une permission fine via {@code @PreAuthorize}.
 */
@RestController
@RequestMapping("/api/v1/articles")
@RequiredArgsConstructor
@Tag(name = "Articles", description = "Catalogue : CRUD, recherche, filtres, tri, pagination et image")
public class ArticleController {

    // Service métier des articles
    private final ArticleService articleService;

    /**
     * Liste paginée avec recherche plein texte, filtres, tri multi-champs.
     * Exemple : GET /api/v1/articles?recherche=stylo&categorie=PAPETERIE&prixMin=100&page=0&size=5&sort=prix,asc
     */
    @GetMapping
    @PreAuthorize("hasAuthority('ARTICLE_READ')")
    @Operation(summary = "Lister, rechercher, filtrer et trier les articles")
    public ResponseEntity<PageResponse<ArticleResponse>> lister(
            @ParameterObject @ModelAttribute ArticleFilter filtre,
            @Parameter(description = "Numéro de page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de page (1 à 100)") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Tri : champ,direction (ex. prix,asc). Champs : id, libelle, prix, poids, stock, categorie, createdAt, updatedAt")
            @RequestParam(required = false) List<String> sort) {
        return ResponseEntity.ok(articleService.lister(filtre, page, size, sort));
    }

    /**
     * Détail d'un article.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ARTICLE_READ')")
    @Operation(summary = "Obtenir un article par son identifiant")
    public ResponseEntity<ArticleResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(articleService.obtenir(id));
    }

    /**
     * Création d'un article : 201 Created + en-tête Location vers la ressource créée.
     */
    @PostMapping
    @PreAuthorize("hasAuthority('ARTICLE_CREATE')")
    @Operation(summary = "Créer un article")
    public ResponseEntity<ArticleResponse> creer(@Valid @RequestBody ArticleRequest requete) {
        ArticleResponse cree = articleService.creer(requete);
        return ResponseEntity.created(URI.create("/api/v1/articles/" + cree.id())).body(cree);
    }

    /**
     * Modification complète d'un article (PUT).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ARTICLE_UPDATE')")
    @Operation(summary = "Modifier un article")
    public ResponseEntity<ArticleResponse> modifier(@PathVariable Long id, @Valid @RequestBody ArticleRequest requete) {
        return ResponseEntity.ok(articleService.modifier(id, requete));
    }

    /**
     * Suppression d'un article : 204 No Content.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ARTICLE_DELETE')")
    @Operation(summary = "Supprimer un article")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        articleService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Dépose ou remplace l'image principale de l'article (multipart/form-data, champ "fichier").
     */
    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('ARTICLE_UPDATE')")
    @Operation(summary = "Déposer ou remplacer l'image d'un article")
    public ResponseEntity<ArticleResponse> uploaderImage(@PathVariable Long id,
                                                         @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.ok(articleService.uploaderImage(id, fichier));
    }

    /**
     * Affiche l'image de l'article (Content-Disposition inline).
     */
    @GetMapping("/{id}/image")
    @PreAuthorize("hasAuthority('ARTICLE_READ')")
    @Operation(summary = "Afficher l'image d'un article")
    public ResponseEntity<Resource> afficherImage(@PathVariable Long id) {
        return ReponseFichierUtils.construireReponse(articleService.chargerImage(id), false);
    }

    /**
     * Supprime l'image de l'article (l'article est conservé).
     */
    @DeleteMapping("/{id}/image")
    @PreAuthorize("hasAuthority('ARTICLE_UPDATE')")
    @Operation(summary = "Supprimer l'image d'un article")
    public ResponseEntity<Void> supprimerImage(@PathVariable Long id) {
        articleService.supprimerImage(id);
        return ResponseEntity.noContent().build();
    }
}
