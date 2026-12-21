// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

/**
 * Informations générales exposées à la racine de l'API (point d'entrée public).
 */
public record ApiInfoResponse(
        String nom,
        String version,
        String description,
        String documentation,
        String sante
) {
}
