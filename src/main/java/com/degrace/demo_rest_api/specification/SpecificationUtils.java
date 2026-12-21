// Package des Specifications JPA (requêtes dynamiques composables)
package com.degrace.demo_rest_api.specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

import java.util.Locale;

/**
 * Fonctions utilitaires partagées par toutes les Specifications.
 */
public final class SpecificationUtils {

    // Caractère d'échappement utilisé dans les motifs LIKE (échappe %, _ et \ saisis par l'utilisateur)
    public static final char CARACTERE_ECHAPPEMENT = '\\';

    // Classe utilitaire : constructeur privé
    private SpecificationUtils() {
    }

    /**
     * Indique si une chaîne est non nulle et non vide (après suppression des espaces).
     */
    public static boolean renseigne(String valeur) {
        return valeur != null && !valeur.isBlank();
    }

    /**
     * Construit un motif LIKE « contient » insensible à la casse tout en neutralisant
     * les jokers SQL saisis par l'utilisateur (% et _), pour éviter des recherches involontaires
     * ou des requêtes coûteuses.
     */
    public static String motifContient(String valeur) {
        String minuscules = valeur.trim().toLowerCase(Locale.ROOT);
        String echappee = minuscules
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + echappee + "%";
    }

    /**
     * Crée un prédicat « la colonne contient la valeur, sans tenir compte de la casse ».
     */
    public static Predicate contientIgnoreCasse(CriteriaBuilder cb, Expression<String> chemin, String valeur) {
        return cb.like(cb.lower(chemin), motifContient(valeur), CARACTERE_ECHAPPEMENT);
    }
}
