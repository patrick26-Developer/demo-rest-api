// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.filter.UtilisateurFilter;
import com.degrace.demo_rest_api.dto.request.ReinitialisationMotDePasseRequest;
import com.degrace.demo_rest_api.dto.request.UtilisateurCreateRequest;
import com.degrace.demo_rest_api.dto.request.UtilisateurUpdateRequest;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.dto.response.UtilisateurResponse;
import com.degrace.demo_rest_api.service.UtilisateurService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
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
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * Contrôleur REST d'administration des utilisateurs (base : {@code /api/v1/utilisateurs}).
 * Consultation : permission UTILISATEUR_READ ; création/modification/suppression : UTILISATEUR_MANAGE
 * (accordée uniquement au rôle ADMIN par défaut).
 */
@RestController
@RequestMapping("/api/v1/utilisateurs")
@RequiredArgsConstructor
@Tag(name = "Utilisateurs", description = "Administration des comptes, rôles et statuts (ADMIN)")
public class UtilisateurController {

    // Service métier des utilisateurs
    private final UtilisateurService utilisateurService;

    /**
     * Liste paginée avec recherche (nom, prénom, email), filtre rôle et statut actif.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('UTILISATEUR_READ')")
    @Operation(summary = "Lister, rechercher, filtrer et trier les utilisateurs")
    public ResponseEntity<PageResponse<UtilisateurResponse>> lister(
            @ParameterObject @ModelAttribute UtilisateurFilter filtre,
            @Parameter(description = "Numéro de page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de page (1 à 100)") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Tri : champ,direction (ex. email,asc). Champs : id, nom, prenom, email, actif, createdAt, updatedAt")
            @RequestParam(required = false) List<String> sort) {
        return ResponseEntity.ok(utilisateurService.lister(filtre, page, size, sort));
    }

    /**
     * Détail d'un utilisateur (rôles et permissions effectives).
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('UTILISATEUR_READ')")
    @Operation(summary = "Obtenir un utilisateur par son identifiant")
    public ResponseEntity<UtilisateurResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(utilisateurService.obtenir(id));
    }

    /**
     * Création d'un utilisateur avec attribution des rôles : 201 Created + Location.
     */
    @PostMapping
    @PreAuthorize("hasAuthority('UTILISATEUR_MANAGE')")
    @Operation(summary = "Créer un utilisateur")
    public ResponseEntity<UtilisateurResponse> creer(@Valid @RequestBody UtilisateurCreateRequest requete) {
        UtilisateurResponse cree = utilisateurService.creer(requete);
        return ResponseEntity.created(URI.create("/api/v1/utilisateurs/" + cree.id())).body(cree);
    }

    /**
     * Modification d'un utilisateur (identité, rôles, statut actif).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UTILISATEUR_MANAGE')")
    @Operation(summary = "Modifier un utilisateur")
    public ResponseEntity<UtilisateurResponse> modifier(@PathVariable Long id,
                                                        @Valid @RequestBody UtilisateurUpdateRequest requete) {
        return ResponseEntity.ok(utilisateurService.modifier(id, requete));
    }

    /**
     * Réinitialisation du mot de passe d'un utilisateur par un administrateur.
     */
    @PutMapping("/{id}/mot-de-passe")
    @PreAuthorize("hasAuthority('UTILISATEUR_MANAGE')")
    @Operation(summary = "Réinitialiser le mot de passe d'un utilisateur")
    public ResponseEntity<Void> reinitialiserMotDePasse(@PathVariable Long id,
                                                        @Valid @RequestBody ReinitialisationMotDePasseRequest requete) {
        utilisateurService.reinitialiserMotDePasse(id, requete);
        return ResponseEntity.noContent().build();
    }

    /**
     * Suppression d'un utilisateur : 204 No Content.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('UTILISATEUR_MANAGE')")
    @Operation(summary = "Supprimer un utilisateur")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        utilisateurService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
