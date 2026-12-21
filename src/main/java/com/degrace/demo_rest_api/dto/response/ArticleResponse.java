// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import com.degrace.demo_rest_api.entities.CategorieArticle;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Représentation d'un article renvoyée au client (l'entité JPA n'est jamais exposée directement).
 */
public record ArticleResponse(
        Long id,
        String libelle,
        String description,
        double poids,
        BigDecimal prix,
        Integer stock,
        CategorieArticle categorie,
        FichierResponse image,
        Instant createdAt,
        Instant updatedAt
) {
}
