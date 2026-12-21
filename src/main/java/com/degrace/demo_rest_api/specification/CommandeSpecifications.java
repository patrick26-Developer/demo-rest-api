// Package des Specifications JPA
package com.degrace.demo_rest_api.specification;

import com.degrace.demo_rest_api.dto.filter.CommandeFilter;
import com.degrace.demo_rest_api.entities.Client;
import com.degrace.demo_rest_api.entities.Commande;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Critères dynamiques de recherche/filtrage des commandes.
 */
public final class CommandeSpecifications {

    // Classe utilitaire
    private CommandeSpecifications() {
    }

    /**
     * Combine les critères du filtre commandes : recherche (référence + client),
     * statut, client et période (dates incluses).
     */
    public static Specification<Commande> avecFiltre(CommandeFilter filtre) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Recherche sur la référence ou l'identité du client
            if (SpecificationUtils.renseigne(filtre.getRecherche())) {
                String recherche = filtre.getRecherche();
                // Jointure interne vers le client (relation obligatoire) pour chercher son nom/prénom/email
                Join<Commande, Client> client = root.join("client");
                predicates.add(cb.or(
                        SpecificationUtils.contientIgnoreCasse(cb, root.get("reference"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, client.get("nom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, client.get("prenom"), recherche),
                        SpecificationUtils.contientIgnoreCasse(cb, client.get("email"), recherche)
                ));
            }

            // Filtre statut
            if (filtre.getStatut() != null) {
                predicates.add(cb.equal(root.get("statut"), filtre.getStatut()));
            }

            // Filtre client (accès à l'identifiant sans jointure supplémentaire)
            if (filtre.getClientId() != null) {
                predicates.add(cb.equal(root.get("client").get("id"), filtre.getClientId()));
            }

            // Borne de début : dateDebut à 00:00:00 UTC (incluse)
            if (filtre.getDateDebut() != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("dateCommande"),
                        filtre.getDateDebut().atStartOfDay(ZoneOffset.UTC).toInstant()
                ));
            }

            // Borne de fin : strictement avant le lendemain 00:00:00 UTC (inclut toute la journée)
            if (filtre.getDateFin() != null) {
                predicates.add(cb.lessThan(
                        root.get("dateCommande"),
                        filtre.getDateFin().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
