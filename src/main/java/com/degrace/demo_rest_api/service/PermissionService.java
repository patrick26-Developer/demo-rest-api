// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.response.PermissionResponse;
import com.degrace.demo_rest_api.mapper.PermissionMapper;
import com.degrace.demo_rest_api.repository.PermissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service de consultation du catalogue des permissions.
 */
@Service
@RequiredArgsConstructor
public class PermissionService {

    // Repository des permissions
    private final PermissionRepository permissionRepository;

    /**
     * Liste toutes les permissions triées par catégorie puis par code.
     */
    @Transactional(readOnly = true)
    public List<PermissionResponse> lister() {
        return permissionRepository.findAllByOrderByCategorieAscCodeAsc().stream()
                .map(PermissionMapper::toResponse)
                .toList();
    }
}
