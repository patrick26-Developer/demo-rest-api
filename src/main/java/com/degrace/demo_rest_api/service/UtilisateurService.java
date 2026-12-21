// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.filter.UtilisateurFilter;
import com.degrace.demo_rest_api.dto.request.ReinitialisationMotDePasseRequest;
import com.degrace.demo_rest_api.dto.request.UtilisateurCreateRequest;
import com.degrace.demo_rest_api.dto.request.UtilisateurUpdateRequest;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.dto.response.UtilisateurResponse;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.DuplicateResourceException;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.mapper.UtilisateurMapper;
import com.degrace.demo_rest_api.repository.RoleRepository;
import com.degrace.demo_rest_api.repository.UtilisateurRepository;
import com.degrace.demo_rest_api.security.RoleName;
import com.degrace.demo_rest_api.security.SecurityUtils;
import com.degrace.demo_rest_api.security.UserPrincipal;
import com.degrace.demo_rest_api.specification.UtilisateurSpecifications;
import com.degrace.demo_rest_api.util.PageUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Service d'administration des utilisateurs.
 * <p>
 * Garde-fous de sécurité appliqués :
 * <ul>
 *   <li>un administrateur ne peut ni se désactiver, ni se retirer le rôle ADMIN, ni se supprimer ;</li>
 *   <li>il doit toujours rester au moins un administrateur actif ;</li>
 *   <li>la désactivation, la suppression ou la réinitialisation du mot de passe révoquent tous
 *       les jetons de rafraîchissement de l'utilisateur concerné ;</li>
 *   <li>le mot de passe n'est jamais renvoyé dans les réponses.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UtilisateurService {

    // Liste blanche des champs de tri autorisés
    private static final Map<String, String> CHAMPS_TRI = champsTri();

    // Dépendances du service
    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    /**
     * Construit la liste blanche ordonnée des champs de tri.
     */
    private static Map<String, String> champsTri() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("id", "id");
        champs.put("nom", "nom");
        champs.put("prenom", "prenom");
        champs.put("email", "email");
        champs.put("actif", "actif");
        champs.put("createdAt", "createdAt");
        champs.put("updatedAt", "updatedAt");
        return Collections.unmodifiableMap(champs);
    }

    /**
     * Liste paginée des utilisateurs avec recherche, filtre par rôle et par statut actif.
     */
    @Transactional(readOnly = true)
    public PageResponse<UtilisateurResponse> lister(UtilisateurFilter filtre, int page, int taille, List<String> tris) {
        Pageable pageable = PageUtils.construire(page, taille, tris, CHAMPS_TRI, "nom,asc");
        Page<Utilisateur> resultat = utilisateurRepository.findAll(UtilisateurSpecifications.avecFiltre(filtre), pageable);
        return PageResponse.depuis(resultat, UtilisateurMapper::toResponse);
    }

    /**
     * Retourne le détail d'un utilisateur (rôles et permissions inclus).
     */
    @Transactional(readOnly = true)
    public UtilisateurResponse obtenir(Long id) {
        Utilisateur utilisateur = utilisateurRepository.findByIdAvecDroits(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + id));
        return UtilisateurMapper.toResponse(utilisateur);
    }

    /**
     * Crée un nouvel utilisateur avec les rôles choisis par l'administrateur.
     */
    @Transactional
    public UtilisateurResponse creer(UtilisateurCreateRequest requete) {
        String email = requete.email().trim().toLowerCase(Locale.ROOT);
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email : " + email);
        }

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(requete.nom().trim());
        utilisateur.setPrenom(requete.prenom().trim());
        utilisateur.setEmail(email);
        utilisateur.setTelephone(requete.telephone() == null ? null : requete.telephone().trim());
        utilisateur.setMotDePasse(passwordEncoder.encode(requete.motDePasse()));
        // Actif par défaut si le champ est omis
        utilisateur.setActif(requete.actif() == null || requete.actif());
        utilisateur.setRoles(new HashSet<>(resoudreRoles(requete.roles())));

        Utilisateur sauvegarde = utilisateurRepository.saveAndFlush(utilisateur);
        log.info("Utilisateur créé par admin : id={}, email={}", sauvegarde.getId(), sauvegarde.getEmail());
        return UtilisateurMapper.toResponse(sauvegarde);
    }

    /**
     * Modifie un utilisateur existant en appliquant les garde-fous « dernier administrateur »
     * et « pas d'auto-désactivation ».
     */
    @Transactional
    public UtilisateurResponse modifier(Long id, UtilisateurUpdateRequest requete) {
        Utilisateur utilisateur = utilisateurRepository.findByIdAvecDroits(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + id));

        // Contrôle d'unicité de l'email en cas de changement
        String nouvelEmail = requete.email().trim().toLowerCase(Locale.ROOT);
        if (!utilisateur.getEmail().equalsIgnoreCase(nouvelEmail)
                && utilisateurRepository.existsByEmailIgnoreCase(nouvelEmail)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email : " + nouvelEmail);
        }

        Set<Role> nouveauxRoles = new HashSet<>(resoudreRoles(requete.roles()));
        boolean actifActuel = utilisateur.isActif();
        boolean administrateurActuel = estAdministrateur(utilisateur);
        boolean seraAdministrateur = nouveauxRoles.stream()
                .anyMatch(role -> RoleName.ADMIN.name().equals(role.getNom()));
        boolean seraActif = Boolean.TRUE.equals(requete.actif());

        // Garde-fous : un admin actif qui cesse de l'être (désactivation ou retrait du rôle ADMIN)
        if (actifActuel && administrateurActuel && !(seraActif && seraAdministrateur)) {
            UserPrincipal courant = SecurityUtils.utilisateurCourantObligatoire();
            if (courant.id().equals(id)) {
                throw new BusinessException(
                        "Vous ne pouvez pas désactiver votre propre compte ni vous retirer le rôle ADMIN.");
            }
            if (utilisateurRepository.compterActifsParRole(RoleName.ADMIN.name()) <= 1) {
                throw new BusinessException("Impossible : il doit rester au moins un administrateur actif.");
            }
        }

        utilisateur.setNom(requete.nom().trim());
        utilisateur.setPrenom(requete.prenom().trim());
        utilisateur.setEmail(nouvelEmail);
        utilisateur.setTelephone(requete.telephone() == null ? null : requete.telephone().trim());
        utilisateur.setRoles(nouveauxRoles);
        utilisateur.setActif(seraActif);

        Utilisateur sauvegarde = utilisateurRepository.saveAndFlush(utilisateur);
        // Conversion en DTO tant que la session JPA est ouverte (rôles et permissions chargés)
        UtilisateurResponse reponse = UtilisateurMapper.toResponse(sauvegarde);

        // Un compte désactivé ne doit plus pouvoir renouveler ses jetons
        if (!seraActif) {
            refreshTokenService.revoquerTous(id);
        }
        return reponse;
    }

    /**
     * Réinitialise le mot de passe d'un utilisateur (sans connaître l'ancien) et révoque ses sessions.
     */
    @Transactional
    public void reinitialiserMotDePasse(Long id, ReinitialisationMotDePasseRequest requete) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + id));
        utilisateur.setMotDePasse(passwordEncoder.encode(requete.nouveauMotDePasse()));
        utilisateurRepository.saveAndFlush(utilisateur);
        refreshTokenService.revoquerTous(id);
        log.info("Mot de passe réinitialisé par un administrateur pour l'utilisateur id={}", id);
    }

    /**
     * Supprime un utilisateur après application des garde-fous (pas d'auto-suppression,
     * conservation d'au moins un administrateur actif) et révocation de ses sessions.
     */
    @Transactional
    public void supprimer(Long id) {
        Utilisateur utilisateur = utilisateurRepository.findByIdAvecDroits(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + id));

        UserPrincipal courant = SecurityUtils.utilisateurCourantObligatoire();
        if (courant.id().equals(id)) {
            throw new BusinessException("Vous ne pouvez pas supprimer votre propre compte.");
        }
        if (utilisateur.isActif() && estAdministrateur(utilisateur)
                && utilisateurRepository.compterActifsParRole(RoleName.ADMIN.name()) <= 1) {
            throw new BusinessException("Impossible de supprimer le dernier administrateur actif.");
        }

        // Révocation des jetons puis suppression (les jetons sont aussi supprimés en cascade par la base)
        refreshTokenService.revoquerTous(id);
        utilisateurRepository.delete(utilisateur);
        utilisateurRepository.flush();
        log.info("Utilisateur supprimé : id={}", id);
    }

    // ============================ MÉTHODES INTERNES ============================

    /**
     * Vérifie que l'utilisateur possède le rôle ADMIN.
     */
    private boolean estAdministrateur(Utilisateur utilisateur) {
        return utilisateur.getRoles().stream()
                .anyMatch(role -> RoleName.ADMIN.name().equals(role.getNom()));
    }

    /**
     * Résout les noms de rôles fournis en entités Role, avec contrôle des noms inconnus.
     */
    private Set<Role> resoudreRoles(Set<String> nomsRoles) {
        Set<Role> roles = new HashSet<>();
        List<String> inconnus = new ArrayList<>();

        for (String nomBrut : nomsRoles) {
            if (nomBrut == null || nomBrut.isBlank()) {
                continue;
            }
            String nom = nomBrut.trim().toUpperCase(Locale.ROOT);
            Optional<Role> role = roleRepository.findByNom(nom);
            if (role.isPresent()) {
                roles.add(role.get());
            } else {
                inconnus.add(nom);
            }
        }

        if (!inconnus.isEmpty()) {
            throw new BusinessException("Rôle(s) inconnu(s) : " + String.join(", ", inconnus)
                    + ". Rôles valides : ADMIN, GESTIONNAIRE, LECTEUR.");
        }
        if (roles.isEmpty()) {
            throw new BusinessException("Au moins un rôle valide est requis.");
        }
        return roles;
    }
}
