# Résultats et interprétations

> Synthèse des preuves d'exécution : 68 tests verts, 181 vérifications smoke, migration Flyway
> validée, seed idempotent. Chaque résultat est relié aux exigences et cas d'utilisation, puis
> interprété avec ses limites.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Méthode et périmètre des preuves

| Preuve | Source | Volume | Date de référence |
|---|---|---|---|
| Tests automatisés | `mvnw.cmd test`, profil `test`, base `demo_rest_api_test` | 68 tests (60 d'intégration + 8 unitaires) | 20–21 décembre 2026 |
| Smoke test HTTP | Script hors dépôt sur l'API réellement démarrée (profil `dev`) | 181 vérifications / 7 sections | 21 décembre 2026 |
| Migration | Flyway `V1__schema_initial.sql` sur `demo_rest_api` et `demo_rest_api_test` | 1 migration, 11 tables | 20 décembre 2026 |
| Validation du schéma | Hibernate `ddl-auto=validate` au démarrage | 9 entités + 2 tables d'association | 21 décembre 2026 |
| Seed | `DataSeeder` exécuté sur `dev` et `test` | 19 permissions, 3 rôles, 3 comptes, 10 articles, 6 clients, 3 commandes, 8 lignes | 21 décembre 2026 |
| Revue de code | Inventaire des contrôleurs, DTO, services, entités | 45 endpoints (41 applicatifs + 4 infrastructure) | 21 décembre 2026 |

**Règles de lecture** :

- un test « vert » prouve le comportement dans le périmètre du scénario testé, pas l'absence
  totale de défaut ;
- le smoke test prouve que l'application démarre et répond correctement sur les parcours
  réels, sur une base recréée depuis le seed ;
- les chiffres de durée sont ceux rapportés par Surefire et varient selon la machine.

---

## 2. Résultat global

| Indicateur | Valeur | Statut |
|---|---|---|
| Tests exécutés | 68 | ✅ |
| Échecs | 0 | ✅ |
| Erreurs | 0 | ✅ |
| Tests ignorés | 0 | ✅ |
| Build Maven | `BUILD SUCCESS` | ✅ |
| Smoke test | 181 OK / 0 KO | ✅ |
| Migration Flyway | Appliquée et checksum validé | ✅ |
| Validation Hibernate | Conforme (`ddl-auto=validate`) | ✅ |
| Seed idempotent | Rejeu sans doublon ni réinitialisation | ✅ |

Commande de référence :

```powershell
cmd /c "mvnw.cmd test > target\test.log 2>&1"
Get-Content target\test.log | Select-String "Tests run:|BUILD"
```

Sortie attendue : `Tests run: 68, Failures: 0, Errors: 0, Skipped: 0` et `BUILD SUCCESS`.

---

## 3. Résultats détaillés des tests

### 3.1 Par classe (68 tests)

| Classe | Type | Tests | Échecs | Erreurs | Durée | Part des tests |
|---|---|---:|---:|---:|---:|---:|
| `AuthSecuriteIntegrationTest` | Intégration | 15 | 0 | 0 | 4,94 s | 22,1 % |
| `UtilisateurIntegrationTest` | Intégration | 9 | 0 | 0 | 4,72 s | 13,2 % |
| `PageUtilsTest` | Unitaire | 8 | 0 | 0 | 0,05 s | 11,8 % |
| `ArticleIntegrationTest` | Intégration | 7 | 0 | 0 | 49,78 s* | 10,3 % |
| `CommandeIntegrationTest` | Intégration | 7 | 0 | 0 | 2,73 s | 10,3 % |
| `FichierIntegrationTest` | Intégration | 7 | 0 | 0 | 1,06 s | 10,3 % |
| `ErreursIntegrationTest` | Intégration | 7 | 0 | 0 | 0,38 s | 10,3 % |
| `ClientIntegrationTest` | Intégration | 4 | 0 | 0 | 0,77 s | 5,9 % |
| `DemoRestApiApplicationTests` | Intégration | 4 | 0 | 0 | 0,76 s | 5,9 % |
| **Total** | | **68** | **0** | **0** | **≈ 65,2 s** | **100 %** |

\* La première classe exécutée supporte le démarrage du contexte Spring (≈ 45 s) ; la durée
totale de la commande Maven est d'environ 1 à 2 minutes.

### 3.2 Ce que chaque classe démontre

| Classe | Ce qu'elle prouve | Risque couvert |
|---|---|---|
| `DemoRestApiApplicationTests` | Le contexte démarre, le seed est complet, les rôles ont exactement 19/17/4 permissions, les mots de passe sont hachés en BCrypt, le seed est idempotent | Régression de configuration, seed incomplet ou non idempotent, secret en clair |
| `PageUtilsTest` | Le tri par défaut, la reconstitution des tris éclatés par Spring MVC, la liste blanche, la casse, les directions et les bornes de pagination | Injection de tri / 500 sur champ inconnu, pagination aberrante |
| `AuthSecuriteIntegrationTest` | Connexion des 3 rôles, message d'erreur identique (pas d'énumération), 401/403 normalisés, `X-Request-Id`, JWT invalide, inscription `LECTEUR`, rotation et réutilisation de refresh token, déconnexion, changement de mot de passe, RBAC, CORS, endpoints publics | Contournement d'authentification, vol de jeton, élévation de privilèges, fuite d'information |
| `ArticleIntegrationTest` | Liste/tri/pagination/filtres, 404/400/405 + `Allow`, création 201 + `Location`, validation, modification, suppression et protection si article commandé | Requêtes de liste incorrectes, régression de validation, suppression d'un article historique |
| `ClientIntegrationTest` | Liste, filtre VIP, recherche, création avec normalisation d'email et `vip` absent, doublon 409, modification, suppression protégée si commandes | Doublons d'email, perte de référentiel client |
| `CommandeIntegrationTest` | Résumés sans lignes, détail avec lignes, filtres et période, création avec stock décrémenté et prix historisé, refus de stock/doublons/quantités, modification, machine à états complète, annulation et suppression selon statut | Incohérence de stock, réécriture de prix, transition interdite, perte d'historique |
| `FichierIntegrationTest` | Upload 201 + `Location`, métadonnées et SHA-256, `inline`/`attachment`, nettoyage du nom, type déclaré ignoré (magic bytes), liste/recherche/filtre/tri, image d'article (upload/remplacement/suppression), suppression avec l'article, permissions, refus (faux PNG, vide, > 5 Mo, partie manquante) | Fichier malveillant, traversée de chemin, fichier orphelin, accès non autorisé |
| `UtilisateurIntegrationTest` | Rôles et permissions du seed, liste/détail/filtres, création et connexion sans mot de passe exposé, changement de rôle immédiat, réinitialisation, désactivation et révocation, garde-fous admin, suppression | Escalade de droits, verrouillage de l'administration, session zombie |
| `ErreursIntegrationTest` | 404/401, 405 + `Allow`, 415, JSON invalide, paramètres invalides, structure exacte des 8 champs `ProblemDetail`, absence de fuite technique, `X-Request-Id`, handlers 413/409/500 | Fuite de stack/SQL, format d'erreur incohérent, corrélation de logs impossible |

### 3.3 Couverture par famille d'erreurs

| Code HTTP | Cas couverts | Tests |
|---|---|---|
| 400 | Validation, JSON invalide, paramètre invalide, règle métier, tri invalide, conflit de corps | `ErreursIntegrationTest`, tests métier |
| 401 | Sans jeton, jeton invalide/expiré, mauvais identifiants, compte désactivé, refresh invalide/réutilisé | `AuthSecuriteIntegrationTest`, `UtilisateurIntegrationTest` |
| 403 | Permission manquante (filtre et `@PreAuthorize`), CORS origine inconnue | `AuthSecuriteIntegrationTest`, `UtilisateurIntegrationTest`, `FichierIntegrationTest` |
| 404 | Ressource absente, route inconnue | Toutes les classes d'intégration, `ErreursIntegrationTest` |
| 405 | Méthode non supportée + `Allow` | `ArticleIntegrationTest`, `ErreursIntegrationTest` |
| 409 | Email en double, intégrité, concurrence optimiste (handler direct) | `ClientIntegrationTest`, `UtilisateurIntegrationTest`, `ErreursIntegrationTest` |
| 413 | Fichier trop volumineux (handler direct) | `ErreursIntegrationTest` |
| 415 | Type de média non supporté | `ErreursIntegrationTest` |
| 500 | Stockage, erreur inattendue (handlers directs, sans fuite) | `ErreursIntegrationTest` |

---

## 4. Résultats du smoke test (181 vérifications)

### 4.1 Synthèse

| Section | OK | KO | Ce qui est vérifié |
|---|---:|---:|---|
| Santé, documentation, erreurs | 11 | 0 | `/`, `/actuator/health`, `/v3/api-docs`, 404/405/415, en-têtes de réponse |
| Authentification, JWT, RBAC | 33 | 0 | Connexions, mauvais mots de passe, 401/403, inscription, rotation/réutilisation, déconnexion, CORS |
| Articles | 32 | 0 | Liste, tri, filtres, recherche, pagination, CRUD, 404/400, image |
| Clients | 11 | 0 | Liste, filtre VIP, CRUD, doublon email, suppression protégée |
| Commandes | 40 | 0 | Liste, filtres, création, stock, modification, machine à états, annulation, suppression |
| Fichiers et images | 26 | 0 | Upload, métadonnées, contenu, téléchargement, nom nettoyé, type refusé, image d'article, suppression |
| Utilisateurs, rôles, permissions | 28 | 0 | Listes, filtres, création, changement de rôle immédiat, réinitialisation, désactivation, garde-fous, suppression |
| **Total** | **181** | **0** | |

### 4.2 Interprétation

- Le smoke test s'exécute sur une **base recréée de zéro** : il valide donc la chaîne complète
  Flyway → validation Hibernate → seed → appels HTTP réels, y compris multipart et en-têtes.
- **181 OK / 0 KO** sur 7 sections confirme que les parcours de bout en bout ne dépendent pas
  d'un état résiduel de la base de développement.
- Il complète les tests MockMvc là où ceux-ci sont limités par le conteneur simulé
  (multipart, 413 Tomcat, comportement réel des filtres) et vérifie les réponses réellement
  sérialisées.
- Limite : le script smoke n'est pas versionné dans ce dépôt (il contient des parcours et des
  données de test) ; sa versionnalisation dans `scripts/` sans secret est un axe d'amélioration.

---

## 5. Migration et schéma

### 5.1 Résultat Flyway

| Élément | Valeur |
|---|---|
| Migration | `V1__schema_initial.sql` (361 lignes) |
| Base de développement | `demo_rest_api` : migration appliquée, checksum valide |
| Base de test | `demo_rest_api_test` : migration appliquée, checksum valide |
| Tables créées | 11 : `article`, `clients`, `commandes`, `ligne_commandes`, `fichiers`, `permissions`, `roles`, `role_permissions`, `utilisateurs`, `utilisateur_roles`, `refresh_tokens` |
| Mode Hibernate | `ddl-auto=validate` : aucune modification de schéma par Hibernate |
| Baseline | Si une base préexistante sans historique Flyway est détectée, baseline version 0 puis application de V1 |
| Règle d'évolution | `V1` est figée ; toute évolution ultérieure passe par une nouvelle migration `V2__…` |

### 5.2 Points de schéma vérifiés par les tests

| Contrainte / index | Vérifié par |
|---|---|
| Unicité `clients.email`, `utilisateurs.email`, `article.image_id`, `fichiers.nom_stocke` | Tests CRUD + 409 |
| Clés étrangères `commandes.client_id`, `ligne_commandes.commande_id`, `ligne_commandes.article_id`, `article.image_id` | Tests commandes, suppression protégée, image |
| `ON DELETE CASCADE` sur `refresh_tokens`, `utilisateur_roles`, `role_permissions` et `ligne_commandes` | Tests suppression utilisateur, commande, rôle |
| `ON DELETE SET NULL` sur `article.image_id` | Tests suppression de fichier image |
| Colonnes d'audit `created_at`/`updated_at`/`created_by`/`last_modified_by` + `version` | Seed, créations, modifications |
| Types `NUMERIC(12,2)`, `TIMESTAMPTZ`, `VARCHAR` bornés | Validation Hibernate + tests de sérialisation |

---

## 6. Résultats du seed

### 6.1 Comptes, rôles et permissions

| Élément | Attendu | Constaté |
|---|---|---|
| Permissions | 19 | ✅ 19 |
| Rôles | 3 : `ADMIN` (19), `GESTIONNAIRE` (17), `LECTEUR` (4) | ✅ |
| Comptes | `admin@degrace.dev`, `gestionnaire@degrace.dev`, `lecteur@degrace.dev` | ✅ |
| Mots de passe | BCrypt (`$2…`), jamais en clair | ✅ |
| Idempotence | Rejeu de `DataSeeder.run()` sans doublon ni réinitialisation de stock | ✅ `seed_est_idempotent_quand_on_le_rejoue` |

### 6.2 Données métier de démonstration

| Donnée | Valeur |
|---|---|
| Articles | 10 (ids 1 à 10), catégories réparties |
| Stocks finaux | 198, 148, 79, 116, 24, 60, 298, 14, 39, 35 |
| Clients | 6 (dont VIP) |
| Commandes | 3 : `CMD-2026-000001` `EN_ATTENTE` 14 500 ; `CMD-2026-000002` `CONFIRMEE` 3 700 ; `CMD-2026-000003` `EN_PREPARATION` 11 500 |
| Lignes de commande | 8 |
| Règle | Les données sont créées via les services ou repositories avec les règles métier (stock décrémenté, prix historisés) |

---

## 7. Traçabilité exigences → preuves

| # | Exigence | Implémentation | Preuve automatisée | Preuve smoke | Documentation |
|---|---|---|---|---|---|
| R1 | API REST CRUD complète, URLs et JSON en français | 9 contrôleurs REST, 41 endpoints applicatifs + 4 infra | 8 classes d'intégration (60 tests) | 181 vérifications | `api-endpoints.md` |
| R2 | Recherche, filtres dynamiques, tri et pagination sécurisés | `Specification`, `PageUtils`, listes blanches | `PageUtilsTest` (8), tests de liste de chaque domaine | Sections Articles, Clients, Commandes, Fichiers, Utilisateurs | `api-endpoints.md` |
| R3 | DTO `record` uniquement, aucune entité JPA exposée | `dto/request`, `dto/response`, mappers | Tests JSON (absence de `motDePasse`, structure `PageResponse`) | Vérifications de champs | `architecture.md` |
| R4 | Upload / download d'images sécurisé | `FichierService` (magic bytes, UUID, 5 Mo, compensation, `afterCommit`) | `FichierIntegrationTest` (7) | Section Fichiers (26) | `fichiers-images.md` |
| R5 | Sécurité stateless JWT + refresh token rotatif | `JwtService`, `RefreshTokenService`, filtre JWT | `AuthSecuriteIntegrationTest` (15) | Section Auth/RBAC (33) | `securite.md` |
| R6 | RBAC 19 permissions / 3 rôles (19/17/4) | `PermissionCode`, `RoleName`, `DataSeeder` | `DemoRestApiApplicationTests` (2 tests dédiés), `UtilisateurIntegrationTest`, `AuthSecuriteIntegrationTest` | Section Auth/RBAC + Utilisateurs | `securite.md`, `seed-et-configuration.md` |
| R7 | Règles métier commandes : stock, prix historisé, machine à états, suppression protégée | `CommandeService`, `StatutCommande`, `Commande` | `CommandeIntegrationTest` (7) | Section Commandes (40) | `sql.md`, `modelisation/etats-transitions.md` |
| R8 | Erreurs normalisées RFC 9457 + `requestId` | `GlobalExceptionHandler`, `RequestIdFilter`, `SecurityErrorWriter` | `ErreursIntegrationTest` (7), assertions 401/403 dans les autres classes | Section Santé/erreurs (11) | `erreurs.md` |
| R9 | Flyway source de vérité + seed idempotent + profils `dev`/`test`/`prod` | `V1__schema_initial.sql`, `DataSeeder`, `application-*.properties` | `DemoRestApiApplicationTests` (4) | Démarrage réel sur base recréée | `sql.md`, `seed-et-configuration.md` |
| R10 | Documentation OpenAPI / Swagger en dev uniquement | `OpenApiConfig`, profil `prod` désactivé | `accueil_et_sante_sont_publics`, smoke | Section Santé/doc (11) | `api-endpoints.md` |
| R11 | Commentaires, messages, documentation en français | Code, messages d'erreur, `docs/` | Noms de tests et assertions en français | Réponses JSON en français | `guide-de-lecture.md` |
| R12 | Aucun secret versionné | `.env` ignoré, `.gitignore`, variables d'environnement | Vérification `git ls-files` avant commit | — | `securite.md`, README |
| R13 | Modélisation UML complète (classes, cas, séquences, activités, états, fréquences) | `docs/modelisation/` (7 documents + classeur 12 pages) | Traçabilité cas → tests | — | `modelisation/README.md` |

---

## 8. Traçabilité cas d'utilisation → preuves

Les 45 cas d'utilisation de [`cas-utilisation.md`](cas-utilisation.md) sont mappés 1:1 sur les
45 endpoints.

| Cas | Domaine | Preuve principale | Statut |
|---|---|---|---|
| UC-01 à UC-05 | Accueil, santé, info, Swagger, OpenAPI | `AuthSecuriteIntegrationTest.accueil_et_sante_sont_publics`, smoke section 1 | ✅ couvert |
| UC-06 | Inscription | `AuthSecuriteIntegrationTest.inscription_publique_cree_un_lecteur_et_connecte_immediatement` (+ refus) | ✅ |
| UC-07 | Connexion | `connexion_des_trois_comptes_seed…`, `connexion_echouee…`, `connexion_invalide…` | ✅ |
| UC-08 | Rafraîchir | `rafraichissement_effectue_une_rotation_et_detecte_la_reutilisation` | ✅ |
| UC-09 | Déconnexion | `deconnexion_revoque_le_jeton_de_rafraichissement` | ✅ |
| UC-10 | Profil | `profil_moi_retourne_les_droits_de_l_utilisateur_connecte` | ✅ |
| UC-11 | Changer mot de passe | `changement_de_mot_de_passe_revoque_les_sessions…` | ✅ |
| UC-12 à UC-19 | Articles et images | `ArticleIntegrationTest` (7), `FichierIntegrationTest` (image d'article), smoke Articles | ✅ |
| UC-20 à UC-24 | Clients | `ClientIntegrationTest` (4), smoke Clients | ✅ |
| UC-25 à UC-30 | Commandes | `CommandeIntegrationTest` (7), smoke Commandes | ✅ |
| UC-31 à UC-36 | Fichiers | `FichierIntegrationTest` (7), smoke Fichiers | ✅ |
| UC-37 à UC-42 | Utilisateurs | `UtilisateurIntegrationTest` (9), smoke Utilisateurs | ✅ |
| UC-43 à UC-45 | Rôles et permissions | `roles_et_permissions_du_seed`, `DemoRestApiApplicationTests.roles_ont_les_permissions_attendues` | ✅ |

**Taux de couverture fonctionnelle** : 45/45 cas reliés à au moins une preuve automatisée ou
smoke. Deux endpoints d'infrastructure (`/actuator/info` et le contrat OpenAPI détaillé) sont
vérifiés par le smoke test et le démarrage, pas par une assertion MockMvc dédiée.

---

## 9. Interprétation des résultats

### 9.1 Ce que les résultats démontrent

1. **La chaîne complète fonctionne** : schéma Flyway → validation Hibernate → seed → filtres de
   sécurité → contrôleurs → services → repositories → JSON. Les 68 tests et les 181 vérifications
   smoke convergent vers le même verdict.
2. **Les règles de sécurité critiques sont tenues** : 401/403 uniformes, mot de passe jamais
   exposé, jeton de rafraîchissement haché et à usage unique, réutilisation détectée, changement
   de rôle effectif sans réémission de jeton, garde-fous du dernier administrateur.
3. **L'intégrité métier est protégée** : le stock est décrémenté/restauré de façon cohérente, les
   prix sont historisés, une commande suit une machine à états stricte, un article commandé ou un
   client avec commandes ne peut être supprimé, une image d'article ne peut être supprimée
   directement.
4. **Les erreurs sont prévisibles et sûres** : un format unique `ProblemDetail` avec un ensemble
   de champs stable, un `requestId` corrélé aux logs, aucun détail SQL/stack côté client.
5. **Le socle est reproductible** : migration unique appliquée sur deux bases, seed idempotent,
   tests isolés en transaction sur une base dédiée, aucune dépendance à H2.

### 9.2 Ce que les résultats ne démontrent pas

| Non démontré | Pourquoi | Comment le compléter |
|---|---|---|
| Performance et tenue en charge | Aucun test de charge ; les durées mesurées sont celles d'une suite fonctionnelle | Campagne Gatling/JMeter sur listes, création de commandes, upload |
| Concurrence réelle sur `@Version` | Le 409 `CONFLIT_CONCURRENCE` est vérifié par appel direct du handler, pas par deux transactions parallèles | Test d'intégration multi-threads ou Testcontainers |
| Limite 413 réelle via Tomcat | `MockMvc` ne déclenche pas la limite de taille du conteneur | Test sur instance démarrée ou Testcontainers |
| Couverture de code chiffrée | Pas de JaCoCo configuré | Ajouter JaCoCo et un seuil |
| Parcours navigateur / front | Aucun front dans le dépôt ; CORS préflight testé seulement | Test E2E Playwright/Cypress avec un client |
| Audit de sécurité externe | Aucun pentest ni analyse SAST/DAST | Outils OWASP ZAP, Dependency-Check, revue dédiée |
| Comportement multi-instances | Stockage disque local et révocation en base, pas de cache distribué | Test de charge multi-instances, stockage objet |
| Nettoyage des orphelins | Aucune tâche de balayage disque/base | Job planifié + test dédié |

### 9.3 Risques résiduels et priorités

| Risque | Probabilité | Impact | Priorité | Mesure recommandée |
|---|---|---|---|---|
| Force brute sur `/auth/connexion` | Moyenne | Élevé | **Haute** | Limitation de débit par IP/email, verrouillage temporaire, alertes |
| Jeton d'accès volé utilisable 15 min | Faible | Élevé | Moyenne | Réduire la TTL, liste noire `jti` si besoin, rotation plus fréquente |
| Fichiers orphelins sur disque (arrêt brutal) | Faible | Faible | Moyenne | Tâche planifiée de réconciliation base ↔ disque |
| Accumulation de refresh tokens expirés | Certaine | Faible | Moyenne | Purge planifiée des jetons révoqués/expirés |
| Absence de journal d'audit des actions admin | Moyenne | Moyen | Moyenne | Table d'audit ou logs structurés dédiés |
| Stockage local non partagé entre instances | Faible (mono-instance) | Moyen | Basse | Stockage objet (S3/MinIO) ou volume partagé |
| Pas de TLS dans l'application | Déploiement | Élevé | **Haute** | Terminaison TLS au reverse proxy, HSTS |
| Secrets dans `.env` local | Faible si `.env` ignoré | Élevé | **Haute** | Gestionnaire de secrets en production, rotation des clés |

---

## 10. Conclusion

Le projet `demo-rest-api` atteint son objectif d'**API REST de référence** :

- **68 tests verts** (60 d'intégration + 8 unitaires), **0 échec**, **BUILD SUCCESS** ;
- **181 vérifications smoke OK**, **0 KO**, sur base recréée ;
- **45 cas d'utilisation / 45 endpoints** tracés vers des preuves ;
- **19 permissions, 3 rôles, 3 comptes de démonstration** vérifiés ;
- **migration Flyway unique, validation Hibernate stricte, seed idempotent** ;
- **erreurs normalisées RFC 9457** et **sécurité JWT + RBAC** testées sur les cas nominaux et
  les principaux cas d'échec.

Les limites identifiées (charge, concurrence réelle, couverture chiffrée, audit de sécurité,
tâches de nettoyage, limitation de débit) sont **documentées et priorisées** ; elles
correspondent à des choix de périmètre pour une API de référence et non à des défauts cachés.
La section 9.3 donne la feuille de route avant une mise en production réelle.

### Reproductibilité

```powershell
# 1. Base de test (une fois)
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE IF EXISTS demo_rest_api_test;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api_test;"

# 2. Suite complète
cmd /c "mvnw.cmd test > target\test.log 2>&1"
Get-Content target\test.log | Select-String "Tests run:|BUILD"

# 3. Résultat attendu
# Tests run: 68, Failures: 0, Errors: 0, Skipped: 0
# BUILD SUCCESS
```

Pour relire les scénarios et les preuves : [`tests-et-qualite.md`](../tests-et-qualite.md),
[`cas-utilisation.md`](cas-utilisation.md), [`sequences.md`](sequences.md) et
[`interactions-et-frequences.md`](interactions-et-frequences.md).
