// Package sécurité
package com.degrace.demo_rest_api.security;

import com.degrace.demo_rest_api.repository.UtilisateurRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Charge un utilisateur (avec ses rôles et permissions) pour Spring Security.
 * Utilisé à la fois par l'authentification par mot de passe (login) et par le filtre JWT
 * à chaque requête authentifiée.
 */
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    // Repository des utilisateurs
    private final UtilisateurRepository utilisateurRepository;

    /**
     * Recherche l'utilisateur par email (insensible à la casse) et le convertit en principal.
     * L'EntityGraph de findByEmailAvecDroits charge rôles + permissions en une requête.
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return utilisateurRepository.findByEmailAvecDroits(email.trim().toLowerCase())
                .map(UserPrincipal::depuis)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur introuvable : " + email));
    }
}
