// Package sécurité
package com.degrace.demo_rest_api.security;

import com.degrace.demo_rest_api.entities.Permission;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Représentation de l'utilisateur authentifié dans Spring Security (principal).
 * <p>
 * Les autorités effectives sont la combinaison :
 * <ul>
 *   <li>des rôles préfixés {@code ROLE_} (ex. {@code ROLE_ADMIN}) pour {@code hasRole(...)} ;</li>
 *   <li>des codes de permissions bruts (ex. {@code ARTICLE_CREATE}) pour {@code hasAuthority(...)}.</li>
 * </ul>
 * Un {@code record} immuable évite toute altération du principal après authentification.
 */
public record UserPrincipal(
        Long id,
        String email,
        String motDePasse,
        String nom,
        String prenom,
        boolean actif,
        Set<String> roles,
        Set<String> permissions
) implements UserDetails {

    /**
     * Construit le principal à partir de l'entité JPA (rôles et permissions doivent être chargés).
     */
    public static UserPrincipal depuis(Utilisateur utilisateur) {
        // Noms des rôles (ex. "ADMIN", "LECTEUR")
        Set<String> nomsRoles = utilisateur.getRoles().stream()
                .map(Role::getNom)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        // Codes de toutes les permissions accordées via les rôles
        Set<String> codesPermissions = utilisateur.getRoles().stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(Permission::getCode)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return new UserPrincipal(
                utilisateur.getId(),
                utilisateur.getEmail(),
                utilisateur.getMotDePasse(),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.isActif(),
                Set.copyOf(nomsRoles),
                Set.copyOf(codesPermissions)
        );
    }

    /**
     * Autorités Spring Security : rôles ROLE_* + permissions fines.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<GrantedAuthority> autorites = new LinkedHashSet<>();
        roles.forEach(role -> autorites.add(new SimpleGrantedAuthority("ROLE_" + role)));
        permissions.forEach(permission -> autorites.add(new SimpleGrantedAuthority(permission)));
        return autorites;
    }

    @Override
    public String getPassword() {
        return motDePasse;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return actif;
    }

    // Comptes non expirés (pas de fonctionnalité d'expiration de compte à ce stade)
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    // Le verrouillage est géré par le champ "actif" désormais
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    // Les identifiants n'expirent pas (le mot de passe peut être changé par l'utilisateur)
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
}
