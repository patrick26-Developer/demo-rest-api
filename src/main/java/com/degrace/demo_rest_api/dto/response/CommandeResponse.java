// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import com.degrace.demo_rest_api.entities.StatutCommande;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Détail complet d'une commande (en-tête + lignes).
 */
public record CommandeResponse(
        Long id,
        String reference,
        Long clientId,
        String clientNomComplet,
        String clientEmail,
        StatutCommande statut,
        Instant dateCommande,
        BigDecimal montantTotal,
        List<LigneCommandeResponse> lignes,
        Instant createdAt,
        Instant updatedAt
) {
}
