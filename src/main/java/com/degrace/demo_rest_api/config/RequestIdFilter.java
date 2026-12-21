// Package de configuration
package com.degrace.demo_rest_api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Filtre de traçabilité exécuté avant tous les autres (y compris la chaîne de sécurité).
 * <p>
 * Il attribue à chaque requête un identifiant unique :
 * <ul>
 *   <li>repris de l'en-tête {@code X-Request-Id} s'il est fourni et valide (8 à 64 caractères
 *       alphanumériques ou tirets), ce qui permet de corréler les journaux entre microservices ;</li>
 *   <li>sinon généré aléatoirement (UUID).</li>
 * </ul>
 * L'identifiant est placé dans le MDC SLF4J (présent dans chaque ligne de journal grâce au
 * pattern de corrélation configuré dans application.properties), renvoyé dans l'en-tête de
 * réponse {@code X-Request-Id} et inclus dans les réponses d'erreur ({@code requestId}).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    // Nom de l'en-tête HTTP de corrélation
    public static final String EN_TETE = "X-Request-Id";

    // Clé utilisée dans le MDC SLF4J
    public static final String MDC_CLE = "traceId";

    // Format accepté pour un identifiant fourni par le client (évite l'injection dans les journaux)
    private static final Pattern FORMAT_VALIDE = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete,
                                    @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        String requestId = requete.getHeader(EN_TETE);
        if (requestId == null || !FORMAT_VALIDE.matcher(requestId).matches()) {
            requestId = UUID.randomUUID().toString();
        }

        // Association de l'identifiant au thread courant pour tous les journaux de la requête
        MDC.put(MDC_CLE, requestId);
        // Renvoi de l'identifiant au client pour qu'il puisse le citer en cas d'incident
        reponse.setHeader(EN_TETE, requestId);
        try {
            chaine.doFilter(requete, reponse);
        } finally {
            // Nettoyage obligatoire : les threads Tomcat sont réutilisés entre requêtes
            MDC.remove(MDC_CLE);
        }
    }
}
