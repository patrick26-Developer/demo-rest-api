// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Demande de renouvellement d'un jeton d'accès à partir d'un jeton de rafraîchissement.
 */
public record RafraichirTokenRequest(

        @NotBlank(message = "Le jeton de rafraîchissement est obligatoire")
        String refreshToken
) {
}
