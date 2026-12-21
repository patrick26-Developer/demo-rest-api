// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

/**
 * Repository des clients : CRUD, pagination et requêtes dynamiques (Specifications).
 */
public interface ClientRepository extends JpaRepository<Client, Long>, JpaSpecificationExecutor<Client> {

    // Recherche un client par son email (insensible à la casse) : identifiant naturel
    Optional<Client> findByEmailIgnoreCase(String email);

    // Vérifie l'unicité d'un email avant création ou modification
    boolean existsByEmailIgnoreCase(String email);
}
