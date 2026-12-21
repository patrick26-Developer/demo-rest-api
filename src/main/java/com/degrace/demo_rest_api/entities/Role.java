// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.util.HashSet;
import java.util.Set;

/**
 * Rôle fonctionnel attribué aux utilisateurs (ADMIN, GESTIONNAIRE, LECTEUR...).
 * <p>
 * Un rôle agrège un ensemble de permissions (table de jointure {@code role_permissions}).
 * Les permissions sont ainsi définies une seule fois par rôle, ce qui facilite les évolutions :
 * ajouter un droit à un rôle suffit pour tous ses utilisateurs.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "roles")
public class Role extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom technique du rôle (sans préfixe ROLE_) : ADMIN, GESTIONNAIRE, LECTEUR
    @Column(nullable = false, unique = true, length = 50)
    private String nom;

    // Description lisible du rôle (documentation intégrée)
    @Column(length = 255)
    private String description;

    // Permissions accordées par ce rôle
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "role_permissions",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_id")
    )
    @BatchSize(size = 25)
    private Set<Permission> permissions = new HashSet<>();
}
