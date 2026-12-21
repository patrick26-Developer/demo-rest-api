// Package de configuration
package com.degrace.demo_rest_api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration de la documentation OpenAPI 3 générée automatiquement par Springdoc.
 * <p>
 * La console Swagger UI est accessible sur {@code /swagger-ui.html} en développement.
 * Le schéma de sécurité « bearerAuth » permet de saisir un JWT dans Swagger UI pour tester
 * les endpoints protégés (bouton Authorize).
 */
@Configuration
public class OpenApiConfig {

    /**
     * Métadonnées générales de l'API et schéma d'authentification Bearer JWT.
     */
    @Bean
    public OpenAPI apiOpenAPI() {
        final String nomSchemaSecurite = "bearerAuth";
        return new OpenAPI()
                // Informations générales affichées en tête de la documentation
                .info(new Info()
                        .title("API demo-rest-api")
                        .version("v1")
                        .description("""
                                API REST de référence (Spring Boot 4 / Java 25 / PostgreSQL) :
                                CRUD complet, recherche, filtres, tri, pagination, upload/download d'images,
                                gestion des utilisateurs, rôles et permissions (JWT + RBAC), erreurs normalisées RFC 9457.
                                """)
                        .contact(new Contact().name("Équipe Degrace"))
                        .license(new License().name("Usage pédagogique et professionnel")))
                // Déclaration du schéma d'authentification Bearer JWT
                .components(new Components().addSecuritySchemes(nomSchemaSecurite,
                        new SecurityScheme()
                                .name(nomSchemaSecurite)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Saisir le jeton d'accès obtenu via POST /api/v1/auth/connexion")))
                // Exigence de sécurité appliquée globalement (les endpoints publics restent accessibles sans jeton)
                .addSecurityItem(new SecurityRequirement().addList(nomSchemaSecurite));
    }
}
