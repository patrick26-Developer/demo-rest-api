// Package sécurité
package com.degrace.demo_rest_api.security;

import com.degrace.demo_rest_api.config.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Écrit une réponse d'erreur JSON au format RFC 9457 (ProblemDetail) directement dans la réponse
 * HTTP. Utilisé par les gestionnaires d'erreurs de la chaîne de sécurité (401 et 403), qui
 * s'exécutent avant les contrôleurs et ne passent donc pas par {@code GlobalExceptionHandler}.
 * Le format produit est identique à celui du gestionnaire global : cohérence garantie pour les clients.
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorWriter {

    // Sérialiseur JSON de Spring Boot 4 (Jackson 3)
    private final ObjectMapper objectMapper;

    /**
     * Construit et écrit une réponse d'erreur normalisée.
     */
    public void ecrire(HttpServletRequest requete, HttpServletResponse reponse, HttpStatus statut,
                       String titre, String detail, String code) throws IOException {
        // Corps conforme au format ProblemDetail + extensions (code, timestamp, requestId)
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("type", "about:blank");
        corps.put("title", titre);
        corps.put("status", statut.value());
        corps.put("detail", detail);
        corps.put("instance", requete.getRequestURI());
        corps.put("code", code);
        corps.put("timestamp", Instant.now().toString());
        String requestId = MDC.get(RequestIdFilter.MDC_CLE);
        if (requestId != null) {
            corps.put("requestId", requestId);
        }

        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(reponse.getOutputStream(), corps);
    }
}
