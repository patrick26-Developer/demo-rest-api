// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Article du catalogue (produit vendu).
 * <p>
 * Table historique conservée sous le nom {@code article} pour ne pas casser les données existantes.
 * Un article peut être associé à au plus une image ({@link Fichier}) ; la relation est portée
 * par la colonne {@code image_id} de la table {@code article}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "article")
public class Article extends BaseEntity {

    // Identifiant unique généré par la base (IDENTITY = colonne identity PostgreSQL)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom commercial de l'article (obligatoire, 150 caractères maximum)
    @Column(nullable = false, length = 150)
    private String libelle;

    // Description détaillée (facultative, 1000 caractères maximum)
    @Column(length = 1000)
    private String description;

    // Poids de l'article (en kilogrammes) ; double suffit car ce n'est pas un montant financier
    @Column(nullable = false)
    private double poids;

    // Prix unitaire : BigDecimal avec précision fixe pour éviter les erreurs d'arrondi monétaire
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal prix;

    // Quantité disponible en stock (initialisée à 0 pour éviter les NullPointerException)
    @Column(nullable = false)
    private Integer stock = 0;

    // Catégorie de l'article, stockée en texte lisible
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategorieArticle categorie = CategorieArticle.AUTRE;

    // Image principale de l'article (facultative) ; LAZY = chargée uniquement si nécessaire
    // unique = true : un même fichier ne peut pas être l'image de deux articles
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id", unique = true)
    private Fichier image;
}
