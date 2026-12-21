// Package de configuration
package com.degrace.demo_rest_api.config;

import com.degrace.demo_rest_api.security.SecurityUtils;
import com.degrace.demo_rest_api.security.UserPrincipal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

/**
 * Active l'audit automatique Spring Data JPA (createdAt, updatedAt, createdBy, lastModifiedBy).
 * L'auteur est l'email de l'utilisateur authentifié, ou "system" pour les traitements
 * automatiques (seed au démarrage, tâches planifiées).
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaAuditingConfig {

    /**
     * Fournit l'identité de l'auteur courant pour les champs @CreatedBy et @LastModifiedBy.
     */
    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> Optional.of(
                SecurityUtils.utilisateurCourant()
                        .map(UserPrincipal::email)
                        .orElse("system")
        );
    }
}
