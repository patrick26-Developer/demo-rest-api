// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

/**
 * Permission exposée au client (catalogue des droits).
 */
public record PermissionResponse(
        Long id,
        String code,
        String description,
        String categorie
) {
}
