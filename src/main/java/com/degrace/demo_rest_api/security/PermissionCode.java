// Package sécurité
package com.degrace.demo_rest_api.security;

/**
 * Catalogue des permissions élémentaires de l'application.
 * <p>
 * Chaque constante porte son code technique (utilisé en base et dans {@code hasAuthority}),
 * sa description et sa catégorie fonctionnelle. Ce catalogue est la source de vérité :
 * le seed crée les permissions en base à partir de ces valeurs.
 */
public enum PermissionCode {

    // --- Catalogue des articles ---
    ARTICLE_READ("Consulter les articles", "ARTICLE"),
    ARTICLE_CREATE("Créer un article", "ARTICLE"),
    ARTICLE_UPDATE("Modifier un article et son image", "ARTICLE"),
    ARTICLE_DELETE("Supprimer un article", "ARTICLE"),

    // --- Clients ---
    CLIENT_READ("Consulter les clients", "CLIENT"),
    CLIENT_CREATE("Créer un client", "CLIENT"),
    CLIENT_UPDATE("Modifier un client", "CLIENT"),
    CLIENT_DELETE("Supprimer un client", "CLIENT"),

    // --- Commandes ---
    COMMANDE_READ("Consulter les commandes", "COMMANDE"),
    COMMANDE_CREATE("Créer une commande", "COMMANDE"),
    COMMANDE_UPDATE("Modifier une commande et son statut", "COMMANDE"),
    COMMANDE_DELETE("Supprimer une commande", "COMMANDE"),

    // --- Fichiers / images ---
    FICHIER_READ("Consulter et télécharger les fichiers", "FICHIER"),
    FICHIER_UPLOAD("Déposer un fichier", "FICHIER"),
    FICHIER_DELETE("Supprimer un fichier", "FICHIER"),

    // --- Administration ---
    UTILISATEUR_READ("Consulter les utilisateurs", "ADMINISTRATION"),
    UTILISATEUR_MANAGE("Créer, modifier, désactiver et supprimer les utilisateurs", "ADMINISTRATION"),
    ROLE_READ("Consulter les rôles", "ADMINISTRATION"),
    PERMISSION_READ("Consulter les permissions", "ADMINISTRATION");

    // Code technique stocké en base (identique au nom de la constante)
    private final String code;

    // Description lisible de la permission
    private final String description;

    // Catégorie fonctionnelle de regroupement
    private final String categorie;

    PermissionCode(String description, String categorie) {
        this.code = name();
        this.description = description;
        this.categorie = categorie;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public String getCategorie() {
        return categorie;
    }
}
