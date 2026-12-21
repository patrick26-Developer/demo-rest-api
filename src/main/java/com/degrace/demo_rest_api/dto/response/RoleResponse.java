// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import java.util.Set;

/**
 * Rôle exposé au client avec les codes des permissions qu'il accorde.
 */
public record RoleResponse(
        Long id,
        String nom,
        String description,
        Set<String> permissions
) {
}
