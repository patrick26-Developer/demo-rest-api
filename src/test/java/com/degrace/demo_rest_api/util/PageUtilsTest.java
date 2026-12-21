// Package des utilitaires applicatifs (tests unitaires)
package com.degrace.demo_rest_api.util;

import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.InvalidSortException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests unitaires de {@link PageUtils} : aucune base de données ni contexte Spring n'est nécessaire.
 * Couvre notamment la reconstitution des tris éclatés par Spring MVC ({@code sort=prix,desc}
 * arrive sous la forme {@code ["prix", "desc"]} quand le contrôleur déclare {@code List<String> sort}).
 */
class PageUtilsTest {

    // Liste blanche de test : nom d'API → attribut JPA (identique ici pour la lisibilité)
    private static final Map<String, String> CHAMPS = Map.of(
            "id", "id",
            "libelle", "libelle",
            "prix", "prix",
            "stock", "stock"
    );

    // Extrait les ordres de tri sous une forme lisible : ["prix,desc", "libelle,asc"]
    private static List<String> ordres(Pageable pageable) {
        return pageable.getSort().stream()
                .map(o -> o.getProperty() + "," + o.getDirection().name().toLowerCase())
                .toList();
    }

    @Test
    void tri_par_defaut_applique_si_aucun_tri() {
        Pageable attendu = null;

        Pageable sansTri = PageUtils.construire(0, 10, null, CHAMPS, "libelle,asc");
        assertThat(sansTri.getPageNumber()).isZero();
        assertThat(sansTri.getPageSize()).isEqualTo(10);
        assertThat(ordres(sansTri)).containsExactly("libelle,asc");

        Pageable listeVide = PageUtils.construire(2, 25, List.of(), CHAMPS, "libelle,asc");
        assertThat(listeVide.getPageNumber()).isEqualTo(2);
        assertThat(listeVide.getPageSize()).isEqualTo(25);
        assertThat(ordres(listeVide)).containsExactly("libelle,asc");

        Pageable blancs = PageUtils.construire(0, 5, List.of(" ", ""), CHAMPS, "stock,desc");
        assertThat(ordres(blancs)).containsExactly("stock,desc");
        assertThat(attendu).isNull();
    }

    @Test
    void tri_simple_eclate_par_spring_mvc_est_reconstitue() {
        // Cas réel : GET /api/v1/articles?sort=prix,desc
        // Spring MVC lie ce paramètre en List<String> = ["prix", "desc"]
        Pageable pageable = PageUtils.construire(0, 3, List.of("prix", "desc"), CHAMPS, "libelle,asc");

        assertThat(ordres(pageable)).containsExactly("prix,desc");
    }

    @Test
    void tri_multiple_eclate_par_spring_mvc_est_reconstitue() {
        // Cas réel : GET /api/v1/articles?sort=categorie,asc&sort=prix,desc
        // Spring MVC lie les deux paramètres en une seule liste : ["categorie", "asc", "prix", "desc"]
        Pageable pageable = PageUtils.construire(0, 10,
                List.of("prix", "desc", "libelle", "asc"), CHAMPS, "id,asc");

        assertThat(ordres(pageable)).containsExactly("prix,desc", "libelle,asc");
    }

    @Test
    void tri_deja_groupe_champ_seul_et_casse_sont_acceptes() {
        // Valeurs déjà groupées (appel direct au service) : inchangées
        Pageable groupe = PageUtils.construire(0, 10, List.of("prix,desc", "libelle"), CHAMPS, "id,asc");
        assertThat(ordres(groupe)).containsExactly("prix,desc", "libelle,asc");

        // Direction en majuscules et espaces autour des valeurs
        Pageable casse = PageUtils.construire(0, 10, List.of(" prix ", " DESC "), CHAMPS, "id,asc");
        assertThat(ordres(casse)).containsExactly("prix,desc");

        // Un champ isolé sans direction utilise la direction par défaut (asc)
        Pageable champSeul = PageUtils.construire(0, 10, List.of("stock"), CHAMPS, "id,asc");
        assertThat(ordres(champSeul)).containsExactly("stock,asc");
    }

    @Test
    void champ_de_tri_non_autorise_refuse() {
        assertThatThrownBy(() -> PageUtils.construire(0, 10, List.of("inconnu,asc"), CHAMPS, "id,asc"))
                .isInstanceOf(InvalidSortException.class)
                .hasMessageContaining("Champ de tri non autorisé")
                .hasMessageContaining("inconnu");

        // Un champ inconnu sans direction est également refusé
        assertThatThrownBy(() -> PageUtils.construire(0, 10, List.of("inconnu"), CHAMPS, "id,asc"))
                .isInstanceOf(InvalidSortException.class)
                .hasMessageContaining("Champ de tri non autorisé");
    }

    @Test
    void direction_ou_format_de_tri_invalide_refuse() {
        assertThatThrownBy(() -> PageUtils.construire(0, 10, List.of("prix,descendant"), CHAMPS, "id,asc"))
                .isInstanceOf(InvalidSortException.class)
                .hasMessageContaining("Direction de tri invalide");

        assertThatThrownBy(() -> PageUtils.construire(0, 10, List.of("prix,asc,extra"), CHAMPS, "id,asc"))
                .isInstanceOf(InvalidSortException.class)
                .hasMessageContaining("Format de tri invalide");

        // Un jeton de direction invalide reste un champ inconnu (refusé lui aussi)
        assertThatThrownBy(() -> PageUtils.construire(0, 10, List.of("prix", "descendant"), CHAMPS, "id,asc"))
                .isInstanceOf(InvalidSortException.class);
    }

    @Test
    void pagination_invalide_refusee() {
        assertThatThrownBy(() -> PageUtils.construire(-1, 10, null, CHAMPS, "id,asc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("numéro de page");

        assertThatThrownBy(() -> PageUtils.construire(0, 0, null, CHAMPS, "id,asc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("taille de page");

        assertThatThrownBy(() -> PageUtils.construire(0, PageUtils.TAILLE_MAX + 1, null, CHAMPS, "id,asc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("taille de page");
    }

    @Test
    void bornes_de_taille_de_page_acceptees() {
        assertThat(PageUtils.construire(0, 1, null, CHAMPS, "id,asc").getPageSize()).isEqualTo(1);
        assertThat(PageUtils.construire(0, PageUtils.TAILLE_MAX, null, CHAMPS, "id,asc").getPageSize())
                .isEqualTo(PageUtils.TAILLE_MAX);
        assertThat(PageUtils.TAILLE_MAX).isEqualTo(100);
    }
}
