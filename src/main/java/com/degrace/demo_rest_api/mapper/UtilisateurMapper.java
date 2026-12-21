// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.response.RoleResponse;
import com.degrace.demo_rest_api.dto.response.UtilisateurResponse;
import com.degrace.demo_rest_api.entities.Permission;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;

import java.util.Comparator;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Conversion des utilisateurs en DTO de réponse (sans jamais inclure le mot de passe).
 */
public final class UtilisateurMapper {

    // Classe utilitaire
    private UtilisateurMapper() {
    }

    /**
     * Convertit un utilisateur en DTO avec ses rôles et la liste agrégée de ses permissions effectives.
     * Rôles et permissions doivent être chargés (findByEmailAvecDroits / findByIdAvecDroits).
     */
    public static UtilisateurResponse toResponse(Utilisateur utilisateur) {
        // Rôles triés par nom pour une réponse déterministe
        Set<RoleResponse> roles = utilisateur.getRoles().stream()
                .sorted(Comparator.comparing(Role::getNom))
                .map(RoleMapper::toResponse)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));

        // Union des permissions de tous les rôles (codes triés)
        Set<String> permissions = utilisateur.getRoles().stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(Permission::getCode)
                .collect(Collectors.toCollection(TreeSet::new));

        return new UtilisateurResponse(
                utilisateur.getId(),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.getEmail(),
                utilisateur.getTelephone(),
                utilisateur.isActif(),
                roles,
                permissions,
                utilisateur.getCreatedAt(),
                utilisateur.getUpdatedAt()
        );
    }
}
