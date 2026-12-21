// Package des DTO de requête
package com.degrace.demo_rest_api.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Données envoyées par le client pour créer ou modifier une commande.
 * {@code @Valid} sur la liste déclenche la validation de chaque ligne.
 */
public record CommandeRequest(

        @NotNull(message = "L'identifiant du client est obligatoire")
        Long clientId,

        @NotEmpty(message = "La commande doit contenir au moins une ligne")
        List<@Valid LigneCommandeRequest> lignes
) {
}
