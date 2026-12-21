// Package des filtres de recherche (paramètres de requête liés à un objet)
package com.degrace.demo_rest_api.dto.filter;

import com.degrace.demo_rest_api.entities.CategorieArticle;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Critères de recherche, de filtrage et de tri de la liste des articles.
 * <p>
 * Lié automatiquement depuis les paramètres d'URL par Spring MVC ({@code @ModelAttribute}) :
 * {@code GET /api/v1/articles?recherche=stylo&categorie=PAPETERIE&prixMin=100&prixMax=1000&enStock=true}.
 * Tous les champs sont facultatifs et se combinent avec un ET logique.
 */
@Getter
@Setter
public class ArticleFilter {

    // Recherche textuelle insensible à la casse sur le libellé et la description
    private String recherche;

    // Filtre sur la catégorie exacte
    private CategorieArticle categorie;

    // Prix unitaire minimum (inclus)
    private BigDecimal prixMin;

    // Prix unitaire maximum (inclus)
    private BigDecimal prixMax;

    // Stock minimum (inclus)
    private Integer stockMin;

    // Stock maximum (inclus)
    private Integer stockMax;

    // Si true : uniquement les articles dont le stock est strictement positif
    private Boolean enStock;
}
