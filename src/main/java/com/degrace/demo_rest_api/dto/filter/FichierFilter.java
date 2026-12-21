// Package des filtres de recherche
package com.degrace.demo_rest_api.dto.filter;

import lombok.Getter;
import lombok.Setter;

/**
 * Critères de recherche de la liste des fichiers.
 */
@Getter
@Setter
public class FichierFilter {

    // Recherche insensible à la casse sur le nom d'origine du fichier
    private String recherche;

    // Filtre sur le type MIME exact (ex. image/png)
    private String typeContenu;
}
