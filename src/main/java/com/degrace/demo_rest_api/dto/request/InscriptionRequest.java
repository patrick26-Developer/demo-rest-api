// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Demande d'inscription publique d'un nouvel utilisateur.
 * Le rôle attribué est toujours LECTEUR (jamais choisi par le client : anti-élévation de privilèges).
 */
public record InscriptionRequest(

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String nom,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 100, message = "Le prénom ne doit pas dépasser 100 caractères")
        String prenom,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "L'email doit être une adresse valide")
        @Size(max = 150, message = "L'email ne doit pas dépasser 150 caractères")
        String email,

        @Size(max = 30, message = "Le téléphone ne doit pas dépasser 30 caractères")
        String telephone,

        // Politique de mot de passe : 8 caractères minimum, une minuscule, une majuscule et un chiffre
        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le mot de passe doit contenir entre 8 et 72 caractères")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Le mot de passe doit contenir au moins une minuscule, une majuscule et un chiffre"
        )
        String motDePasse,

        @NotBlank(message = "La confirmation du mot de passe est obligatoire")
        String confirmationMotDePasse
) {
}
