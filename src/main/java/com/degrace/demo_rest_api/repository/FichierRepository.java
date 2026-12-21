// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Fichier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

/**
 * Repository des métadonnées de fichiers.
 */
public interface FichierRepository extends JpaRepository<Fichier, Long>, JpaSpecificationExecutor<Fichier> {

    // Recherche par nom de stockage (UUID) : utile pour les contrôles d'intégrité
    Optional<Fichier> findByNomStocke(String nomStocke);
}
