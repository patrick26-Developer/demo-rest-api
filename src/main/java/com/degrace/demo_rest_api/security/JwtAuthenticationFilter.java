// Package sécurité
package com.degrace.demo_rest_api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtre exécuté une fois par requête, avant le filtre d'authentification standard.
 * <p>
 * Rôle : lire l'en-tête {@code Authorization: Bearer <jwt>}, vérifier le jeton, recharger
 * l'utilisateur depuis la base (pour prendre en compte immédiatement une désactivation ou un
 * changement de rôle) et alimenter le {@code SecurityContext}.
 * Si aucun jeton valide n'est présent, la requête continue sans authentification :
 * les endpoints publics restent accessibles, les autres répondent 401 via l'entry point.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    // Préfixe standard de l'en-tête Authorization
    private static final String PREFIXE_BEARER = "Bearer ";

    // Service de vérification des jetons
    private final JwtService jwtService;

    // Service de chargement des utilisateurs
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete,
                                    @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {

        String entete = requete.getHeader(HttpHeaders.AUTHORIZATION);

        // Pas d'en-tête Bearer ou utilisateur déjà authentifié : on passe au filtre suivant
        if (entete == null || !entete.startsWith(PREFIXE_BEARER)
                || SecurityContextHolder.getContext().getAuthentication() != null) {
            chaine.doFilter(requete, reponse);
            return;
        }

        // Extraction du jeton (suppression du préfixe "Bearer ")
        String jeton = entete.substring(PREFIXE_BEARER.length()).trim();
        if (jeton.isEmpty()) {
            chaine.doFilter(requete, reponse);
            return;
        }

        // Vérification du jeton puis chargement de l'utilisateur à jour depuis la base
        jwtService.extraireSujet(jeton).ifPresent(email -> {
            try {
                UserDetails utilisateur = userDetailsService.loadUserByUsername(email);
                if (utilisateur.isEnabled()) {
                    UsernamePasswordAuthenticationToken authentification =
                            new UsernamePasswordAuthenticationToken(utilisateur, null, utilisateur.getAuthorities());
                    authentification.setDetails(new WebAuthenticationDetailsSource().buildDetails(requete));
                    SecurityContextHolder.getContext().setAuthentication(authentification);
                } else {
                    // Compte désactivé depuis l'émission du jeton : on refuse l'authentification
                    log.debug("Jeton valide mais compte désactivé : {}", email);
                    SecurityContextHolder.clearContext();
                }
            } catch (UsernameNotFoundException ex) {
                // Utilisateur supprimé depuis l'émission du jeton : requête non authentifiée
                log.debug("Jeton valide mais utilisateur inexistant : {}", email);
                SecurityContextHolder.clearContext();
            }
        });

        chaine.doFilter(requete, reponse);
    }
}
