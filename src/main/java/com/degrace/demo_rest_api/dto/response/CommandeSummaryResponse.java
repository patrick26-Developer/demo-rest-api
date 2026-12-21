// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import com.degrace.demo_rest_api.entities.StatutCommande;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Résumé d'une commande pour les listes paginées (sans le détail des lignes).
 * Alléger les listes réduit la charge réseau, la mémoire et le nombre de requêtes SQL.
 */
public record CommandeSummaryResponse(
        Long id,
        String reference,
        Long clientId,
        String clientNomComplet,
        StatutCommande statut,
        Instant dateCommande,
        BigDecimal montantTotal
) {
}
