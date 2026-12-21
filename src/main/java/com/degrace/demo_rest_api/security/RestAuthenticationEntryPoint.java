// Package sécurité
package com.degrace.demo_rest_api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Réponse personnalisée lorsqu'une requête protégée arrive sans authentification valide
 * (aucun jeton, jeton expiré, signature invalide, compte désactivé).
 * Retourne un JSON ProblemDetail 401 homogène avec le reste de l'API, au lieu de la page
 * d'erreur par défaut de Spring Security.
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    // Utilitaire d'écriture des erreurs JSON
    private final SecurityErrorWriter errorWriter;

    @Override
    public void commence(HttpServletRequest requete, HttpServletResponse reponse,
                         AuthenticationException exception) throws IOException {
        errorWriter.ecrire(
                requete,
                reponse,
                HttpStatus.UNAUTHORIZED,
                "Authentification requise",
                "Authentification requise : fournissez un jeton JWT valide dans l'en-tête Authorization.",
                "NON_AUTHENTIFIE"
        );
    }
}
