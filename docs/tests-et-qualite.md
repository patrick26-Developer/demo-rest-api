# Tests et qualité

> Ce document décrit la stratégie de test, l'environnement d'exécution, l'inventaire des
> **68 tests** (9 classes exécutables + 1 classe de base abstraite), les pièges rencontrés et
> les résultats de référence. Dernière mise à jour : 21 décembre 2026.

---

## 1. Stratégie

Le projet applique une pyramide de tests volontairement simple, adaptée à une API de référence :

| Niveau | Volume | Outils | Ce qui est vérifié |
|---|---:|---|---|
| **Tests d'intégration** | 60 | `@SpringBootTest` + `MockMvc` + PostgreSQL `demo_rest_api_test` | Le trajet complet : filtres de sécurité → Spring MVC → validation → contrôleur → service → repository → base → mapper → JSON |
| **Tests unitaires ciblés** | 8 | JUnit 5 + AssertJ, sans contexte Spring | `PageUtils` : normalisation du tri, liste blanche, pagination |
| **Tests de fumée HTTP** | 181 vérifications (hors dépôt) | PowerShell + API réelle sur base recréée | Parcours réels de bout en bout, y compris multipart et en-têtes |

Principes :

1. **Pas de mock des services** dans les tests d'intégration : les scénarios traversent réellement
   toutes les couches. Seuls les handlers directs (413, 409, 500) sont appelés sans passer par le
   conteneur, faute de pouvoir simuler certains événements dans `MockMvc`.
2. **Vraie base PostgreSQL** (`demo_rest_api_test`), jamais H2 : les types `TIMESTAMPTZ`,
   `NUMERIC`, les contraintes, les index et les `Specification` sont ceux de la production.
3. **Transactions annulées** : chaque test est `@Transactional`, donc les données créées sont
   rollbackées à la fin. La base reste au niveau du seed.
4. **Un test = un scénario lisible** : le nom français décrit le comportement attendu
   (`machine_a_etats_des_statuts`, `suppression_d_un_utilisateur_par_admin`…).
5. **Les erreurs sont testées autant que les succès** : 400, 401, 403, 404, 405, 409, 413, 415,
   500, absence de fuite technique, `X-Request-Id`.

---

## 2. Environnement d'exécution

| Élément | Valeur |
|---|---|
| Profil Spring | `test` (`@ActiveProfiles("test")`) |
| Base | `TEST_DB_URL` ou `jdbc:postgresql://localhost:5432/demo_rest_api_test` |
| Migration | Flyway applique `V1__schema_initial.sql` sur la base de test |
| Seed | `app.seed.enabled=true` : 19 permissions, 3 rôles, 3 comptes, 10 articles, 6 clients, 3 commandes |
| Stockage fichiers | `target/test-uploads` (ignoré par Git) |
| Swagger | Désactivé |
| Transactions | `@Transactional` sur la classe de base : rollback après chaque test |
| Contexte Spring | Un seul contexte partagé par toute la suite (démarrage ≈ 40 s, puis tests rapides) |

Commande :

```powershell
# Suite complète (recommandé : rediriger la sortie pour analyse)
cmd /c "mvnw.cmd test > target\test.log 2>&1"
Get-Content target\test.log | Select-String "Tests run:|BUILD"

# Une classe
.\mvnw.cmd test -Dtest=CommandeIntegrationTest

# Une méthode
.\mvnw.cmd test -Dtest=CommandeIntegrationTest#machine_a_etats_des_statuts
```

Prérequis : PostgreSQL démarré, base `demo_rest_api_test` existante, `.env` valide (mêmes
identifiants que la base de développement).

---

## 3. Classe de base `AbstractIntegrationTest`

Tous les tests d'intégration héritent de cette classe (fichier de 10e classe, sans `@Test`) :

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class AbstractIntegrationTest {
    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;   // tools.jackson.databind.ObjectMapper (Jackson 3)
    @PersistenceContext protected EntityManager entityManager;
    // ...
}
```

Aides fournies :

| Méthode | Rôle |
|---|---|
| `connecter(email, motDePasse)` | `POST /api/v1/auth/connexion`, renvoie le JSON (`accessToken`, `refreshToken`, `utilisateur`) |
| `bearer(jeton)` | Construit `Bearer <jeton>` |
| `json(MvcResult)` | Parse le corps JSON en `JsonNode` (Jackson 3) |
| `viderContexteJpa()` | `flush()` + `clear()` du contexte de persistance partagé |
| `creerUtilisateur(...)`, `emails(...)` (dans certaines classes) | Fabriques locales pour les scénarios |

`viderContexteJpa()` est indispensable avant toute lecture sensible après une écriture groupée
(révocation de jetons, changement de rôle, désactivation, suppression) : sans lui, le contexte JPA
de test peut renvoyer une entité encore managée et masquer l'effet réel en base.

---

## 4. Inventaire des tests

### 4.1 `DemoRestApiApplicationTests` — 4 tests

| Test | Vérifie |
|---|---|
| `contexte_demarre_et_seed_complet_est_present` | Contexte Spring complet, 19 permissions, 3 rôles, 3 comptes, 10 articles, 6 clients, 3 commandes, 8 lignes |
| `roles_ont_les_permissions_attendues` | `ADMIN` 19, `GESTIONNAIRE` 17, `LECTEUR` 4, contenu exact |
| `comptes_seed_ont_un_mot_de_passe_hache_en_bcrypt` | Aucun mot de passe en clair, préfixe `$2`, `matches()` BCrypt |
| `seed_est_idempotent_quand_on_le_rejoue` | Réexécution de `DataSeeder.run()` : aucun doublon, aucun stock réinitialisé |

### 4.2 `PageUtilsTest` — 8 tests unitaires

| Test | Vérifie |
|---|---|
| `tri_par_defaut_applique_si_aucun_tri` | `libelle,asc` par défaut |
| `tri_simple_eclate_par_spring_mvc_est_reconstitue` | `["prix","desc"]` → `prix desc` |
| `tri_multiple_eclate_par_spring_mvc_est_reconstitue` | Plusieurs paires conservées dans l'ordre |
| `tri_deja_groupe_champ_seul_et_casse_sont_acceptes` | `["prix,desc"]`, `["prix"]`, `DESC` |
| `champ_de_tri_non_autorise_refuse` | `inconnu` → `InvalidSortException` |
| `direction_ou_format_de_tri_invalide_refuse` | `up`, `a,b,c`, vide → refus |
| `pagination_invalide_refusee` | `page=-1`, `size=0`, `size=101` |
| `bornes_de_taille_de_page_acceptees` | `size=1` et `size=100` |

### 4.3 `AuthSecuriteIntegrationTest` — 15 tests

| Test | Vérifie |
|---|---|
| `connexion_des_trois_comptes_seed_retourne_jetons_et_permissions` | 3 rôles, `accessToken`/`refreshToken`, `expiresIn`, permissions attendues |
| `connexion_echouee_mauvais_mot_de_passe_ou_email_inconnu_message_identique` | 401 et message strictement identique (pas d'énumération de comptes) |
| `connexion_invalide_renvoie_400_avec_erreurs_par_champ` | `VALIDATION_ECHOUEE` + carte `erreurs` |
| `profil_moi_retourne_les_droits_de_l_utilisateur_connecte` | `/auth/moi`, rôles et permissions effectifs |
| `requete_sans_jeton_renvoie_401_problemdetail_avec_x_request_id` | 401 `NON_AUTHENTIFIE`, format RFC 9457, `X-Request-Id` |
| `x_request_id_fourni_par_le_client_est_respecte` | Valeur valide conservée |
| `jeton_jwt_invalide_ou_malforme_renvoie_401` | Signature altérée, jeton malformé, mauvais émetteur |
| `inscription_publique_cree_un_lecteur_et_connecte_immediatement` | 201, rôle `LECTEUR` imposé, connexion immédiate |
| `inscription_confirmation_differente_ou_mot_de_passe_faible_refusee` | 400 métier / validation |
| `rafraichissement_effectue_une_rotation_et_detecte_la_reutilisation` | Rotation, SHA-256 en base, réutilisation → révocation globale |
| `deconnexion_revoque_le_jeton_de_rafraichissement` | 204 puis 401 au rafraîchissement |
| `changement_de_mot_de_passe_revoque_les_sessions_et_remplace_le_mot_de_passe` | Ancien mot de passe refusé, sessions révoquées |
| `rbac_les_permissions_sont_controlees_par_role` | 200/403 selon rôle sur articles, clients, commandes, fichiers, utilisateurs |
| `cors_preflight_autorise_les_origines_configurees` | Origine autorisée 200 + en-tête ; origine inconnue 403 |
| `accueil_et_sante_sont_publics` | `/` et `/actuator/health` sans jeton |

### 4.4 `ArticleIntegrationTest` — 7 tests

| Test | Vérifie |
|---|---|
| `liste_seed_tri_par_defaut_et_pagination` | 10 articles, tri `libelle,asc`, `PageResponse` complet |
| `tri_par_prix_descendant_multi_tri_et_tri_invalide` | Tri simple, multi-tri, 400 `TRI_INVALIDE` |
| `filtres_recherche_categorie_prix_et_stock` | Recherche insensible à la casse, catégorie, bornes de prix/stock, `enStock` |
| `obtenir_article_404_parametre_invalide_et_methode_non_supporte` | 404, 400 id non numérique, 405 + `Allow` |
| `creation_article_201_location_et_validation` | 201 + `Location`, corps validé, 400 par champ |
| `modification_article_et_article_inexistant` | 200, 404 |
| `suppression_article_et_article_utilise_dans_une_commande` | 204, 404 après suppression, 400 si commandé |

### 4.5 `ClientIntegrationTest` — 4 tests

| Test | Vérifie |
|---|---|
| `liste_seed_tri_defaut_filtre_vip_et_recherche` | 6 clients, tri `nom,asc`, filtre `vip`, recherche multi-champs |
| `creation_client_vip_normalisation_et_champ_vip_absent` | Email minuscules, `vip` absent → `false`, 409 doublon |
| `modification_client_et_doublon_email` | 200, 409 sur email d'un autre client |
| `suppression_client_et_client_avec_commande` | 204, 400 si le client possède des commandes |

### 4.6 `CommandeIntegrationTest` — 7 tests

| Test | Vérifie |
|---|---|
| `liste_resumes_sans_lignes_et_details_coherents` | Liste sans lignes, détail avec lignes, totaux et sous-totaux |
| `filtres_statut_recherche_client_et_periode` | Statut, référence/client, `dateDebut`/`dateFin`, 400 si période inversée |
| `creation_decremente_le_stock_et_historise_le_prix` | 201, stock décrémenté, prix unitaire historisé, référence `CMD-AAAA-NNNNNN` |
| `creation_refusee_stock_insuffisant_et_validations` | 400 stock, article en double, quantités invalides, client/article 404 |
| `modification_commande_en_attente` | Restauration puis re-décrément du stock, total recalculé, statut non `EN_ATTENTE` refusé |
| `machine_a_etats_des_statuts` | Toutes les transitions autorisées et interdites, statut identique refusé |
| `annulation_restaure_le_stock_et_suppression_selon_statut` | `ANNULEE` restaure le stock, suppression permise `EN_ATTENTE`/`ANNULEE`, refusée sinon |

### 4.7 `FichierIntegrationTest` — 7 tests

| Test | Vérifie |
|---|---|
| `upload_metadonnees_affichage_inline_et_telechargement` | 201 + `Location`, métadonnées, SHA-256, `inline`, `attachment`, 404 |
| `nom_original_nettoye_et_type_declare_ignore` | `..\..\evil.png` → `evil.png`, type déclaré ignoré (magic bytes) |
| `liste_recherche_filtre_type_et_tri_par_taille` | Recherche, filtre MIME insensible à la casse, tri, `%` échappé |
| `image_d_article_upload_remplacement_et_suppression` | Image d'article, remplacement (ancienne supprimée), suppression, fichier protégé |
| `suppression_d_un_article_supprime_son_image` | Métadonnées et contenu disparus |
| `suppression_d_un_fichier_generique_et_permissions` | 401, 403 `LECTEUR`, 200/204 `GESTIONNAIRE`, 404 après suppression |
| `uploads_invalides_refuses` | Faux PNG (HTML), fichier vide, 5 Mo + 1 octet, partie manquante |

### 4.8 `UtilisateurIntegrationTest` — 9 tests

| Test | Vérifie |
|---|---|
| `roles_et_permissions_du_seed` | `GET /roles`, `GET /permissions`, 403 `LECTEUR`, 404 rôle inconnu |
| `liste_et_detail_des_utilisateurs` | Liste, détail, 404, filtres `role`/`actif`, tri |
| `creation_utilisateur_par_admin_et_connexion` | 201 + `Location`, aucun mot de passe exposé, 409 doublon, rôle inconnu 400 |
| `changement_de_role_prend_effet_immediatement_avec_l_ancien_jeton` | Rechargement en base à chaque requête |
| `reinitialisation_du_mot_de_passe_par_admin` | 204, sessions révoquées, ancien mot de passe refusé |
| `desactivation_du_compte_revoque_les_sessions_et_bloque_la_connexion` | Jeton refusé immédiatement, connexion 401 |
| `filtres_recherche_role_actif_et_tri` | Recherche, rôle, `actif=false`, tri, tri invalide 400 |
| `garde_fous_un_admin_ne_peut_pas_se_supprimer_ni_se_desactiver` | Auto-suppression, auto-désactivation, retrait de son rôle `ADMIN` refusés |
| `suppression_d_un_utilisateur_par_admin` | 204, 404 ensuite, jetons supprimés, seconde suppression 404 |

### 4.9 `ErreursIntegrationTest` — 7 tests

| Test | Vérifie |
|---|---|
| `chemin_inconnu_404_authentifie_et_401_sans_jeton` | `NoResourceFoundException` → 404 ; sans jeton → 401 |
| `methode_non_supportee_405_et_type_media_non_supporte_415` | 405 + `Allow` + `methodesAutorisees`, 415 |
| `corps_json_invalide_renvoie_400_sans_detail_technique` | JSON mal formé, type incorrect, énumération inconnue, corps absent |
| `parametres_de_requete_invalides_renvoient_400` | Id non numérique, enum de filtre, date, nombre invalides |
| `structure_problemdetail_et_absence_de_fuite_technique` | Ensemble **exact** des 8 champs, absence de `trace`/`exception`/`stackTrace`… |
| `x_request_id_genere_respecte_et_remplace_si_invalide` | UUID généré, valeur valide conservée, valeur invalide remplacée |
| `gestionnaires_directs_413_409_et_500_sans_fuite` | Appels directs : 413, 409 intégrité, 409 concurrence, 500 stockage, 500 inattendu |

---

## 5. Matrice de couverture par domaine

| Domaine | Lecture | Création | Modification | Suppression | Cas d'erreur | Sécurité |
|---|---|---|---|---|---|---|
| Authentification | ✅ | ✅ inscription | ✅ mot de passe | ✅ déconnexion | ✅ 400/401/409 | ✅ |
| Articles | ✅ | ✅ | ✅ | ✅ | ✅ 400/404/405 | ✅ |
| Clients | ✅ | ✅ | ✅ | ✅ | ✅ 400/404/409 | ✅ |
| Commandes | ✅ | ✅ | ✅ | ✅ | ✅ 400/404 machine à états | ✅ |
| Fichiers | ✅ | ✅ upload | ✅ image article | ✅ | ✅ 400/404/413/500 | ✅ |
| Utilisateurs | ✅ | ✅ | ✅ rôle/actif | ✅ | ✅ 400/404/409 garde-fous | ✅ |
| Rôles / permissions | ✅ | — | — | — | ✅ 403/404 | ✅ |
| Erreurs transverses | — | — | — | — | ✅ 400/401/403/404/405/409/413/415/500 | ✅ |
| Pagination / tri | ✅ | — | — | — | ✅ `TRI_INVALIDE` | — |
| Seed | ✅ | — | — | — | — | — |

Tous les endpoints applicatifs sont au moins couverts par un test de succès ou d'erreur, sauf
`GET /actuator/info` et le contrat OpenAPI (vérifiés indirectement et par le smoke test).

---

## 6. Résultats de référence

Dernière exécution complète (`mvnw.cmd test`, 21 décembre 2026) :

| Classe | Tests | Échecs | Erreurs | Durée |
|---|---:|---:|---:|---:|
| `ArticleIntegrationTest` | 7 | 0 | 0 | 49,78 s (inclut le démarrage du contexte) |
| `AuthSecuriteIntegrationTest` | 15 | 0 | 0 | 4,94 s |
| `ClientIntegrationTest` | 4 | 0 | 0 | 0,77 s |
| `CommandeIntegrationTest` | 7 | 0 | 0 | 2,73 s |
| `DemoRestApiApplicationTests` | 4 | 0 | 0 | 0,76 s |
| `ErreursIntegrationTest` | 7 | 0 | 0 | 0,38 s |
| `FichierIntegrationTest` | 7 | 0 | 0 | 1,06 s |
| `PageUtilsTest` | 8 | 0 | 0 | 0,05 s |
| `UtilisateurIntegrationTest` | 9 | 0 | 0 | 4,72 s |
| **Total** | **68** | **0** | **0** | **BUILD SUCCESS** |

Le smoke test HTTP complémentaire (hors dépôt) totalise **181 vérifications, 0 échec**, sur une
base recréée de zéro.

---

## 7. Pièges des tests `@Transactional` (et comment les traiter)

1. **Contexte JPA partagé** : toutes les requêtes `MockMvc` du test utilisent le même
   `EntityManager`. Une entité lue avant une mise à jour groupée peut rester en cache.
   → `viderContexteJpa()` (flush + clear) avant les lectures sensibles.
2. **Transactions internes rollback-only** : une exception attrapée par le service peut marquer la
   transaction de test `rollback-only` sans rollback immédiat ; les assertions suivantes échouent
   alors de façon trompeuse. → Placer les scénarios d'échec en fin de test, ou les isoler.
3. **`afterCommit` non exécuté** : la suppression physique d'un fichier planifiée après commit ne
   se produit jamais dans un test annulé. Les fichiers restent dans `target/test-uploads` ; les
   assertions portent sur les métadonnées, pas sur le disque.
4. **Jetons JWT en cache statique** : `JwtService` peut réutiliser un jeton émis dans une
   transaction annulée ; le filtre recharge l'utilisateur en base, donc un compte supprimé reste
   refusé. Ne pas conclure d'un jeton « encore valide » que la transaction a été validée.
5. **Multipart et conteneur** : `MockMvc` n'applique pas la limite Tomcat. Un fichier de 5 Mo + 1
   octet donne **400** (vérification du service), pas 413. Le handler 413 est testé par appel
   direct.
6. **Séquences non annulées** : les identifiants continuent d'augmenter entre les tests ; ne jamais
   supposer qu'une création aura l'id 11.
7. **PowerShell 5.1** (smoke test) : `Invoke-WebRequest` renvoie un flux vide sur 401 ; utiliser
   `HttpClient` ou `curl.exe` pour lire le corps d'erreur.

---

## 8. Bonnes pratiques appliquées

- **Un nom de test = une phrase** en français, sans accent dans le nom de méthode (compatibilité
  outillage), avec les accents dans les assertions et messages.
- **Assertions précises** : codes HTTP, `code` fonctionnel, champs JSON, en-têtes (`Location`,
  `Allow`, `Content-Disposition`, `X-Request-Id`), valeurs métier (stock, montant, prix).
- **Aucune dépendance à l'ordre** des tests, sauf contraintes explicites de transaction.
- **Données créées uniques** : emails horodatés ou suffixés pour éviter les collisions avec le seed.
- **Pas de secrets dans les tests** : les comptes de démonstration sont publics et réservés au
  profil `test`.
- **Base de test dédiée** : jamais la base de développement.

---

## 9. Ajouter un test d'intégration

1. Créer la classe dans `src/test/java/com/degrace/demo_rest_api/` et étendre
   `AbstractIntegrationTest`.
2. Écrire un scénario complet : préparation éventuelle, appel `MockMvc`, assertions HTTP et JSON.
3. Si le test écrit puis relit une donnée sensible, appeler `viderContexteJpa()` entre les deux.
4. Vérifier localement : `.\mvnw.cmd test -Dtest=MaClasseIntegrationTest`.
5. Relancer la suite complète et contrôler `Tests run: 69, Failures: 0, Errors: 0`.
6. Mettre à jour ce document, `docs/modelisation/resultats-et-interpretations.md` et le
   `CHANGELOG`.

---

## 10. Limites actuelles et améliorations possibles

| Limite | Amélioration envisageable |
|---|---|
| Pas de mesure de couverture | Ajouter JaCoCo avec seuil (ex. 80 % lignes, 70 % branches) |
| Pas de tests de charge | Gatling/JMeter sur les listes et l'upload |
| Pas de tests de contrat | Spring Cloud Contract ou validation OpenAPI (Schemathesis) |
| Pas de tests de mutation | PITest sur `PageUtils`, `CommandeService`, `FichierService` |
| Handlers 413/409/500 testés par appel direct | Test d'intégration avec un vrai conteneur (Testcontainers + Tomcat) |
| Pas de test multi-instances | Testcontainers PostgreSQL + deux contextes pour le verrouillage optimiste |
| Smoke test hors dépôt | Le versionner dans `scripts/` sans secret, avec variables d'environnement |

---

## 11. Reproductibilité

```powershell
# 1. Base de test recréée
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE IF EXISTS demo_rest_api_test;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api_test;"

# 2. Suite complète
cmd /c "mvnw.cmd test > target\test.log 2>&1"

# 3. Contrôle
Get-Content target\test.log | Select-String "Tests run:|BUILD"
```

Résultat attendu : `Tests run: 68, Failures: 0, Errors: 0, Skipped: 0` et `BUILD SUCCESS`.
