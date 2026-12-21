// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.response.CommandeResponse;
import com.degrace.demo_rest_api.dto.response.CommandeSummaryResponse;
import com.degrace.demo_rest_api.dto.response.LigneCommandeResponse;
import com.degrace.demo_rest_api.entities.Commande;
import com.degrace.demo_rest_api.entities.LigneCommande;

import java.math.BigDecimal;
import java.util.List;

/**
 * Conversion des commandes en DTO de réponse (résumé pour les listes, détail pour la fiche).
 */
public final class CommandeMapper {

    // Classe utilitaire
    private CommandeMapper() {
    }

    /**
     * Convertit une commande en résumé (sans charger les lignes).
     * Le client doit être chargé (EntityGraph sur la requête de liste).
     */
    public static CommandeSummaryResponse toSummary(Commande commande) {
        return new CommandeSummaryResponse(
                commande.getId(),
                commande.getReference(),
                commande.getClient().getId(),
                commande.getClient().getNom() + " " + commande.getClient().getPrenom(),
                commande.getStatut(),
                commande.getDateCommande(),
                commande.getMontantTotal()
        );
    }

    /**
     * Convertit une commande en détail complet avec ses lignes.
     * Client, lignes et articles des lignes doivent être chargés (findDetailleeParId).
     */
    public static CommandeResponse toResponse(Commande commande) {
        List<LigneCommandeResponse> lignes = commande.getLignes().stream()
                .map(CommandeMapper::toLigneResponse)
                .toList();
        return new CommandeResponse(
                commande.getId(),
                commande.getReference(),
                commande.getClient().getId(),
                commande.getClient().getNom() + " " + commande.getClient().getPrenom(),
                commande.getClient().getEmail(),
                commande.getStatut(),
                commande.getDateCommande(),
                commande.getMontantTotal(),
                lignes,
                commande.getCreatedAt(),
                commande.getUpdatedAt()
        );
    }

    /**
     * Convertit une ligne de commande en DTO, avec calcul du sous-total.
     */
    private static LigneCommandeResponse toLigneResponse(LigneCommande ligne) {
        BigDecimal sousTotal = ligne.getPrixUnitaire().multiply(BigDecimal.valueOf(ligne.getQuantite()));
        return new LigneCommandeResponse(
                ligne.getId(),
                ligne.getArticle().getId(),
                ligne.getArticle().getLibelle(),
                ligne.getQuantite(),
                ligne.getPrixUnitaire(),
                sousTotal
        );
    }
}
