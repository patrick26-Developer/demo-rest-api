// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

/**
 * Repository des jetons de rafraîchissement.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // Recherche un jeton par son condensé SHA-256 (le jeton en clair n'est jamais stocké)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Révoque en une seule requête tous les jetons actifs d'un utilisateur
     * (déconnexion globale, changement de mot de passe, désactivation, suppression).
     */
    @Modifying(flushAutomatically = true)
    @Query("update RefreshToken r set r.revoque = true, r.updatedAt = CURRENT_TIMESTAMP "
            + "where r.utilisateur.id = :utilisateurId and r.revoque = false")
    int revoquerTousParUtilisateur(@Param("utilisateurId") Long utilisateurId);

    /**
     * Supprime les jetons expirés ou révoqués depuis longtemps (purge périodique éventuelle).
     */
    @Modifying
    @Query("delete from RefreshToken r where r.dateExpiration < :dateLimite")
    int supprimerExpiresAvant(@Param("dateLimite") Instant dateLimite);
}
