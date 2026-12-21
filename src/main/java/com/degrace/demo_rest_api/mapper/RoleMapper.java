// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.response.RoleResponse;
import com.degrace.demo_rest_api.entities.Permission;
import com.degrace.demo_rest_api.entities.Role;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Conversion des rôles en DTO de réponse.
 */
public final class RoleMapper {

    // Classe utilitaire
    private RoleMapper() {
    }

    /**
     * Convertit un rôle en DTO avec les codes triés de ses permissions.
     * Les permissions doivent être chargées (EntityGraph ou transaction ouverte).
     */
    public static RoleResponse toResponse(Role role) {
        Set<String> codes = role.getPermissions().stream()
                .map(Permission::getCode)
                .collect(Collectors.toCollection(TreeSet::new));
        return new RoleResponse(role.getId(), role.getNom(), role.getDescription(), codes);
    }
}
