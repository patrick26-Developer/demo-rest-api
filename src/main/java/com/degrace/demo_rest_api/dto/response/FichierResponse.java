// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import java.time.Instant;

/**
 * Métadonnées d'un fichier exposées au client.
 * Les URL de contenu (affichage inline) et de téléchargement (pièce jointe) sont fournies
 * prêtes à l'emploi pour le frontend.
 */
public record FichierResponse(
        Long id,
        String nomOriginal,
        String typeContenu,
        long taille,
        String hashSha256,
        String uploadePar,
        String urlContenu,
        String urlTelechargement,
        Instant createdAt
) {
}
