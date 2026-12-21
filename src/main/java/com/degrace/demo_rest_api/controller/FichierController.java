// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.filter.FichierFilter;
import com.degrace.demo_rest_api.dto.response.FichierResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.mapper.FichierMapper;
import com.degrace.demo_rest_api.service.FichierService;
import com.degrace.demo_rest_api.util.ReponseFichierUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

/**
 * Contrôleur REST des fichiers / images (base : {@code /api/v1/fichiers}).
 * Fournit l'upload, la liste, les métadonnées, l'affichage inline, le téléchargement
 * en pièce jointe et la suppression.
 */
@RestController
@RequestMapping("/api/v1/fichiers")
@RequiredArgsConstructor
@Tag(name = "Fichiers", description = "Upload, téléchargement, affichage et suppression d'images")
public class FichierController {

    // Service de stockage des fichiers
    private final FichierService fichierService;

    /**
     * Dépose une image (multipart/form-data, champ "fichier") et retourne ses métadonnées.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('FICHIER_UPLOAD')")
    @Operation(summary = "Déposer une image (JPEG, PNG, GIF, WEBP — 5 Mo maximum)")
    public ResponseEntity<FichierResponse> uploader(@RequestPart("fichier") MultipartFile fichier) {
        FichierResponse cree = FichierMapper.toResponse(fichierService.enregistrerEntite(fichier));
        return ResponseEntity.created(URI.create("/api/v1/fichiers/" + cree.id())).body(cree);
    }

    /**
     * Liste paginée des fichiers avec recherche sur le nom et filtre sur le type MIME.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('FICHIER_READ')")
    @Operation(summary = "Lister, rechercher et filtrer les fichiers")
    public ResponseEntity<PageResponse<FichierResponse>> lister(
            @ParameterObject @ModelAttribute FichierFilter filtre,
            @Parameter(description = "Numéro de page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de page (1 à 100)") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Tri : champ,direction (ex. createdAt,desc). Champs : id, nomOriginal, typeContenu, taille, createdAt, updatedAt")
            @RequestParam(required = false) List<String> sort) {
        return ResponseEntity.ok(fichierService.lister(filtre, page, size, sort));
    }

    /**
     * Métadonnées d'un fichier.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FICHIER_READ')")
    @Operation(summary = "Obtenir les métadonnées d'un fichier")
    public ResponseEntity<FichierResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(fichierService.obtenirMetadonnees(id));
    }

    /**
     * Affiche le contenu du fichier dans le navigateur (Content-Disposition inline).
     */
    @GetMapping("/{id}/contenu")
    @PreAuthorize("hasAuthority('FICHIER_READ')")
    @Operation(summary = "Afficher le contenu d'un fichier (inline)")
    public ResponseEntity<Resource> afficherContenu(@PathVariable Long id) {
        FichierService.ContenuFichier contenu = fichierService.construireContenu(fichierService.obtenirEntite(id));
        return ReponseFichierUtils.construireReponse(contenu, false);
    }

    /**
     * Télécharge le fichier en pièce jointe (Content-Disposition attachment).
     */
    @GetMapping("/{id}/telecharger")
    @PreAuthorize("hasAuthority('FICHIER_READ')")
    @Operation(summary = "Télécharger un fichier (pièce jointe)")
    public ResponseEntity<Resource> telecharger(@PathVariable Long id) {
        FichierService.ContenuFichier contenu = fichierService.construireContenu(fichierService.obtenirEntite(id));
        return ReponseFichierUtils.construireReponse(contenu, true);
    }

    /**
     * Supprime un fichier non utilisé par un article.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FICHIER_DELETE')")
    @Operation(summary = "Supprimer un fichier")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        fichierService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
