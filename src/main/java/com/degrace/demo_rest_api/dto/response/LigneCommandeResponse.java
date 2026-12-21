// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import java.math.BigDecimal;

/**
 * Ligne d'une commande telle qu'exposée dans le détail d'une commande.
 * Le sous-total est calculé par le serveur (quantité × prix unitaire historisé).
 */
public record LigneCommandeResponse(
        Long id,
        Long articleId,
        String articleLibelle,
        Integer quantite,
        BigDecimal prixUnitaire,
        BigDecimal sousTotal
) {
}
