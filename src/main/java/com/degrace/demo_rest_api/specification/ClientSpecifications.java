// Package des Specifications JPA
package com.degrace.demo_rest_api.specification;

import com.degrace.demo_rest_api.dto.filter.ClientFilter;
import com.degrace.demo_rest_api.entities.Client;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Critères dynamiques de recherche/filtrage des clients.
 */
public final class ClientSpecifications {

    // Classe utilitaire
    private ClientSpecifications() {
    }

    /**
     * Combine les critères du filtre clients : recherche multi-champs et statut VIP.
     */
    public static Specification<Client> avecFiltre(ClientFilter filtre) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Recherche sur nom, prénom, email, téléphone et adresse
            if (SpecificationUtils.renseigne(filtre.getRecherche())) {
                String recherche = filtre.getRecherche();
                predicates.add(cb.or(
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("nom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("prenom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("email"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("telephone"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("adresse"), recherche)
                ));
            }

            // Filtre VIP : true = VIP uniquement, false = non VIP uniquement
            if (filtre.getVip() != null) {
                predicates.add(cb.equal(root.get("vip"), filtre.getVip()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
