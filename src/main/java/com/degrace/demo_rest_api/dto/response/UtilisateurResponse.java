// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

import java.time.Instant;
import java.util.Set;

/**
 * Représentation d'un utilisateur (sans jamais exposer le mot de passe, même haché).
 * {@code permissions} contient les codes effectifs (union des permissions de tous les rôles) :
 * pratique pour que le frontend adapte l'affichage des actions autorisées.
 */
public record UtilisateurResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        boolean actif,
        Set<RoleResponse> roles,
        Set<String> permissions,
        Instant createdAt,
        Instant updatedAt
) {
}
