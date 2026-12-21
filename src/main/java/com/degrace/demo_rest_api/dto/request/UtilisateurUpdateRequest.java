// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Modification complète d'un utilisateur par un administrateur.
 * Le mot de passe n'est pas modifiable ici (voir l'endpoint dédié de réinitialisation).
 */
public record UtilisateurUpdateRequest(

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

        @NotEmpty(message = "Au moins un rôle doit être attribué")
        Set<@NotBlank(message = "Le nom d'un rôle ne peut pas être vide") String> roles,

        @NotNull(message = "Le statut actif/inactif est obligatoire")
        Boolean actif
) {
}
