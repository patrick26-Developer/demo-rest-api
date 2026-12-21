// Package sécurité
package com.degrace.demo_rest_api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Réponse personnalisée lorsqu'un utilisateur authentifié tente une opération
 * pour laquelle il n'a pas la permission requise (HTTP 403).
 */
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    // Utilitaire d'écriture des erreurs JSON
    private final SecurityErrorWriter errorWriter;

    @Override
    public void handle(HttpServletRequest requete, HttpServletResponse reponse,
                       AccessDeniedException exception) throws IOException {
        errorWriter.ecrire(
                requete,
                reponse,
                HttpStatus.FORBIDDEN,
                "Accès refusé",
                "Vous n'avez pas les droits nécessaires pour effectuer cette opération.",
                "ACCES_REFUSE"
        );
    }
}
