// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import java.time.Instant;

/**
 * Représentation d'un client renvoyée au client HTTP.
 */
public record ClientResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        String adresse,
        boolean vip,
        Instant createdAt,
        Instant updatedAt
) {
}
