// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Identifiants de connexion.
 */
public record ConnexionRequest(

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "L'email doit être une adresse valide")
        @Size(max = 150, message = "L'email ne doit pas dépasser 150 caractères")
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire")
        String motDePasse
) {
}
