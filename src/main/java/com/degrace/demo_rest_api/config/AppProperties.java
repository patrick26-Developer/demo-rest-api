// Package de configuration
package com.degrace.demo_rest_api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Propriétés applicatives typées et validées (préfixe {@code app.*} dans application.properties).
 * <p>
 * Avantage par rapport à {@code @Value} dispersé : un seul endroit pour documenter, valider
 * et faire évoluer la configuration ; l'application refuse de démarrer si une propriété
 * obligatoire est absente ou invalide (principe « fail fast »).
 */
@Validated
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    // Configuration de l'authentification JWT
    @Valid
    private final Jwt jwt = new Jwt();

    // Configuration du stockage des fichiers (images)
    @Valid
    private final Storage storage = new Storage();

    // Configuration CORS (origines autorisées pour les navigateurs)
    private final Cors cors = new Cors();

    // Configuration du jeu de données de démonstration (seed)
    private final Seed seed = new Seed();

    public Jwt getJwt() {
        return jwt;
    }

    public Storage getStorage() {
        return storage;
    }

    public Cors getCors() {
        return cors;
    }

    public Seed getSeed() {
        return seed;
    }

    /**
     * Paramètres JWT.
     */
    public static class Jwt {

        // Clé secrète encodée en Base64 (obligatoire, fournie par la variable d'environnement JWT_SECRET)
        @NotBlank(message = "La propriété app.jwt.secret (JWT_SECRET) est obligatoire")
        private String secret;

        // Durée de vie courte du jeton d'accès (15 minutes par défaut)
        private Duration accessTokenTtl = Duration.ofMinutes(15);

        // Durée de vie du jeton de rafraîchissement (7 jours par défaut)
        private Duration refreshTokenTtl = Duration.ofDays(7);

        // Émetteur (iss) vérifié à chaque validation de jeton
        private String issuer = "demo-rest-api";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public Duration getAccessTokenTtl() {
            return accessTokenTtl;
        }

        public void setAccessTokenTtl(Duration accessTokenTtl) {
            this.accessTokenTtl = accessTokenTtl;
        }

        public Duration getRefreshTokenTtl() {
            return refreshTokenTtl;
        }

        public void setRefreshTokenTtl(Duration refreshTokenTtl) {
            this.refreshTokenTtl = refreshTokenTtl;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }
    }

    /**
     * Paramètres du stockage physique des fichiers.
     */
    public static class Storage {

        // Répertoire racine de stockage (relatif au répertoire de lancement ou absolu)
        @NotBlank(message = "La propriété app.storage.repertoire est obligatoire")
        private String repertoire = "uploads";

        // Taille maximale acceptée par fichier (doit rester cohérente avec spring.servlet.multipart)
        private DataSize tailleMax = DataSize.ofMegabytes(5);

        // Types MIME autorisés (liste blanche) ; le type réel est en plus vérifié par signature binaire
        @NotEmpty(message = "Au moins un type de fichier autorisé doit être configuré")
        private List<String> typesAutorises = new ArrayList<>(List.of("image/jpeg", "image/png", "image/gif", "image/webp"));

        public String getRepertoire() {
            return repertoire;
        }

        public void setRepertoire(String repertoire) {
            this.repertoire = repertoire;
        }

        public DataSize getTailleMax() {
            return tailleMax;
        }

        public void setTailleMax(DataSize tailleMax) {
            this.tailleMax = tailleMax;
        }

        public List<String> getTypesAutorises() {
            return typesAutorises;
        }

        public void setTypesAutorises(List<String> typesAutorises) {
            this.typesAutorises = typesAutorises;
        }
    }

    /**
     * Paramètres CORS : origines des applications front autorisées à appeler l'API.
     */
    public static class Cors {

        // Liste des origines autorisées (ex. http://localhost:5173 pour Vite, http://localhost:3000 pour React)
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000", "http://localhost:5173"));

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    /**
     * Paramètres du seed de démonstration.
     */
    public static class Seed {

        // Active ou désactive le jeu de données de démonstration (false en production)
        private boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }
}
