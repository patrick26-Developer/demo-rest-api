// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.response.RoleResponse;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.mapper.RoleMapper;
import com.degrace.demo_rest_api.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service de consultation des rôles (lecture seule : les rôles sont des données de référence
 * gérées par le seed et les évolutions de code).
 */
@Service
@RequiredArgsConstructor
public class RoleService {

    // Repository des rôles
    private final RoleRepository roleRepository;

    /**
     * Liste tous les rôles avec leurs permissions, triés par nom.
     */
    @Transactional(readOnly = true)
    public List<RoleResponse> lister() {
        return roleRepository.findAllAvecPermissions().stream()
                .map(RoleMapper::toResponse)
                .toList();
    }

    /**
     * Retourne le détail d'un rôle ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public RoleResponse obtenir(Long id) {
        return roleRepository.findById(id)
                .map(RoleMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Rôle introuvable : " + id));
    }
}
