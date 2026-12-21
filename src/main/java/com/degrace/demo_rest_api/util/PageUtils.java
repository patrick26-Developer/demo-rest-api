// Package des utilitaires applicatifs
package com.degrace.demo_rest_api.util;

import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.InvalidSortException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Construction sécurisée et centralisée du {@link Pageable} à partir des paramètres HTTP.
 * <p>
 * Règles appliquées :
 * <ul>
 *   <li>numéro de page ≥ 0 et taille comprise entre 1 et {@value #TAILLE_MAX} ;</li>
 *   <li>tri uniquement sur une liste blanche de champs (correspondance nom d'API → attribut JPA) ;</li>
 *   <li>direction limitée à {@code asc} ou {@code desc} (insensible à la casse) ;</li>
 *   <li>tri multiple supporté : {@code sort=prix,asc&sort=libelle,desc} ;</li>
 *   <li>tri par défaut appliqué si aucun paramètre {@code sort} n'est fourni.</li>
 * </ul>
 * Point d'attention Spring MVC : quand un contrôleur déclare {@code List<String> sort},
 * Spring éclate chaque valeur contenant une virgule en plusieurs éléments
 * ({@code sort=prix,desc} arrive sous la forme {@code ["prix", "desc"]}). La méthode
 * {@link #normaliserTris(List)} reconstitue donc les paires « champ,direction » avant
 * validation, tout en acceptant aussi les valeurs déjà groupées (appels directs aux services).
 * <p>
 * Sans liste blanche, un champ inconnu provoquerait une erreur Hibernate 500 et pourrait
 * exposer la structure interne du modèle de données.
 */
public final class PageUtils {

    // Taille maximale d'une page : protège le serveur et la base contre les requêtes abusives
    public static final int TAILLE_MAX = 100;

    // Classe utilitaire
    private PageUtils() {
    }

    /**
     * Construit un Pageable validé.
     *
     * @param page             numéro de page demandé (0-based)
     * @param taille           taille de page demandée
     * @param tris             paramètres de tri bruts (ex. ["prix,asc", "libelle,desc"])
     * @param champsAutorises  correspondance nom de champ API → nom d'attribut d'entité JPA
     * @param triParDefaut     tri appliqué par défaut (ex. "libelle,asc")
     * @return un Pageable prêt à être utilisé par Spring Data
     */
    public static Pageable construire(int page, int taille, List<String> tris,
                                      Map<String, String> champsAutorises, String triParDefaut) {
        // Validation de la pagination
        if (page < 0) {
            throw new BusinessException("Le numéro de page doit être supérieur ou égal à 0.");
        }
        if (taille < 1 || taille > TAILLE_MAX) {
            throw new BusinessException("La taille de page doit être comprise entre 1 et " + TAILLE_MAX + ".");
        }

        // Reconstruction des paires champ,direction puis application du tri par défaut
        List<String> trisEffectifs = normaliserTris(tris);
        if (trisEffectifs.isEmpty()) {
            trisEffectifs.add(triParDefaut);
        }

        // Construction des ordres de tri validés
        List<Sort.Order> ordres = new ArrayList<>();
        for (String tri : trisEffectifs) {
            String[] morceaux = tri.split(",");
            if (morceaux.length > 2) {
                throw new InvalidSortException(
                        "Format de tri invalide : '" + tri + "'. Format attendu : champ,direction (ex. prix,asc).");
            }

            // Validation du champ via la liste blanche
            String champApi = morceaux[0].trim();
            String attributEntite = champsAutorises.get(champApi);
            if (attributEntite == null) {
                throw new InvalidSortException(
                        "Champ de tri non autorisé : '" + champApi + "'. Champs autorisés : "
                                + String.join(", ", champsAutorises.keySet()) + ".");
            }

            // Validation de la direction (asc par défaut)
            Sort.Direction direction = Sort.Direction.ASC;
            if (morceaux.length == 2) {
                try {
                    direction = Sort.Direction.fromString(morceaux[1].trim());
                } catch (IllegalArgumentException ex) {
                    throw new InvalidSortException(
                            "Direction de tri invalide : '" + morceaux[1].trim() + "'. Utilisez 'asc' ou 'desc'.");
                }
            }
            ordres.add(new Sort.Order(direction, attributEntite));
        }

        return PageRequest.of(page, taille, Sort.by(ordres));
    }

    /**
     * Reconstitue des valeurs de tri cohérentes à partir des éléments reçus.
     * <p>
     * Spring MVC découpe {@code sort=prix,desc} en {@code ["prix", "desc"]} lorsqu'il lie
     * le paramètre à une {@code List<String>}. Si un élément sans virgule est immédiatement
     * suivi d'un élément qui est une direction ({@code asc} ou {@code desc}), les deux sont
     * recollés en {@code "prix,desc"}. Un élément isolé reste un tri sur un champ avec la
     * direction par défaut ({@code asc}).
     *
     * @param tris valeurs brutes reçues du contrôleur (ou d'un appel direct)
     * @return liste nettoyée de valeurs « champ » ou « champ,direction »
     */
    private static List<String> normaliserTris(List<String> tris) {
        List<String> resultat = new ArrayList<>();
        if (tris == null) {
            return resultat;
        }
        for (int i = 0; i < tris.size(); i++) {
            String courant = tris.get(i);
            if (courant == null || courant.isBlank()) {
                continue;
            }
            courant = courant.trim();

            // Valeur déjà complète (ex. "prix,desc") : rien à reconstituer
            if (courant.contains(",")) {
                resultat.add(courant);
                continue;
            }

            // Valeur éclatée par Spring : le jeton suivant est-il une direction ?
            String suivant = (i + 1 < tris.size()) ? tris.get(i + 1) : null;
            if (suivant != null && estDirection(suivant.trim())) {
                resultat.add(courant + "," + suivant.trim());
                i++;
            } else {
                resultat.add(courant);
            }
        }
        return resultat;
    }

    // Indique si une valeur textuelle correspond à une direction de tri acceptée
    private static boolean estDirection(String valeur) {
        return "asc".equalsIgnoreCase(valeur) || "desc".equalsIgnoreCase(valeur);
    }
}
