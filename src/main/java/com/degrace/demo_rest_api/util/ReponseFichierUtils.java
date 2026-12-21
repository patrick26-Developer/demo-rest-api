// Package des utilitaires applicatifs
package com.degrace.demo_rest_api.util;

import com.degrace.demo_rest_api.entities.Fichier;
import com.degrace.demo_rest_api.service.FichierService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * Construit la réponse HTTP de téléchargement/affichage d'un fichier, avec des en-têtes
 * conformes aux bonnes pratiques :
 * <ul>
 *   <li>{@code Content-Type} issu du type réel détecté et stocké (jamais du nom fourni) ;</li>
 *   <li>{@code Content-Disposition} inline (affichage) ou attachment (téléchargement), avec
 *       encodage RFC 5987 pour les noms accentués ;</li>
 *   <li>{@code Cache-Control: private, no-cache} : contenu protégé, non mis en cache partagé ;</li>
 *   <li>{@code Content-Length} pour éviter la mise en tampon côté serveur.</li>
 * </ul>
 */
public final class ReponseFichierUtils {

    // Classe utilitaire
    private ReponseFichierUtils() {
    }

    /**
     * Transforme un contenu de fichier en réponse HTTP prête à être renvoyée.
     *
     * @param contenu     ressource physique + métadonnées
     * @param pieceJointe true = téléchargement (attachment), false = affichage navigateur (inline)
     */
    public static ResponseEntity<Resource> construireReponse(FichierService.ContenuFichier contenu, boolean pieceJointe) {
        Fichier fichier = contenu.fichier();

        // En-tête Content-Disposition avec nom d'origine encodé en UTF-8 (accents, espaces...)
        ContentDisposition disposition = (pieceJointe ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(fichier.getNomOriginal(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(fichier.getTypeContenu()))
                .contentLength(fichier.getTaille())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(contenu.ressource());
    }
}
