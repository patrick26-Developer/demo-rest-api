// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Utilisateur;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Repository des utilisateurs.
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long>, JpaSpecificationExecutor<Utilisateur> {

    /**
     * Charge un utilisateur avec ses rôles et les permissions de chaque rôle en une seule requête.
     * Utilisé pour l'authentification et pour les réponses détaillées (profil, /moi).
     */
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select u from Utilisateur u where lower(u.email) = lower(:email)")
    Optional<Utilisateur> findByEmailAvecDroits(@Param("email") String email);

    /**
     * Charge un utilisateur par identifiant avec ses rôles et permissions.
     */
    @EntityGraph(attributePaths = {"roles", "roles.permissions"})
    @Query("select u from Utilisateur u where u.id = :id")
    Optional<Utilisateur> findByIdAvecDroits(@Param("id") Long id);

    // Recherche simple par email (sans chargement des rôles)
    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    // Vérifie l'unicité de l'email
    boolean existsByEmailIgnoreCase(String email);

    /**
     * Compte les utilisateurs actifs possédant un rôle donné.
     * Sert à garantir qu'il reste toujours au moins un administrateur actif.
     */
    @Query("select count(u) from Utilisateur u join u.roles r where r.nom = :nomRole and u.actif = true")
    long compterActifsParRole(@Param("nomRole") String nomRole);
}
