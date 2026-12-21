// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Ligne d'une commande : un article, une quantité et le prix unitaire au moment de la commande.
 * <p>
 * Le prix unitaire est « historisé » (copié depuis l'article à la création de la commande) :
 * si le prix de l'article change plus tard, la commande passée reste fidèle au prix facturé.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "ligne_commandes")
public class LigneCommande extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Commande à laquelle appartient cette ligne (plusieurs lignes pour une commande)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "commande_id", nullable = false)
    private Commande commande;

    // Article commandé (plusieurs lignes peuvent référencer le même article)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id", nullable = false)
    private Article article;

    // Quantité commandée (strictement positive, contrôlée par la validation et le service)
    @Column(nullable = false)
    private Integer quantite;

    // Prix unitaire de l'article au moment de la commande
    @Column(name = "prix_unitaire", nullable = false, precision = 12, scale = 2)
    private BigDecimal prixUnitaire;
}
