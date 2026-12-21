// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Repository des rôles.
 */
public interface RoleRepository extends JpaRepository<Role, Long> {

    // Liste tous les rôles avec leurs permissions, triés par nom (table de référence courte)
    @EntityGraph(attributePaths = {"permissions"})
    @Query("select r from Role r order by r.nom")
    List<Role> findAllAvecPermissions();

    // Charge un rôle avec ses permissions par son nom technique
    @EntityGraph(attributePaths = {"permissions"})
    Optional<Role> findByNom(String nom);

    // Variante sans chargement des permissions (utilisée par le seed)
    Optional<Role> findByNomIgnoreCase(String nom);
}
