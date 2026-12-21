// Package des repositories (accès aux données)
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Article;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Repository des articles.
 * <p>
 * Hérite de {@link JpaRepository} (CRUD, tri, pagination) et de {@link JpaSpecificationExecutor}
 * (requêtes dynamiques composables via l'API Criteria : recherche, filtres).
 */
public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    /**
     * Surcharge de findAll(Specification, Pageable) avec chargement anticipé de l'image.
     * Évite le problème N+1 (une requête par article) lors de la conversion en DTO.
     * L'EntityGraph s'applique à la requête principale, pas à la requête de comptage.
     */
    @Override
    @EntityGraph(attributePaths = {"image"})
    Page<Article> findAll(Specification<Article> specification, Pageable pageable);

    /**
     * Recherche un article par son libellé exact (insensible à la casse) : utilisé par le seed.
     */
    Optional<Article> findFirstByLibelleIgnoreCase(String libelle);

    /**
     * Indique si un fichier est utilisé comme image par un article (avant suppression d'un fichier).
     */
    boolean existsByImage_Id(Long imageId);

    /**
     * Charge un article avec son image en une seule requête.
     */
    @EntityGraph(attributePaths = {"image"})
    @Query("select a from Article a where a.id = :id")
    Optional<Article> findByIdAvecImage(@Param("id") Long id);
}
