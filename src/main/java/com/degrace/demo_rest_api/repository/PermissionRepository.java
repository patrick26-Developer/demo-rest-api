// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repository des permissions (table de référence).
 */
public interface PermissionRepository extends JpaRepository<Permission, Long> {

    // Recherche une permission par son code technique
    Optional<Permission> findByCode(String code);

    // Liste toutes les permissions triées par catégorie puis par code
    List<Permission> findAllByOrderByCategorieAscCodeAsc();
}
