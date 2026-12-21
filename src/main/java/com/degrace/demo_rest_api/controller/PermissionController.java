// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.response.PermissionResponse;
import com.degrace.demo_rest_api.service.PermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST du catalogue des permissions (base : {@code /api/v1/permissions}).
 */
@RestController
@RequestMapping("/api/v1/permissions")
@RequiredArgsConstructor
@Tag(name = "Permissions", description = "Catalogue des permissions élémentaires")
public class PermissionController {

    // Service de consultation des permissions
    private final PermissionService permissionService;

    /**
     * Liste de toutes les permissions, triées par catégorie puis par code.
     */
    @GetMapping
    @PreAuthorize("hasAuthority('PERMISSION_READ')")
    @Operation(summary = "Lister toutes les permissions")
    public ResponseEntity<List<PermissionResponse>> lister() {
        return ResponseEntity.ok(permissionService.lister());
    }
}
