// Package de configuration
package com.degrace.demo_rest_api.config;

import com.degrace.demo_rest_api.dto.request.CommandeRequest;
import com.degrace.demo_rest_api.dto.request.LigneCommandeRequest;
import com.degrace.demo_rest_api.dto.response.CommandeResponse;
import com.degrace.demo_rest_api.entities.Article;
import com.degrace.demo_rest_api.entities.CategorieArticle;
import com.degrace.demo_rest_api.entities.Client;
import com.degrace.demo_rest_api.entities.Permission;
import com.degrace.demo_rest_api.entities.Role;
import com.degrace.demo_rest_api.entities.StatutCommande;
import com.degrace.demo_rest_api.entities.Utilisateur;
import com.degrace.demo_rest_api.repository.ArticleRepository;
import com.degrace.demo_rest_api.repository.ClientRepository;
import com.degrace.demo_rest_api.repository.CommandeRepository;
import com.degrace.demo_rest_api.repository.PermissionRepository;
import com.degrace.demo_rest_api.repository.RoleRepository;
import com.degrace.demo_rest_api.repository.UtilisateurRepository;
import com.degrace.demo_rest_api.security.PermissionCode;
import com.degrace.demo_rest_api.security.RoleName;
import com.degrace.demo_rest_api.service.CommandeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Initialise le jeu de données de démonstration au démarrage de l'application.
 * <p>
 * Principes retenus :
 * <ul>
 *   <li><strong>conditionnel</strong> : actif uniquement si {@code app.seed.enabled=true}
 *       (jamais en production, voir application-prod.properties) ;</li>
 *   <li><strong>transactionnel</strong> : tout le seed s'exécute dans une seule transaction
 *       (en cas d'échec, aucune donnée partielle n'est laissée en base) ;</li>
 *   <li><strong>idempotent</strong> : chaque élément est créé seulement s'il est absent, et les
 *       données historiques existantes (articles, clients) sont enrichies sans être écrasées ;</li>
 *   <li><strong>cohérent avec le code</strong> : permissions issues de {@link PermissionCode},
 *       rôles issus de {@link RoleName}, commandes créées via le service métier
 *       {@link CommandeService} (qui applique les règles de stock, prix et référence).</li>
 * </ul>
 * Les mots de passe des comptes de démonstration ne sont jamais journalisés ; ils sont
 * documentés dans {@code docs/seed-et-configuration.md} (usage développement uniquement).
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    // ============================ DONNÉES DE RÉFÉRENCE ============================

    // Articles de démonstration : libellé, description, poids (kg), prix, stock initial, catégorie
    private static final List<ArticleSeed> ARTICLES = List.of(
            new ArticleSeed("Stylo", "Stylo à bille bleu", 0.02, "500", 200, CategorieArticle.PAPETERIE),
            new ArticleSeed("Stylo rouge", "Stylo à bille rouge", 0.02, "500", 150, CategorieArticle.PAPETERIE),
            new ArticleSeed("Cahier 200p", "Cahier 200 pages", 0.40, "1500", 80, CategorieArticle.PAPETERIE),
            new ArticleSeed("Cahier 100p", "Cahier 100 pages", 0.25, "800", 120, CategorieArticle.PAPETERIE),
            new ArticleSeed("Sac à dos", "Sac scolaire 20 litres", 0.80, "12000", 25, CategorieArticle.FOURNITURES),
            new ArticleSeed("Règle 30 cm", "Règle plastique 30 cm", 0.05, "300", 60, CategorieArticle.FOURNITURES),
            new ArticleSeed("Gomme", "Gomme blanche", 0.01, "250", 300, CategorieArticle.PAPETERIE),
            new ArticleSeed("Calculatrice", "Calculatrice scientifique", 0.15, "8500", 15, CategorieArticle.INFORMATIQUE),
            new ArticleSeed("Classeur", "Classeur à levier A4", 0.35, "2000", 40, CategorieArticle.PAPETERIE),
            new ArticleSeed("Trousse", "Trousse en tissu", 0.10, "3500", 35, CategorieArticle.FOURNITURES)
    );

    // Clients de démonstration : nom, prénom, adresse, téléphone, VIP
    // L'email est dérivé de façon déterministe : nom.prenom@example.cg (en minuscules).
    private static final List<ClientSeed> CLIENTS = List.of(
            new ClientSeed("Makosso", "Jean", "Poto-Poto, Brazzaville", "+242 06 512 34 01", false),
            new ClientSeed("Ngoma", "Marie", "Bacongo, Brazzaville", "+242 06 512 34 02", false),
            new ClientSeed("Okemba", "Paul", "Talangaï, Brazzaville", "+242 06 512 34 03", false),
            new ClientSeed("Mouanda", "Sophie", "Moungali, Brazzaville", "+242 06 512 34 04", true),
            new ClientSeed("Nzaba", "Gilbert", "Ouenzé, Brazzaville", "+242 06 512 34 05", false),
            new ClientSeed("Tsiba", "Clarisse", "Makélékélé, Brazzaville", "+242 06 512 34 06", true)
    );

    // Comptes de démonstration : email, nom, prénom, mot de passe en clair (haché avant stockage), rôles
    private static final String EMAIL_ADMIN = "admin@degrace.dev";
    private static final String EMAIL_GESTIONNAIRE = "gestionnaire@degrace.dev";
    private static final String EMAIL_LECTEUR = "lecteur@degrace.dev";

    // Repositories et services utilisés par le seed
    private final PermissionRepository permissionRepository;
    private final RoleRepository roleRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ArticleRepository articleRepository;
    private final ClientRepository clientRepository;
    private final CommandeRepository commandeRepository;
    private final CommandeService commandeService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Point d'entrée exécuté par Spring Boot juste après le démarrage du contexte.
     */
    @Override
    @Transactional
    public void run(String... args) {
        log.info("Seed : vérification des données de démonstration");
        Map<PermissionCode, Permission> permissions = initialiserPermissions();
        Map<RoleName, Role> roles = initialiserRoles(permissions);
        initialiserUtilisateurs(roles);
        initialiserArticles();
        initialiserClients();
        initialiserCommandes();
        log.info("Seed : vérification terminée");
    }

    // ============================ PERMISSIONS ============================

    /**
     * Crée les permissions manquantes à partir du catalogue {@link PermissionCode}
     * et synchronise leur description/catégorie si le catalogue a évolué.
     */
    private Map<PermissionCode, Permission> initialiserPermissions() {
        Map<PermissionCode, Permission> resultat = new EnumMap<>(PermissionCode.class);
        int crees = 0;

        for (PermissionCode code : PermissionCode.values()) {
            Optional<Permission> existante = permissionRepository.findByCode(code.getCode());
            Permission permission;
            if (existante.isPresent()) {
                permission = existante.get();
                // Mise à jour de la documentation intégrée si elle a changé dans le code
                if (!Objects.equals(permission.getDescription(), code.getDescription())) {
                    permission.setDescription(code.getDescription());
                }
                if (!Objects.equals(permission.getCategorie(), code.getCategorie())) {
                    permission.setCategorie(code.getCategorie());
                }
            } else {
                permission = permissionRepository.save(
                        new Permission(code.getCode(), code.getDescription(), code.getCategorie()));
                crees++;
            }
            resultat.put(code, permission);
        }

        log.info("Seed : permissions prêtes ({} créée(s), {} au total)", crees, resultat.size());
        return resultat;
    }

    // ============================ RÔLES ============================

    /**
     * Crée les rôles manquants à partir de {@link RoleName} et complète leurs permissions.
     * Les permissions déjà accordées à un rôle ne sont jamais retirées (pas de régression silencieuse).
     */
    private Map<RoleName, Role> initialiserRoles(Map<PermissionCode, Permission> permissions) {
        Map<RoleName, Role> resultat = new EnumMap<>(RoleName.class);

        for (RoleName roleName : RoleName.values()) {
            Optional<Role> existant = roleRepository.findByNom(roleName.name());
            Role role;
            if (existant.isPresent()) {
                role = existant.get();
                if (role.getDescription() == null || role.getDescription().isBlank()) {
                    role.setDescription(roleName.getDescription());
                }
            } else {
                role = new Role();
                role.setNom(roleName.name());
                role.setDescription(roleName.getDescription());
                role = roleRepository.save(role);
                log.info("Seed : rôle {} créé", roleName.name());
            }

            // Ajout des permissions manquantes définies dans le catalogue RoleName
            for (PermissionCode code : roleName.getPermissions()) {
                Permission permission = permissions.get(code);
                if (permission != null && role.getPermissions().add(permission)) {
                    log.debug("Seed : permission {} rattachée au rôle {}", code.getCode(), roleName.name());
                }
            }
            resultat.put(roleName, role);
        }

        log.info("Seed : rôles prêts ({} rôles)", resultat.size());
        return resultat;
    }

    // ============================ UTILISATEURS ============================

    /**
     * Crée les comptes de démonstration s'ils sont absents. Un compte existant n'est jamais
     * réinitialisé (son mot de passe et son statut sont conservés) ; seul un rôle manquant
     * est rajouté.
     */
    private void initialiserUtilisateurs(Map<RoleName, Role> roles) {
        int crees = 0;
        crees += creerUtilisateurSiAbsent(EMAIL_ADMIN, "Démo", "Admin", "Admin@123!",
                Set.of(roles.get(RoleName.ADMIN))) ? 1 : 0;
        crees += creerUtilisateurSiAbsent(EMAIL_GESTIONNAIRE, "Démo", "Gestionnaire", "Gestion@123!",
                Set.of(roles.get(RoleName.GESTIONNAIRE))) ? 1 : 0;
        crees += creerUtilisateurSiAbsent(EMAIL_LECTEUR, "Démo", "Lecteur", "Lecteur@123!",
                Set.of(roles.get(RoleName.LECTEUR))) ? 1 : 0;

        if (crees > 0) {
            log.info("Seed : {} compte(s) de démonstration créé(s) (admin@degrace.dev, gestionnaire@degrace.dev, "
                    + "lecteur@degrace.dev) - mots de passe par défaut documentés dans docs/seed-et-configuration.md",
                    crees);
        } else {
            log.info("Seed : comptes de démonstration déjà présents");
        }
    }

    /**
     * Crée un utilisateur avec son mot de passe haché BCrypt s'il n'existe pas déjà.
     *
     * @return {@code true} si le compte a été créé, {@code false} s'il existait déjà
     */
    private boolean creerUtilisateurSiAbsent(String email, String nom, String prenom,
                                             String motDePasseEnClair, Set<Role> rolesAttribues) {
        Optional<Utilisateur> existant = utilisateurRepository.findByEmailAvecDroits(email);
        if (existant.isPresent()) {
            // Le compte existe : on s'assure simplement que ses rôles sont bien rattachés
            Utilisateur utilisateur = existant.get();
            if (utilisateur.getRoles().addAll(rolesAttribues)) {
                log.info("Seed : rôle(s) manquant(s) rattaché(s) au compte {}", email);
            }
            return false;
        }

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setEmail(email);
        utilisateur.setNom(nom);
        utilisateur.setPrenom(prenom);
        // Le mot de passe n'est jamais stocké en clair : hachage BCrypt avec sel aléatoire
        utilisateur.setMotDePasse(passwordEncoder.encode(motDePasseEnClair));
        utilisateur.setActif(true);
        utilisateur.setRoles(new HashSet<>(rolesAttribues));
        utilisateurRepository.save(utilisateur);
        return true;
    }

    // ============================ ARTICLES ============================

    /**
     * Crée les articles de démonstration manquants et enrichit les articles historiques :
     * un article existant encore classé {@code AUTRE} (donc jamais enrichi) reçoit sa catégorie,
     * sa description si elle manque et un stock initial. Une fois enrichi, il n'est plus modifié,
     * ce qui rend le seed sûr à chaque redémarrage (le stock réel n'est jamais réinitialisé).
     */
    private void initialiserArticles() {
        int crees = 0;
        int enrichis = 0;

        for (ArticleSeed seed : ARTICLES) {
            Optional<Article> existant = articleRepository.findFirstByLibelleIgnoreCase(seed.libelle());
            if (existant.isEmpty()) {
                Article article = new Article();
                article.setLibelle(seed.libelle());
                article.setDescription(seed.description());
                article.setPoids(seed.poids());
                article.setPrix(new BigDecimal(seed.prix()));
                article.setStock(seed.stock());
                article.setCategorie(seed.categorie());
                articleRepository.save(article);
                crees++;
                continue;
            }

            Article article = existant.get();
            boolean modifie = false;

            // Enrichissement unique des articles historiques (catégorie par défaut = AUTRE)
            if (article.getCategorie() == null || article.getCategorie() == CategorieArticle.AUTRE) {
                article.setCategorie(seed.categorie());
                if (article.getStock() == null || article.getStock() == 0) {
                    article.setStock(seed.stock());
                }
                modifie = true;
            }
            if (article.getDescription() == null || article.getDescription().isBlank()) {
                article.setDescription(seed.description());
                modifie = true;
            }
            // Poids ou prix nuls (ne devraient plus arriver après la migration V1) : complète par sécurité
            if (article.getPoids() <= 0) {
                article.setPoids(seed.poids());
                modifie = true;
            }
            if (modifie) {
                enrichis++;
            }
        }

        log.info("Seed : articles prêts ({} créé(s), {} enrichi(s), {} au total)",
                crees, enrichis, articleRepository.count());
    }

    // ============================ CLIENTS ============================

    /**
     * Crée les clients de démonstration manquants et enrichit les clients historiques
     * (téléphone et statut VIP) uniquement s'ils n'ont pas encore de téléphone.
     * L'email est la clé d'identification : nom.prenom@example.cg en minuscules,
     * identique à l'email généré par la migration V1 pour les clients existants.
     */
    private void initialiserClients() {
        int crees = 0;
        int enrichis = 0;

        for (ClientSeed seed : CLIENTS) {
            String email = emailClient(seed.nom(), seed.prenom());
            Optional<Client> existant = clientRepository.findByEmailIgnoreCase(email);

            if (existant.isEmpty()) {
                Client client = new Client();
                client.setNom(seed.nom());
                client.setPrenom(seed.prenom());
                client.setEmail(email);
                client.setTelephone(seed.telephone());
                client.setAdresse(seed.adresse());
                client.setVip(seed.vip());
                clientRepository.save(client);
                crees++;
                continue;
            }

            Client client = existant.get();
            boolean modifie = false;
            if (client.getTelephone() == null || client.getTelephone().isBlank()) {
                client.setTelephone(seed.telephone());
                client.setVip(seed.vip());
                modifie = true;
            }
            if (client.getAdresse() == null || client.getAdresse().isBlank()) {
                client.setAdresse(seed.adresse());
                modifie = true;
            }
            if (modifie) {
                enrichis++;
            }
        }

        log.info("Seed : clients prêts ({} créé(s), {} enrichi(s), {} au total)",
                crees, enrichis, clientRepository.count());
    }

    // ============================ COMMANDES ============================

    /**
     * Crée trois commandes de démonstration (avec des statuts différents) uniquement si la table
     * des commandes est vide. La création passe par {@link CommandeService} : le stock est contrôlé
     * et décrémenté, les prix unitaires historisés, le montant calculé et la référence générée
     * au format {@code CMD-AAAA-NNNNNN}.
     */
    private void initialiserCommandes() {
        if (commandeRepository.count() > 0) {
            log.info("Seed : commandes déjà présentes ({}), aucune création", commandeRepository.count());
            return;
        }

        // Clients et articles nécessaires (créés ou enrichis juste avant dans la même transaction)
        Long idJean = clientIdParEmail("makosso.jean@example.cg");
        Long idMarie = clientIdParEmail("ngoma.marie@example.cg");
        Long idSophie = clientIdParEmail("mouanda.sophie@example.cg");

        Long idStylo = articleIdParLibelle("Stylo");
        Long idStyloRouge = articleIdParLibelle("Stylo rouge");
        Long idCahier200 = articleIdParLibelle("Cahier 200p");
        Long idCahier100 = articleIdParLibelle("Cahier 100p");
        Long idSac = articleIdParLibelle("Sac à dos");
        Long idGomme = articleIdParLibelle("Gomme");
        Long idCalculatrice = articleIdParLibelle("Calculatrice");
        Long idClasseur = articleIdParLibelle("Classeur");

        // Commande 1 : Jean Makosso - laissée EN_ATTENTE (modifiable / annulable en démonstration)
        CommandeResponse commande1 = commandeService.creer(new CommandeRequest(idJean, List.of(
                new LigneCommandeRequest(idStylo, 2),
                new LigneCommandeRequest(idCahier200, 1),
                new LigneCommandeRequest(idSac, 1)
        )));

        // Commande 2 : Marie Ngoma - confirmée
        CommandeResponse commande2 = commandeService.creer(new CommandeRequest(idMarie, List.of(
                new LigneCommandeRequest(idCahier100, 4),
                new LigneCommandeRequest(idGomme, 2)
        )));
        commande2 = commandeService.changerStatut(commande2.id(), StatutCommande.CONFIRMEE);

        // Commande 3 : Sophie Mouanda (cliente VIP) - confirmée puis mise en préparation
        // (la machine à états impose EN_ATTENTE → CONFIRMEE → EN_PREPARATION)
        CommandeResponse commande3 = commandeService.creer(new CommandeRequest(idSophie, List.of(
                new LigneCommandeRequest(idCalculatrice, 1),
                new LigneCommandeRequest(idClasseur, 1),
                new LigneCommandeRequest(idStyloRouge, 2)
        )));
        commande3 = commandeService.changerStatut(commande3.id(), StatutCommande.CONFIRMEE);
        commande3 = commandeService.changerStatut(commande3.id(), StatutCommande.EN_PREPARATION);

        log.info("Seed : 3 commandes de démonstration créées : {} ({}), {} ({}), {} ({})",
                commande1.reference(), commande1.statut(),
                commande2.reference(), commande2.statut(),
                commande3.reference(), commande3.statut());
    }

    // ============================ UTILITAIRES ============================

    // Construit l'email déterministe d'un client de démonstration : nom.prenom@example.cg
    private String emailClient(String nom, String prenom) {
        return (nom + "." + prenom).toLowerCase(Locale.ROOT) + "@example.cg";
    }

    // Charge l'identifiant d'un client de démonstration ou échoue explicitement (incohérence du seed)
    private Long clientIdParEmail(String email) {
        return clientRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalStateException("Seed : client de démonstration introuvable : " + email))
                .getId();
    }

    // Charge l'identifiant d'un article de démonstration ou échoue explicitement (incohérence du seed)
    private Long articleIdParLibelle(String libelle) {
        return articleRepository.findFirstByLibelleIgnoreCase(libelle)
                .orElseThrow(() -> new IllegalStateException("Seed : article de démonstration introuvable : " + libelle))
                .getId();
    }

    // Descripteur d'un article de démonstration (record privé utilisé uniquement par le seed)
    private record ArticleSeed(String libelle, String description, double poids, String prix, int stock,
                               CategorieArticle categorie) {
    }

    // Descripteur d'un client de démonstration
    private record ClientSeed(String nom, String prenom, String adresse, String telephone, boolean vip) {
    }
}
