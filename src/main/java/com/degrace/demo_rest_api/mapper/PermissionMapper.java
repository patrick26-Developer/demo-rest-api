// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.response.PermissionResponse;
import com.degrace.demo_rest_api.entities.Permission;

/**
 * Conversion des permissions en DTO de réponse.
 */
public final class PermissionMapper {

    // Classe utilitaire
    private PermissionMapper() {
    }

    /**
     * Convertit une permission en DTO.
     */
    public static PermissionResponse toResponse(Permission permission) {
        return new PermissionResponse(
                permission.getId(),
                permission.getCode(),
                permission.getDescription(),
                permission.getCategorie()
        );
    }
}
