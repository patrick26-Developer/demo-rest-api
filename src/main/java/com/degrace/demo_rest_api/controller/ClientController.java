// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.filter.ClientFilter;
import com.degrace.demo_rest_api.dto.request.ClientRequest;
import com.degrace.demo_rest_api.dto.response.ClientResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.service.ClientService;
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
 * Contrôleur REST des clients (base : {@code /api/v1/clients}).
 */
@RestController
@RequestMapping("/api/v1/clients")
@RequiredArgsConstructor
@Tag(name = "Clients", description = "Clients : CRUD, recherche, filtre VIP, tri et pagination")
public class ClientController {

    // Service métier des clients
    private final ClientService clientService;

    /**
     * Liste paginée avec recherche multi-champs et filtre VIP.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('CLIENT_READ')")
    @Operation(summary = "Lister, rechercher, filtrer et trier les clients")
    public ResponseEntity<PageResponse<ClientResponse>> lister(
            @ParameterObject @ModelAttribute ClientFilter filtre,
            @Parameter(description = "Numéro de page (commence à 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Taille de page (1 à 100)") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Tri : champ,direction (ex. nom,asc). Champs : id, nom, prenom, email, adresse, vip, createdAt, updatedAt")
            @RequestParam(required = false) List<String> sort) {
        return ResponseEntity.ok(clientService.lister(filtre, page, size, sort));
    }

    /**
     * Détail d'un client.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CLIENT_READ')")
    @Operation(summary = "Obtenir un client par son identifiant")
    public ResponseEntity<ClientResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(clientService.obtenir(id));
    }

    /**
     * Création d'un client : 201 Created + Location.
     */
    @PostMapping
    @PreAuthorize("hasAuthority('CLIENT_CREATE')")
    @Operation(summary = "Créer un client")
    public ResponseEntity<ClientResponse> creer(@Valid @RequestBody ClientRequest requete) {
        ClientResponse cree = clientService.creer(requete);
        return ResponseEntity.created(URI.create("/api/v1/clients/" + cree.id())).body(cree);
    }

    /**
     * Modification complète d'un client (PUT).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CLIENT_UPDATE')")
    @Operation(summary = "Modifier un client")
    public ResponseEntity<ClientResponse> modifier(@PathVariable Long id, @Valid @RequestBody ClientRequest requete) {
        return ResponseEntity.ok(clientService.modifier(id, requete));
    }

    /**
     * Suppression d'un client : 204 No Content.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CLIENT_DELETE')")
    @Operation(summary = "Supprimer un client")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        clientService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
