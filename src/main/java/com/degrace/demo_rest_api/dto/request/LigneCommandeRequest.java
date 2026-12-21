// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Ligne de commande envoyée par le client : identifiant de l'article et quantité souhaitée.
 * Le prix unitaire n'est jamais fourni par le client (le serveur fait foi).
 */
public record LigneCommandeRequest(

        @NotNull(message = "L'identifiant de l'article est obligatoire")
        Long articleId,

        @NotNull(message = "La quantité est obligatoire")
        @Min(value = 1, message = "La quantité doit être au moins égale à 1")
        Integer quantite
) {
}
