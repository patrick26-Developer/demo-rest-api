// Package des Specifications JPA
package com.degrace.demo_rest_api.specification;

import com.degrace.demo_rest_api.dto.filter.ArticleFilter;
import com.degrace.demo_rest_api.entities.Article;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Construction dynamique des critères de recherche/filtrage des articles.
 * <p>
 * Avantage des Specifications par rapport à de multiples méthodes de repository :
 * les critères sont optionnels, composables et testables, sans multiplier les combinaisons
 * de requêtes dérivées (findByLibelleAndCategorieAndPrixBetween...).
 */
public final class ArticleSpecifications {

    // Classe utilitaire
    private ArticleSpecifications() {
    }

    /**
     * Retourne une Specification combinant tous les critères renseignés du filtre avec un ET logique.
     */
    public static Specification<Article> avecFiltre(ArticleFilter filtre) {
        return (root, query, cb) -> {
            // Liste des prédicats à combiner
            List<Predicate> predicates = new ArrayList<>();

            // Recherche plein texte simple sur le libellé ou la description
            if (SpecificationUtils.renseigne(filtre.getRecherche())) {
                String recherche = filtre.getRecherche();
                predicates.add(cb.or(
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("libelle"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("description"), recherche)
                ));
            }

            // Filtre catégorie
            if (filtre.getCategorie() != null) {
                predicates.add(cb.equal(root.get("categorie"), filtre.getCategorie()));
            }

            // Borne inférieure de prix
            if (filtre.getPrixMin() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("prix"), filtre.getPrixMin()));
            }

            // Borne supérieure de prix
            if (filtre.getPrixMax() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("prix"), filtre.getPrixMax()));
            }

            // Borne inférieure de stock
            if (filtre.getStockMin() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("stock"), filtre.getStockMin()));
            }

            // Borne supérieure de stock
            if (filtre.getStockMax() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("stock"), filtre.getStockMax()));
            }

            // Filtre « en stock » : stock strictement supérieur à zéro
            if (Boolean.TRUE.equals(filtre.getEnStock())) {
                predicates.add(cb.greaterThan(root.get("stock"), 0));
            }

            // cb.and() avec un tableau vide retourne une conjonction toujours vraie
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
