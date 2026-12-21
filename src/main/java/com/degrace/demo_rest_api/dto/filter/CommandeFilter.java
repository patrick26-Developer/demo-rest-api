// Package des filtres de recherche
package com.degrace.demo_rest_api.dto.filter;

import com.degrace.demo_rest_api.entities.StatutCommande;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Critères de recherche et de filtrage de la liste des commandes.
 * Les dates sont fournies au format ISO (AAAA-MM-JJ) et interprétées en UTC :
 * dateDebut incluse à partir de 00:00:00, dateFin incluse jusqu'à 23:59:59.999999999.
 */
@Getter
@Setter
public class CommandeFilter {

    // Recherche sur la référence de la commande ou le nom/prénom/email du client
    private String recherche;

    // Filtre sur le statut exact
    private StatutCommande statut;

    // Filtre sur le client propriétaire de la commande
    private Long clientId;

    // Date de commande minimale (incluse), format AAAA-MM-JJ
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateDebut;

    // Date de commande maximale (incluse), format AAAA-MM-JJ
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateFin;
}
