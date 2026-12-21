// Package des Specifications JPA
package com.degrace.demo_rest_api.specification;

import com.degrace.demo_rest_api.dto.filter.UtilisateurFilter;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * Critères dynamiques de recherche/filtrage des utilisateurs.
 */
public final class UtilisateurSpecifications {

    // Classe utilitaire
    private UtilisateurSpecifications() {
    }

    /**
     * Combine les critères du filtre utilisateurs : recherche (nom, prénom, email),
     * rôle et statut actif.
     */
    public static Specification<Utilisateur> avecFiltre(UtilisateurFilter filtre) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Un utilisateur peut avoir plusieurs rôles : distinct évite les doublons si jointure
            if (SpecificationUtils.renseigne(filtre.getRole())) {
                query.distinct(true);
            }

            // Recherche sur nom, prénom et email
            if (SpecificationUtils.renseigne(filtre.getRecherche())) {
                String recherche = filtre.getRecherche();
                predicates.add(cb.or(
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("nom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("prenom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("email"), recherche)
                ));
            }

            // Filtre par nom de rôle (sans tenir compte de la casse)
            if (SpecificationUtils.renseigne(filtre.getRole())) {
                Join<Utilisateur, Role> roles = root.join("roles");
                predicates.add(cb.equal(cb.upper(roles.get("nom")), filtre.getRole().trim().toUpperCase()));
            }

            // Filtre actif / inactif
            if (filtre.getActif() != null) {
                predicates.add(cb.equal(root.get("actif"), filtre.getActif()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
