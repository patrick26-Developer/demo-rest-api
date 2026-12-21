// Package sécurité
package com.degrace.demo_rest_api.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Rôles fonctionnels prédéfinis de l'application et permissions associées.
 * <p>
 * Modèle RBAC (Role-Based Access Control) :
 * <ul>
 *   <li>{@code ADMIN} : tous les droits, y compris la gestion des utilisateurs ;</li>
 *   <li>{@code GESTIONNAIRE} : gestion complète du catalogue, des clients, des commandes et des fichiers ;</li>
 *   <li>{@code LECTEUR} : consultation uniquement (rôle attribué par défaut à l'inscription).</li>
 * </ul>
 * Le nom stocké en base est le nom de la constante, sans préfixe {@code ROLE_}
 * (Spring Security ajoute ce préfixe automatiquement pour {@code hasRole(...)}).
 */
public enum RoleName {

    // Administrateur : toutes les permissions du catalogue
    ADMIN("Administrateur : accès complet, y compris la gestion des utilisateurs et des droits",
            EnumSet.allOf(PermissionCode.class)),

    // Gestionnaire : tout sauf la gestion des utilisateurs
    GESTIONNAIRE("Gestionnaire : catalogue, clients, commandes et fichiers",
            EnumSet.of(
                    PermissionCode.ARTICLE_READ, PermissionCode.ARTICLE_CREATE, PermissionCode.ARTICLE_UPDATE, PermissionCode.ARTICLE_DELETE,
                    PermissionCode.CLIENT_READ, PermissionCode.CLIENT_CREATE, PermissionCode.CLIENT_UPDATE, PermissionCode.CLIENT_DELETE,
                    PermissionCode.COMMANDE_READ, PermissionCode.COMMANDE_CREATE, PermissionCode.COMMANDE_UPDATE, PermissionCode.COMMANDE_DELETE,
                    PermissionCode.FICHIER_READ, PermissionCode.FICHIER_UPLOAD, PermissionCode.FICHIER_DELETE,
                    PermissionCode.ROLE_READ, PermissionCode.PERMISSION_READ
            )),

    // Lecteur : consultation seule
    LECTEUR("Lecteur : consultation des articles, clients, commandes et fichiers",
            EnumSet.of(
                    PermissionCode.ARTICLE_READ,
                    PermissionCode.CLIENT_READ,
                    PermissionCode.COMMANDE_READ,
                    PermissionCode.FICHIER_READ
            ));

    // Description lisible du rôle
    private final String description;

    // Ensemble immuable des permissions accordées par ce rôle
    private final Set<PermissionCode> permissions;

    RoleName(String description, Set<PermissionCode> permissions) {
        this.description = description;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public String getDescription() {
        return description;
    }

    public Set<PermissionCode> getPermissions() {
        return permissions;
    }
}
