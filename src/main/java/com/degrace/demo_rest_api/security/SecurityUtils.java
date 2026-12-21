// Package sécurité
package com.degrace.demo_rest_api.security;

import com.degrace.demo_rest_api.exception.AuthenticationFailedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Petites fonctions utilitaires pour lire l'utilisateur authentifié depuis le contexte
 * de sécurité Spring. Centralisé ici pour éviter de dupliquer ce code dans les services.
 */
public final class SecurityUtils {

    // Classe utilitaire : constructeur privé pour empêcher l'instanciation
    private SecurityUtils() {
    }

    /**
     * Retourne l'utilisateur actuellement authentifié, s'il existe.
     */
    public static Optional<UserPrincipal> utilisateurCourant() {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        if (authentification != null && authentification.isAuthenticated()
                && authentification.getPrincipal() instanceof UserPrincipal principal) {
            return Optional.of(principal);
        }
        return Optional.empty();
    }

    /**
     * Retourne l'utilisateur courant ou lève une exception 401 s'il n'y en a pas.
     */
    public static UserPrincipal utilisateurCourantObligatoire() {
        return utilisateurCourant()
                .orElseThrow(() -> new AuthenticationFailedException("Authentification requise pour cette opération."));
    }
}
