// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.request.ChangementMotDePasseRequest;
import com.degrace.demo_rest_api.dto.request.ConnexionRequest;
import com.degrace.demo_rest_api.dto.request.DeconnexionRequest;
import com.degrace.demo_rest_api.dto.request.InscriptionRequest;
import com.degrace.demo_rest_api.dto.request.RafraichirTokenRequest;
import com.degrace.demo_rest_api.dto.response.AuthResponse;
import com.degrace.demo_rest_api.dto.response.UtilisateurResponse;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import com.degrace.demo_rest_api.exception.AuthenticationFailedException;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.DuplicateResourceException;
import com.degrace.demo_rest_api.mapper.UtilisateurMapper;
import com.degrace.demo_rest_api.repository.RoleRepository;
import com.degrace.demo_rest_api.repository.UtilisateurRepository;
import com.degrace.demo_rest_api.security.JwtService;
import com.degrace.demo_rest_api.security.RoleName;
import com.degrace.demo_rest_api.security.SecurityUtils;
import com.degrace.demo_rest_api.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

/**
 * Service d'authentification : inscription, connexion, renouvellement de jeton,
 * déconnexion, profil courant et changement de mot de passe.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    // Type de jeton renvoyé dans les réponses (standard OAuth2 Bearer)
    private static final String TYPE_JETON = "Bearer";

    // Dépendances du service
    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    /**
     * Inscrit un nouvel utilisateur avec le rôle LECTEUR (jamais un rôle choisi par le client)
     * et retourne immédiatement une paire de jetons (connexion automatique).
     */
    @Transactional
    public AuthResponse inscrire(InscriptionRequest requete) {
        // Vérification de la confirmation du mot de passe
        if (!requete.motDePasse().equals(requete.confirmationMotDePasse())) {
            throw new BusinessException("Le mot de passe et sa confirmation ne correspondent pas.");
        }

        // Normalisation et contrôle d'unicité de l'email
        String email = requete.email().trim().toLowerCase();
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email : " + email);
        }

        // Rôle par défaut : LECTEUR (principe du moindre privilège)
        Role roleLecteur = roleRepository.findByNom(RoleName.LECTEUR.name())
                .orElseThrow(() -> new BusinessException("Le rôle LECTEUR est introuvable : vérifiez le seed de la base."));

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(requete.nom().trim());
        utilisateur.setPrenom(requete.prenom().trim());
        utilisateur.setEmail(email);
        utilisateur.setTelephone(requete.telephone() == null ? null : requete.telephone().trim());
        // Le mot de passe est immédiatement haché (BCrypt) : jamais stocké en clair
        utilisateur.setMotDePasse(passwordEncoder.encode(requete.motDePasse()));
        utilisateur.setActif(true);
        Set<Role> roles = new HashSet<>();
        roles.add(roleLecteur);
        utilisateur.setRoles(roles);

        Utilisateur sauvegarde = utilisateurRepository.saveAndFlush(utilisateur);
        log.info("Nouvel utilisateur inscrit : id={}, email={}", sauvegarde.getId(), sauvegarde.getEmail());
        return construireReponseAuthentification(sauvegarde);
    }

    /**
     * Authentifie un utilisateur par email + mot de passe et émet une paire de jetons.
     * Le message d'erreur est volontairement générique pour ne pas révéler si l'email existe.
     */
    @Transactional
    public AuthResponse connecter(ConnexionRequest requete) {
        String email = requete.email().trim().toLowerCase();
        try {
            // Délègue la vérification du mot de passe (BCrypt) et du statut actif à Spring Security
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, requete.motDePasse()));
        } catch (AuthenticationException ex) {
            log.warn("Échec de connexion pour l'email : {}", email);
            throw new AuthenticationFailedException("Email ou mot de passe incorrect, ou compte désactivé.");
        }

        Utilisateur utilisateur = utilisateurRepository.findByEmailAvecDroits(email)
                .orElseThrow(() -> new AuthenticationFailedException("Email ou mot de passe incorrect."));
        return construireReponseAuthentification(utilisateur);
    }

    /**
     * Renouvelle le jeton d'accès à partir d'un jeton de rafraîchissement valide (avec rotation).
     * {@code noRollbackFor} garantit que les révocations de sécurité sont conservées en cas d'échec.
     */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public AuthResponse rafraichir(RafraichirTokenRequest requete) {
        RefreshTokenService.ResultatRotation rotation = refreshTokenService.rafraichir(requete.refreshToken());

        // Rechargement complet de l'utilisateur (rôles + permissions à jour) pour le nouveau jeton
        Utilisateur utilisateur = utilisateurRepository.findByEmailAvecDroits(rotation.utilisateur().getEmail())
                .orElseThrow(() -> new AuthenticationFailedException("Compte introuvable."));

        String nouveauJetonAcces = jwtService.genererJetonAcces(utilisateur);
        return new AuthResponse(
                nouveauJetonAcces,
                rotation.nouveauJeton().jetonClair(),
                TYPE_JETON,
                jwtService.getDureeAccesSecondes(),
                UtilisateurMapper.toResponse(utilisateur)
        );
    }

    /**
     * Déconnecte l'utilisateur en révoquant le jeton de rafraîchissement fourni.
     */
    @Transactional
    public void deconnecter(DeconnexionRequest requete) {
        refreshTokenService.revoquer(requete.refreshToken());
    }

    /**
     * Retourne le profil complet de l'utilisateur authentifié (rôles et permissions à jour).
     */
    @Transactional(readOnly = true)
    public UtilisateurResponse profilCourant() {
        UserPrincipal principal = SecurityUtils.utilisateurCourantObligatoire();
        Utilisateur utilisateur = utilisateurRepository.findByIdAvecDroits(principal.id())
                .orElseThrow(() -> new AuthenticationFailedException("Compte introuvable."));
        return UtilisateurMapper.toResponse(utilisateur);
    }

    /**
     * Change le mot de passe de l'utilisateur connecté après vérification de l'ancien mot de passe.
     * Toutes les sessions (jetons de rafraîchissement) sont révoquées par sécurité.
     */
    @Transactional
    public void changerMotDePasse(ChangementMotDePasseRequest requete) {
        UserPrincipal principal = SecurityUtils.utilisateurCourantObligatoire();
        Utilisateur utilisateur = utilisateurRepository.findById(principal.id())
                .orElseThrow(() -> new AuthenticationFailedException("Compte introuvable."));

        if (!passwordEncoder.matches(requete.ancienMotDePasse(), utilisateur.getMotDePasse())) {
            throw new BusinessException("L'ancien mot de passe est incorrect.");
        }
        if (passwordEncoder.matches(requete.nouveauMotDePasse(), utilisateur.getMotDePasse())) {
            throw new BusinessException("Le nouveau mot de passe doit être différent de l'ancien.");
        }

        utilisateur.setMotDePasse(passwordEncoder.encode(requete.nouveauMotDePasse()));
        utilisateurRepository.saveAndFlush(utilisateur);

        // Révocation de toutes les sessions de rafraîchissement
        refreshTokenService.revoquerTous(utilisateur.getId());
        log.info("Mot de passe modifié pour l'utilisateur id={}", utilisateur.getId());
    }

    /**
     * Construit une réponse d'authentification complète : jeton d'accès JWT + jeton de
     * rafraîchissement + profil de l'utilisateur.
     */
    private AuthResponse construireReponseAuthentification(Utilisateur utilisateur) {
        String jetonAcces = jwtService.genererJetonAcces(utilisateur);
        RefreshTokenService.JetonEmis jetonRafraichissement = refreshTokenService.creer(utilisateur);
        return new AuthResponse(
                jetonAcces,
                jetonRafraichissement.jetonClair(),
                TYPE_JETON,
                jwtService.getDureeAccesSecondes(),
                UtilisateurMapper.toResponse(utilisateur)
        );
    }
}
