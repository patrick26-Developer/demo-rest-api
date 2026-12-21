// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.filter.CommandeFilter;
import com.degrace.demo_rest_api.dto.request.CommandeRequest;
import com.degrace.demo_rest_api.dto.request.StatutCommandeRequest;
import com.degrace.demo_rest_api.dto.response.CommandeResponse;
import com.degrace.demo_rest_api.dto.response.CommandeSummaryResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.service.CommandeService;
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
import org.springframework.web.bind.annotation.PatchMapping;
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
 * Contrôleur REST des commandes (base : {@code /api/v1/commandes}).
 */
@RestController
@RequestMapping("/api/v1/commandes")
@RequiredArgsConstructor
@Tag(name = "Commandes", description = "Commandes : CRUD, cycle de vie (statuts), filtres, tri et pagination")
public class CommandeController {

    // Service métier des commandes
    private final CommandeService commandeService;

    /**
     * Liste paginée de résumés de commandes (recherche référence/client, statut, client, période).
     */
    @GetMapping
    @PreAuthorize("hasAuthority('COMMANDE_READ')")
    @Operation(summary = "Lister, rechercher, filtrer et trier les commandes")
    public ResponseEntity<PageResponse<CommandeSummaryResponse>> lister(
            @ParameterObject @ModelAttribute CommandeFilter filtre,
            @Parameter(description = "Numéro de page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de page (1 à 100)") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Tri : champ,direction (ex. montantTotal,desc). Champs : id, reference, statut, dateCommande, montantTotal, createdAt, updatedAt")
            @RequestParam(required = false) List<String> sort) {
        return ResponseEntity.ok(commandeService.lister(filtre, page, size, sort));
    }

    /**
     * Détail complet d'une commande (avec ses lignes).
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('COMMANDE_READ')")
    @Operation(summary = "Obtenir le détail d'une commande")
    public ResponseEntity<CommandeResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(commandeService.obtenir(id));
    }

    /**
     * Création d'une commande : 201 Created + Location.
     */
    @PostMapping
    @PreAuthorize("hasAuthority('COMMANDE_CREATE')")
    @Operation(summary = "Créer une commande (contrôle et réservation du stock)")
    public ResponseEntity<CommandeResponse> creer(@Valid @RequestBody CommandeRequest requete) {
        CommandeResponse cree = commandeService.creer(requete);
        return ResponseEntity.created(URI.create("/api/v1/commandes/" + cree.id())).body(cree);
    }

    /**
     * Modification d'une commande au statut EN_ATTENTE (client et lignes).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('COMMANDE_UPDATE')")
    @Operation(summary = "Modifier une commande au statut EN_ATTENTE")
    public ResponseEntity<CommandeResponse> modifier(@PathVariable Long id, @Valid @RequestBody CommandeRequest requete) {
        return ResponseEntity.ok(commandeService.modifier(id, requete));
    }

    /**
     * Changement de statut selon la machine à états (PATCH partiel).
     */
    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasAuthority('COMMANDE_UPDATE')")
    @Operation(summary = "Changer le statut d'une commande")
    public ResponseEntity<CommandeResponse> changerStatut(@PathVariable Long id,
                                                          @Valid @RequestBody StatutCommandeRequest requete) {
        return ResponseEntity.ok(commandeService.changerStatut(id, requete.statut()));
    }

    /**
     * Suppression d'une commande EN_ATTENTE ou ANNULEE : 204 No Content.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('COMMANDE_DELETE')")
    @Operation(summary = "Supprimer une commande EN_ATTENTE ou ANNULEE")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        commandeService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
