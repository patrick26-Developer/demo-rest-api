// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Jeton de rafraîchissement opaque (refresh token) stocké en base pour permettre
 * la rotation, la révocation (déconnexion) et la détection de réutilisation.
 * <p>
 * Seul le condensé SHA-256 du jeton est stocké ({@code tokenHash}) : même en cas de fuite
 * de la base, les jetons en clair ne sont pas exploitables.
 * Le jeton d'accès JWT, lui, reste sans état (stateless) et de courte durée (15 minutes).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Condensé SHA-256 (hexadécimal) du jeton opaque remis au client
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    // Propriétaire du jeton
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    // Date d'expiration du jeton
    @Column(name = "date_expiration", nullable = false)
    private Instant dateExpiration;

    // Jeton révoqué (déconnexion, rotation, changement de mot de passe, désactivation du compte)
    @Column(nullable = false)
    private boolean revoque = false;
}
