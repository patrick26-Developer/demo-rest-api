// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Demande de déconnexion : révoque le jeton de rafraîchissement fourni.
 */
public record DeconnexionRequest(

        @NotBlank(message = "Le jeton de rafraîchissement est obligatoire")
        String refreshToken
) {
}
