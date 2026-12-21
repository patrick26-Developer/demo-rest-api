// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Permission élémentaire (droit d'accès fin) vérifiée par {@code @PreAuthorize}.
 * <p>
 * Exemples : {@code ARTICLE_READ}, {@code ARTICLE_CREATE}, {@code UTILISATEUR_MANAGE}.
 * Le code est la valeur comparée dans les expressions Spring Security ; il est unique et immuable
 * (une évolution se fait par ajout d'une nouvelle permission, pas par renommage silencieux).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "permissions")
public class Permission extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Code technique de la permission (utilisé dans hasAuthority('...'))
    @Column(nullable = false, unique = true, length = 80)
    private String code;

    // Description lisible de ce que la permission autorise
    @Column(length = 255)
    private String description;

    // Catégorie fonctionnelle (ARTICLE, CLIENT, COMMANDE, FICHIER, ADMINISTRATION)
    @Column(length = 50)
    private String categorie;

    /**
     * Constructeur pratique utilisé par le seed pour créer une permission complète.
     */
    public Permission(String code, String description, String categorie) {
        this.code = code;
        this.description = description;
        this.categorie = categorie;
    }
}
