// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.response.RoleResponse;
import com.degrace.demo_rest_api.service.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST des rôles (base : {@code /api/v1/roles}) — consultation uniquement.
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
@Tag(name = "Rôles", description = "Consultation des rôles et de leurs permissions")
public class RoleController {

    // Service de consultation des rôles
    private final RoleService roleService;

    /**
     * Liste de tous les rôles avec leurs permissions.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_READ')")
    @Operation(summary = "Lister les rôles et leurs permissions")
    public ResponseEntity<List<RoleResponse>> lister() {
        return ResponseEntity.ok(roleService.lister());
    }

    /**
     * Détail d'un rôle.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    @Operation(summary = "Obtenir un rôle par son identifiant")
    public ResponseEntity<RoleResponse> obtenir(@PathVariable Long id) {
        return ResponseEntity.ok(roleService.obtenir(id));
    }
}
