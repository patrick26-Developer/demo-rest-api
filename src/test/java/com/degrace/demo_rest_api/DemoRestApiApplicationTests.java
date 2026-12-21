// Package racine : test de démarrage du contexte et de l'état du seed
package com.degrace.demo_rest_api;

import com.degrace.demo_rest_api.config.DataSeeder;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.Utilisateur;
import com.degrace.demo_rest_api.repository.ArticleRepository;
import com.degrace.demo_rest_api.repository.ClientRepository;
import com.degrace.demo_rest_api.repository.CommandeRepository;
import com.degrace.demo_rest_api.repository.PermissionRepository;
import com.degrace.demo_rest_api.repository.RoleRepository;
import com.degrace.demo_rest_api.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie que le contexte Spring Boot démarre sur le profil {@code test} (Flyway + Hibernate
 * {@code validate} + seed) et que le jeu de données de démonstration est complet, cohérent
 * et idempotent.
 */
class DemoRestApiApplicationTests extends AbstractIntegrationTest {

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private CommandeRepository commandeRepository;

    @Autowired
    private DataSeeder dataSeeder;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void contexte_demarre_et_seed_complet_est_present() {
        // Données de référence : 19 permissions, 3 rôles, 3 comptes
        assertThat(permissionRepository.count()).isEqualTo(19);
        assertThat(roleRepository.count()).isEqualTo(3);
        assertThat(utilisateurRepository.count()).isEqualTo(3);

        // Données de démonstration : 10 articles, 6 clients, 3 commandes
        assertThat(articleRepository.count()).isEqualTo(10);
        assertThat(clientRepository.count()).isEqualTo(6);
        assertThat(commandeRepository.count()).isEqualTo(3);
    }

    @Test
    void roles_ont_les_permissions_attendues() {
        Role admin = roleRepository.findByNom("ADMIN").orElseThrow();
        Role gestionnaire = roleRepository.findByNom("GESTIONNAIRE").orElseThrow();
        Role lecteur = roleRepository.findByNom("LECTEUR").orElseThrow();

        assertThat(admin.getPermissions()).hasSize(19);
        assertThat(gestionnaire.getPermissions()).hasSize(17)
                .noneMatch(p -> p.getCode().startsWith("UTILISATEUR_"));
        assertThat(lecteur.getPermissions()).hasSize(4)
                .extracting("code")
                .containsExactlyInAnyOrder("ARTICLE_READ", "CLIENT_READ", "COMMANDE_READ", "FICHIER_READ");
    }

    @Test
    void comptes_seed_ont_un_mot_de_passe_hache_en_bcrypt() {
        Utilisateur admin = utilisateurRepository.findByEmailAvecDroits(EMAIL_ADMIN).orElseThrow();
        assertThat(admin.getMotDePasse())
                .isNotEqualTo(MOT_DE_PASSE_ADMIN)
                .startsWith("$2");
        assertThat(passwordEncoder.matches(MOT_DE_PASSE_ADMIN, admin.getMotDePasse())).isTrue();
        assertThat(admin.isActif()).isTrue();

        Utilisateur gestionnaire = utilisateurRepository.findByEmailAvecDroits(EMAIL_GESTIONNAIRE).orElseThrow();
        assertThat(passwordEncoder.matches(MOT_DE_PASSE_GESTIONNAIRE, gestionnaire.getMotDePasse())).isTrue();

        Utilisateur lecteur = utilisateurRepository.findByEmailAvecDroits(EMAIL_LECTEUR).orElseThrow();
        assertThat(passwordEncoder.matches(MOT_DE_PASSE_LECTEUR, lecteur.getMotDePasse())).isTrue();
    }

    @Test
    void seed_est_idempotent_quand_on_le_rejoue() {
        // Un second passage ne doit créer ni rôle, ni compte, ni article, ni client, ni commande
        dataSeeder.run();

        assertThat(permissionRepository.count()).isEqualTo(19);
        assertThat(roleRepository.count()).isEqualTo(3);
        assertThat(utilisateurRepository.count()).isEqualTo(3);
        assertThat(articleRepository.count()).isEqualTo(10);
        assertThat(clientRepository.count()).isEqualTo(6);
        assertThat(commandeRepository.count()).isEqualTo(3);
    }
}
