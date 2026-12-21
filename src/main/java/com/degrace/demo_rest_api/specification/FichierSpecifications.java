// Package des Specifications JPA
package com.degrace.demo_rest_api.specification;

import com.degrace.demo_rest_api.dto.filter.FichierFilter;
import com.degrace.demo_rest_api.entities.Fichier;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Critères dynamiques de recherche des fichiers.
 */
public final class FichierSpecifications {

    // Classe utilitaire
    private FichierSpecifications() {
    }

    /**
     * Combine les critères du filtre fichiers : recherche sur le nom d'origine et type MIME.
     */
    public static Specification<Fichier> avecFiltre(FichierFilter filtre) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Recherche sur le nom d'origine du fichier
            if (SpecificationUtils.renseigne(filtre.getRecherche())) {
                predicates.add(SpecificationUtils.contientIgnoreCasse(cb, root.get("nomOriginal"), filtre.getRecherche()));
            }

            // Filtre sur le type MIME exact
            if (SpecificationUtils.renseigne(filtre.getTypeContenu())) {
                predicates.add(cb.equal(root.get("typeContenu"), filtre.getTypeContenu().trim().toLowerCase()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
