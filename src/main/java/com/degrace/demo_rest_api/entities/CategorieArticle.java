// Package des entités
package com.degrace.demo_rest_api.entities;

/**
 * Catégories commerciales possibles pour un article.
 * Stockées en base sous forme de texte (nom de la constante) grâce à {@code @Enumerated(EnumType.STRING)} :
 * plus lisible qu'un ordinal et résistant à un réordonnancement de l'enum.
 */
public enum CategorieArticle {
    PAPETERIE,
    FOURNITURES,
    INFORMATIQUE,
    MOBILIER,
    AUTRE
}
