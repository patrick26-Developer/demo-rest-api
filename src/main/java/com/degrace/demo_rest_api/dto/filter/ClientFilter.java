// Package des filtres de recherche
package com.degrace.demo_rest_api.dto.filter;

import lombok.Getter;
import lombok.Setter;

/**
 * Critères de recherche et de filtrage de la liste des clients.
 */
@Getter
@Setter
public class ClientFilter {

    // Recherche insensible à la casse sur nom, prénom, email, téléphone et adresse
    private String recherche;

    // Filtre sur le statut VIP (true = VIP uniquement, false = non VIP uniquement)
    private Boolean vip;
}
