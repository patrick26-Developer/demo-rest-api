// Package des DTO de requête (objets reçus du client HTTP)
package com.degrace.demo_rest_api.dto.request;

import com.degrace.demo_rest_api.entities.CategorieArticle;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Données envoyées par le client pour créer ou modifier un article.
 * <p>
 * Les annotations Jakarta Bean Validation sont vérifiées automatiquement par Spring
 * ({@code @Valid}) avant d'entrer dans le contrôleur : les données invalides n'atteignent
 * jamais la couche service. Les types enveloppes (Double, Integer, BigDecimal) permettent
 * de détecter l'absence de champ (@NotNull) contrairement aux types primitifs.
 */
public record ArticleRequest(

        @NotBlank(message = "Le libellé est obligatoire")
        @Size(max = 150, message = "Le libellé ne doit pas dépasser 150 caractères")
        String libelle,

        @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
        String description,

        @NotNull(message = "Le poids est obligatoire")
        @PositiveOrZero(message = "Le poids doit être positif ou nul")
        Double poids,

        @NotNull(message = "Le prix est obligatoire")
        @DecimalMin(value = "0.00", message = "Le prix doit être positif ou nul")
        @Digits(integer = 10, fraction = 2, message = "Le prix doit comporter au maximum 10 chiffres entiers et 2 décimales")
        BigDecimal prix,

        @NotNull(message = "Le stock est obligatoire")
        @PositiveOrZero(message = "Le stock doit être positif ou nul")
        Integer stock,

        @NotNull(message = "La catégorie est obligatoire")
        CategorieArticle categorie
) {
}
