// Package des filtres de recherche
package com.degrace.demo_rest_api.dto.filter;

import lombok.Getter;
import lombok.Setter;

/**
 * Critères de recherche et de filtrage de la liste des utilisateurs.
 */
@Getter
@Setter
public class UtilisateurFilter {

    // Recherche insensible à la casse sur nom, prénom et email
    private String recherche;

    // Filtre sur le nom du rôle (ADMIN, GESTIONNAIRE, LECTEUR)
    private String role;

    // Filtre sur le statut du compte (actif ou non)
    private Boolean actif;
}
