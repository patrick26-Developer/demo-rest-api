// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Réinitialisation du mot de passe d'un utilisateur par un administrateur.
 */
public record ReinitialisationMotDePasseRequest(

        @NotBlank(message = "Le nouveau mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le nouveau mot de passe doit contenir entre 8 et 72 caractères")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Le nouveau mot de passe doit contenir au moins une minuscule, une majuscule et un chiffre"
        )
        String nouveauMotDePasse
) {
}
