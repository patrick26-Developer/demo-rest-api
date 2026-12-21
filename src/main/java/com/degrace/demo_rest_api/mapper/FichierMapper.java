// Package des mappers (conversion entité JPA ↔ DTO)
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.response.FichierResponse;
import com.degrace.demo_rest_api.entities.Fichier;

/**
 * Conversion des métadonnées de fichier en DTO de réponse.
 */
public final class FichierMapper {

    // Préfixe de l'API versionnée
    private static final String BASE_API = "/api/v1/fichiers/";

    // Classe utilitaire
    private FichierMapper() {
    }

    /**
     * Convertit un Fichier en FichierResponse en construisant les URL d'accès au contenu.
     */
    public static FichierResponse toResponse(Fichier fichier) {
        if (fichier == null) {
            return null;
        }
        return new FichierResponse(
                fichier.getId(),
                fichier.getNomOriginal(),
                fichier.getTypeContenu(),
                fichier.getTaille(),
                fichier.getHashSha256(),
                fichier.getUploadePar(),
                BASE_API + fichier.getId() + "/contenu",
                BASE_API + fichier.getId() + "/telecharger",
                fichier.getCreatedAt()
        );
    }
}
