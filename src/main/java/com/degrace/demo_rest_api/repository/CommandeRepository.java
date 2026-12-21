// Package des repositories
package com.degrace.demo_rest_api.repository;

import com.degrace.demo_rest_api.entities.Commande;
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
 * Repository des commandes : CRUD, recherche/filtre dynamique et chargements optimisés.
 */
public interface CommandeRepository extends JpaRepository<Commande, Long>, JpaSpecificationExecutor<Commande> {

    /**
     * Liste paginée avec chargement anticipé du client (évite le N+1 sur les résumés de commande).
     * Les lignes ne sont volontairement pas chargées ici : la liste reste légère et la pagination
     * SQL reste fiable (pas de jointure sur une collection avec LIMIT/OFFSET).
     */
    @Override
    @EntityGraph(attributePaths = {"client"})
    Page<Commande> findAll(Specification<Commande> specification, Pageable pageable);

    /**
     * Charge une commande complète (client + lignes + articles des lignes) pour le détail.
     */
    @EntityGraph(attributePaths = {"client", "lignes", "lignes.article"})
    @Query("select c from Commande c where c.id = :id")
    Optional<Commande> findDetailleeParId(@Param("id") Long id);

    // Vérifie si un client possède au moins une commande (empêche sa suppression)
    boolean existsByClient_Id(Long clientId);

    // Vérifie si un article est utilisé dans au moins une ligne de commande (empêche sa suppression)
    boolean existsByLignes_Article_Id(Long articleId);

    // Recherche une commande par sa référence unique (utilisé par le seed)
    Optional<Commande> findByReference(String reference);
}
