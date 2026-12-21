// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données envoyées par le client pour créer ou modifier un client.
 */
public record ClientRequest(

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

        @Size(max = 100, message = "L'adresse ne doit pas dépasser 100 caractères")
        String adresse,

        // Statut VIP ; absent ou null dans le JSON = false.
        // On utilise le wrapper Boolean (et non le primitif boolean) car Jackson 3 refuse
        // par défaut un primitif absent (FAIL_ON_NULL_FOR_PRIMITIVES).
        Boolean vip
) {
}
