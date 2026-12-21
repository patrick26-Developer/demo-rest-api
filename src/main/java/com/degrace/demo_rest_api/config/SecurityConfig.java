// Package de configuration
package com.degrace.demo_rest_api.config;

import com.degrace.demo_rest_api.security.JwtAuthenticationFilter;
import com.degrace.demo_rest_api.security.RestAccessDeniedHandler;
import com.degrace.demo_rest_api.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuration centrale de Spring Security.
 * <p>
 * Modèle retenu : API REST <strong>stateless</strong> à base de JWT.
 * <ul>
 *   <li>aucune session HTTP (pas de cookie JSESSIONID) : chaque requête porte son jeton ;</li>
 *   <li>CSRF désactivé : inutile sans cookies de session, et les navigateurs n'ajoutent pas
 *       automatiquement l'en-tête Authorization ;</li>
 *   <li>formLogin et httpBasic désactivés : seuls les endpoints JWT sont utilisés ;</li>
 *   <li>contrôle fin par permissions dans les contrôleurs via {@code @PreAuthorize} ;</li>
 *   <li>réponses 401 et 403 normalisées au format ProblemDetail JSON.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
// Active @PreAuthorize sur les contrôleurs et services (sécurité au niveau des méthodes)
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    // Filtre qui authentifie les requêtes porteuses d'un JWT
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    // Point d'entrée 401 personnalisé
    private final RestAuthenticationEntryPoint authenticationEntryPoint;

    // Gestionnaire 403 personnalisé
    private final RestAccessDeniedHandler accessDeniedHandler;

    // Propriétés applicatives (CORS notamment)
    private final AppProperties proprietes;

    /**
     * Encodeur de mots de passe : BCrypt avec sel aléatoire et facteur de coût par défaut (10).
     * Le hachage est volontairement lent pour résister aux attaques par force brute.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Gestionnaire d'authentification utilisé par AuthService lors du login.
     * Construit explicitement avec le UserDetailsService et l'encodeur BCrypt.
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider fournisseur = new DaoAuthenticationProvider(userDetailsService);
        fournisseur.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(fournisseur);
    }

    /**
     * Chaîne de filtres de sécurité : règles d'accès, gestion des erreurs, filtre JWT.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // API stateless : pas de session, donc pas de protection CSRF nécessaire
                .csrf(AbstractHttpConfigurer::disable)
                // Application de la politique CORS définie ci-dessous
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // Aucune session HTTP créée ni utilisée
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Désactivation des mécanismes d'authentification par défaut non utilisés
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // Règles d'autorisation par URL (le contrôle fin se fait ensuite par @PreAuthorize)
                .authorizeHttpRequests(auth -> auth
                        // Pré-vérifications CORS des navigateurs
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Point d'entrée et santé de l'application (supervision)
                        .requestMatchers("/", "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // Authentification publique (inscription, connexion, renouvellement de jeton)
                        .requestMatchers(
                                "/api/v1/auth/inscription",
                                "/api/v1/auth/connexion",
                                "/api/v1/auth/rafraichir"
                        ).permitAll()
                        // Documentation OpenAPI / Swagger UI (désactivable en production via springdoc.*.enabled=false)
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                        // Toutes les autres requêtes exigent un utilisateur authentifié
                        .anyRequest().authenticated()
                )
                // Réponses JSON normalisées pour 401 et 403
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                // Le filtre JWT s'exécute avant le filtre d'authentification par formulaire
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * Politique CORS : seules les origines configurées (applications front) peuvent appeler l'API
     * depuis un navigateur. Les en-têtes exposés permettent au front de lire Content-Disposition
     * (nom du fichier téléchargé) et X-Request-Id (traçabilité).
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(proprietes.getCors().getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Request-Id"));
        configuration.setExposedHeaders(List.of("Content-Disposition", "X-Request-Id", "Location"));
        // Pas de cookies : les identifiants voyagent dans l'en-tête Authorization
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
