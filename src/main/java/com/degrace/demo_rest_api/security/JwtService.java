// Package sécurité
package com.degrace.demo_rest_api.security;

import com.degrace.demo_rest_api.config.AppProperties;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.MacAlgorithm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * Service de création et de vérification des jetons d'accès JWT (signature HMAC-SHA).
 * <p>
 * Choix de conception :
 * <ul>
 *   <li>algorithme adapté automatiquement à la taille de la clé (HS512 pour 64 octets, HS384, HS256) ;</li>
 *   <li>émetteur ({@code iss}) et expiration ({@code exp}) systématiquement vérifiés ;</li>
 *   <li>identifiant unique ({@code jti}) pour faciliter l'audit et une future liste noire ;</li>
 *   <li>le jeton ne contient que des informations non sensibles (email, id, noms des rôles).</li>
 * </ul>
 * La clé secrète provient de la variable d'environnement {@code JWT_SECRET} (Base64),
 * jamais codée en dur dans le code source.
 */
@Slf4j
@Service
public class JwtService {

    // Clé cryptographique utilisée pour signer et vérifier les jetons
    private final SecretKey cle;

    // Algorithme de signature retenu selon la longueur de la clé
    private final MacAlgorithm algorithme;

    // Durée de vie du jeton d'accès
    private final long dureeAccesSecondes;

    // Émetteur attendu dans le champ "iss"
    private final String emetteur;

    /**
     * Construit le service à partir de la configuration typée et valide la clé au démarrage.
     */
    public JwtService(AppProperties proprietes) {
        byte[] octetsCle;
        try {
            // La clé est fournie encodée en Base64 dans le fichier .env
            octetsCle = Decoders.BASE64.decode(proprietes.getJwt().getSecret());
        } catch (RuntimeException ex) {
            throw new IllegalStateException("JWT_SECRET doit être une chaîne encodée en Base64 valide.", ex);
        }

        // HS512 exige au moins 64 octets, HS384 48 octets, HS256 32 octets (RFC 7518)
        int nombreBits = octetsCle.length * 8;
        if (nombreBits >= 512) {
            this.algorithme = Jwts.SIG.HS512;
        } else if (nombreBits >= 384) {
            this.algorithme = Jwts.SIG.HS384;
        } else if (nombreBits >= 256) {
            this.algorithme = Jwts.SIG.HS256;
        } else {
            throw new IllegalStateException(
                    "JWT_SECRET est trop court (" + nombreBits + " bits) : 256 bits minimum sont requis. "
                            + "Générez une clé avec : openssl rand -base64 64");
        }

        this.cle = Keys.hmacShaKeyFor(octetsCle);
        this.dureeAccesSecondes = proprietes.getJwt().getAccessTokenTtl().toSeconds();
        this.emetteur = proprietes.getJwt().getIssuer();
        log.info("Service JWT initialisé (algorithme={}, durée jeton d'accès={}s)", algorithme.getId(), dureeAccesSecondes);
    }

    /**
     * Génère un jeton d'accès signé pour un utilisateur.
     * L'entité doit avoir ses rôles chargés (transaction ouverte).
     */
    public String genererJetonAcces(Utilisateur utilisateur) {
        Instant maintenant = Instant.now();
        Instant expiration = maintenant.plusSeconds(dureeAccesSecondes);

        return Jwts.builder()
                .issuer(emetteur)
                .subject(utilisateur.getEmail())
                .claim("uid", utilisateur.getId())
                .claim("roles", utilisateur.getRoles().stream().map(Role::getNom).sorted().toList())
                .issuedAt(Date.from(maintenant))
                .expiration(Date.from(expiration))
                .id(UUID.randomUUID().toString())
                .signWith(cle, algorithme)
                .compact();
    }

    /**
     * Vérifie la signature, l'émetteur et l'expiration d'un jeton, puis retourne son sujet (email).
     * Retourne {@link Optional#empty()} si le jeton est invalide, expiré ou altéré
     * (aucune exception ne remonte au filtre : un jeton invalide laisse simplement la requête
     * non authentifiée, et l'API répond 401).
     */
    public Optional<String> extraireSujet(String jeton) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(cle)
                    .requireIssuer(emetteur)
                    .build()
                    .parseSignedClaims(jeton)
                    .getPayload();
            return Optional.ofNullable(claims.getSubject());
        } catch (JwtException | IllegalArgumentException ex) {
            // Journalisé en debug uniquement : un jeton invalide est un cas courant (expiration)
            log.debug("Jeton JWT rejeté : {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Durée de validité du jeton d'accès en secondes (exposée au client dans expiresIn).
     */
    public long getDureeAccesSecondes() {
        return dureeAccesSecondes;
    }
}
