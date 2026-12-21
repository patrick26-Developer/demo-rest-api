// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.config.AppProperties;
import com.degrace.demo_rest_api.entities.RefreshToken;
import com.degrace.demo_rest_api.entities.Utilisateur;
import com.degrace.demo_rest_api.exception.AuthenticationFailedException;
import com.degrace.demo_rest_api.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Gestion des jetons de rafraîchissement opaques (rotation, révocation, détection de réutilisation).
 * <p>
 * Fonctionnement :
 * <ul>
 *   <li>un jeton aléatoire de 64 octets (512 bits) est remis en clair au client ;</li>
 *   <li>seul son condensé SHA-256 est stocké en base ;</li>
 *   <li>à chaque renouvellement, l'ancien jeton est révoqué et un nouveau est émis (rotation) ;</li>
 *   <li>si un jeton déjà révoqué est présenté à nouveau (vol probable), toutes les sessions de
 *       l'utilisateur sont révoquées ;</li>
 *   <li>les échecs d'authentification ne font pas rollback de la transaction afin que les
 *       révocations de sécurité soient bien enregistrées.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    // Générateur de nombres aléatoires cryptographiquement sûr
    private static final SecureRandom ALEATOIRE = new SecureRandom();

    // Repository des jetons de rafraîchissement
    private final RefreshTokenRepository refreshTokenRepository;

    // Propriétés (durée de vie des jetons)
    private final AppProperties proprietes;

    /**
     * Jeton nouvellement émis : valeur en clair (remise une seule fois au client) et expiration.
     */
    public record JetonEmis(String jetonClair, Instant dateExpiration) {
    }

    /**
     * Résultat d'une rotation : utilisateur propriétaire et nouveau jeton émis.
     */
    public record ResultatRotation(Utilisateur utilisateur, JetonEmis nouveauJeton) {
    }

    /**
     * Émet et enregistre un nouveau jeton de rafraîchissement pour un utilisateur.
     */
    @Transactional
    public JetonEmis creer(Utilisateur utilisateur) {
        String jetonClair = genererJetonOpaque();
        Instant expiration = Instant.now().plus(proprietes.getJwt().getRefreshTokenTtl());

        RefreshToken entite = new RefreshToken();
        entite.setTokenHash(hacherSha256(jetonClair));
        entite.setUtilisateur(utilisateur);
        entite.setDateExpiration(expiration);
        entite.setRevoque(false);
        refreshTokenRepository.save(entite);

        return new JetonEmis(jetonClair, expiration);
    }

    /**
     * Vérifie un jeton de rafraîchissement et effectue une rotation.
     * Les révocations éventuelles sont conservées même si une exception d'authentification est levée
     * ({@code noRollbackFor}).
     *
     * @throws AuthenticationFailedException si le jeton est inconnu, révoqué, expiré ou si le compte est désactivé
     */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public ResultatRotation rafraichir(String jetonClair) {
        RefreshToken jeton = refreshTokenRepository.findByTokenHash(hacherSha256(jetonClair))
                .orElseThrow(() -> new AuthenticationFailedException("Jeton de rafraîchissement invalide ou expiré."));

        // Jeton déjà révoqué présenté à nouveau : signe probable de vol → révocation de toutes les sessions
        if (jeton.isRevoque()) {
            refreshTokenRepository.revoquerTousParUtilisateur(jeton.getUtilisateur().getId());
            throw new AuthenticationFailedException(
                    "Jeton de rafraîchissement déjà utilisé : toutes les sessions ont été révoquées par sécurité.");
        }

        // Jeton expiré : on le révoque et on refuse
        if (jeton.getDateExpiration().isBefore(Instant.now())) {
            jeton.setRevoque(true);
            refreshTokenRepository.save(jeton);
            throw new AuthenticationFailedException("Jeton de rafraîchissement expiré. Veuillez vous reconnecter.");
        }

        // Compte désactivé entre-temps : révocation de tous ses jetons
        Utilisateur utilisateur = jeton.getUtilisateur();
        if (!utilisateur.isActif()) {
            refreshTokenRepository.revoquerTousParUtilisateur(utilisateur.getId());
            throw new AuthenticationFailedException("Compte désactivé. Contactez un administrateur.");
        }

        // Rotation : l'ancien jeton est révoqué, un nouveau jeton est émis
        jeton.setRevoque(true);
        refreshTokenRepository.save(jeton);
        JetonEmis nouveauJeton = creer(utilisateur);
        return new ResultatRotation(utilisateur, nouveauJeton);
    }

    /**
     * Révoque un jeton précis (déconnexion). Opération idempotente : un jeton inconnu est ignoré.
     */
    @Transactional
    public void revoquer(String jetonClair) {
        refreshTokenRepository.findByTokenHash(hacherSha256(jetonClair)).ifPresent(jeton -> {
            if (!jeton.isRevoque()) {
                jeton.setRevoque(true);
                refreshTokenRepository.save(jeton);
            }
        });
    }

    /**
     * Révoque tous les jetons actifs d'un utilisateur (déconnexion globale, changement de mot de passe,
     * désactivation du compte, suppression).
     */
    @Transactional
    public void revoquerTous(Long utilisateurId) {
        refreshTokenRepository.revoquerTousParUtilisateur(utilisateurId);
    }

    /**
     * Génère un jeton opaque aléatoire : 64 octets (512 bits) encodés en Base64 URL sans padding.
     */
    public static String genererJetonOpaque() {
        byte[] octets = new byte[64];
        ALEATOIRE.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    /**
     * Calcule le condensé SHA-256 hexadécimal d'une chaîne (le jeton en clair n'est jamais stocké).
     */
    public static String hacherSha256(String valeur) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valeur.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            // SHA-256 est garanti par la spécification Java
            throw new IllegalStateException("Algorithme SHA-256 indisponible", ex);
        }
    }
}
