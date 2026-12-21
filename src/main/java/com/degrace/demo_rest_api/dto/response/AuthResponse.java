// Package des DTO de réponse
package com.degrace.demo_rest_api.dto.response;

/**
 * Réponse d'authentification : jetons JWT + profil de l'utilisateur connecté.
 *
 * @param accessToken  jeton JWT de courte durée à envoyer dans l'en-tête Authorization: Bearer ...
 * @param refreshToken jeton opaque de longue durée, à conserver de façon sécurisée côté client
 * @param tokenType    toujours "Bearer"
 * @param expiresIn    durée de validité du jeton d'accès en secondes
 * @param utilisateur  profil complet (rôles et permissions effectives)
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UtilisateurResponse utilisateur
) {
}
