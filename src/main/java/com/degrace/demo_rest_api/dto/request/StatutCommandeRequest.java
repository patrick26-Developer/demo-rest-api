// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import com.degrace.demo_rest_api.entities.StatutCommande;
import jakarta.validation.constraints.NotNull;

/**
 * Corps de la requête PATCH permettant de changer le statut d'une commande.
 */
public record StatutCommandeRequest(

        @NotNull(message = "Le nouveau statut est obligatoire")
        StatutCommande statut
) {
}
