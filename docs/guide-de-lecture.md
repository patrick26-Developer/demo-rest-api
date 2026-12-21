# Guide de lecture et de maîtrise du projet

> **But de ce document** : t'aider à lire, comprendre et t'approprier le projet `demo-rest-api`
> dans le bon ordre, pour acquérir une **maîtrise complète de Spring Boot** (web, persistance,
> transactions, sécurité, fichiers, erreurs, tests, configuration, mise en production).
> Ce n'est pas une documentation exhaustive de l'API : c'est un **parcours guidé**.
> Date de mise à jour : 20 décembre 2026.

---

## 1. Le principe fondamental : lire par « tranches verticales »

Un projet Spring Boot n'est pas une collection de fichiers isolés : c'est un **assemblage de couches**
où une requête traverse toujours le même chemin. La bonne méthode n'est donc pas de lire les fichiers
dans l'ordre alphabétique, mais de **suivre une fonctionnalité de bout en bout** (une « tranche
verticale ») : de l'URL jusqu'à la table PostgreSQL, puis du résultat jusqu'au JSON renvoyé au client.

```
Requête HTTP du client
   │
   ├── RequestIdFilter ................ attribue un traceId (MDC + en-tête X-Request-Id)
   ├── SecurityFilterChain ............ JwtAuthenticationFilter : authentifie (JWT), CORS, stateless
   ▼
DispatcherServlet (Spring MVC)
   ├── routage URL → méthode du @RestController
   ├── validation du corps (@Valid) et des paramètres
   ├── @PreAuthorize ................. vérifie la permission (RBAC)
   ▼
Controller ............................ traduit HTTP ↔ objet Java (ResponseEntity, codes 200/201/204)
   ▼
Service (@Transactional) ............. règles métier + frontière transactionnelle (commit/rollback)
   ▼
Repository (Spring Data JPA) ......... requêtes, Specifications, Pageable, EntityGraph
   ▼
Entités JPA ────────────────────────── PostgreSQL (schéma créé et versionné par Flyway)
   ▲
Mapper → DTO Response (record) → JSON (Jackson 3)

En cas d'exception : GlobalExceptionHandler → ProblemDetail (RFC 9457)
```

**Règle d'or** : pour chaque fichier lu, pose-toi trois questions :
1. **Qui l'appelle ?** (le maillon précédent dans la chaîne)
2. **Quel contrat expose-t-il ?** (entrées, sorties, erreurs possibles)
3. **Quel effet de bord / quelle transaction ?** (écriture en base, fichier sur disque, aucun)

---

## 2. Carte des packages (`src/main/java/com/degrace/demo_rest_api`)

| Package | Rôle | À lire… |
|---|---|---|
| `config/` | Configuration Spring : sécurité, CORS, propriétés typées, audit JPA, OpenAPI, filtre de traçabilité, seed | tôt (socle), puis relire après chaque étape |
| `entities/` | Le modèle de données JPA (tables) | étape 2 |
| `repository/` | Accès aux données (interfaces Spring Data) | étape 2 |
| `dto/request`, `dto/filter` | Contrats d'entrée de l'API (ce que le client envoie / filtre) | étape 3 |
| `dto/response` | Contrats de sortie de l'API (ce que le client reçoit, jamais d'entité) | étape 3 |
| `mapper/` | Conversion entité ↔ DTO (conversion manuelle, lisible) | étape 3 |
| `specification/` | Requêtes dynamiques JPA Criteria (recherche + filtres optionnels) | étape 3 |
| `util/` | Utilitaires transverses : pagination/tri (`PageUtils`), réponses fichiers (`ReponseFichierUtils`) | étape 3 et 4 |
| `service/` | Règles métier, transactions, orchestration | étapes 3, 4, 5 |
| `controller/` | Points d'entrée HTTP, sécurité déclarative, documentation OpenAPI | étapes 3, 4, 5 |
| `security/` | JWT, filtre d'authentification, `UserPrincipal`, catalogue de permissions/rôles, handlers 401/403 | étape 5 |
| `exception/` | Exceptions métier + gestionnaire central des erreurs | étape 6 |
| `src/main/resources/db/migration/` | Migrations SQL Flyway = **source de vérité du schéma** | étape 2 |
| `src/test/` | Tests d'intégration (profil `test`, base dédiée) | étape 7 |

---

## 3. Parcours de lecture en 7 étapes

### Étape 0 — Prendre de la hauteur (15 min)
Lire dans l'ordre :
1. `README.md` : vue d'ensemble, 45 endpoints, pile technique, démarrage rapide, index complet de
   la documentation.
2. `pom.xml` : repérer les starters (`webmvc`, `validation`, `data-jpa`, `security`, `actuator`,
   `flyway`), les dépendances hors BOM (`jjwt`, `springdoc`), Lombok en processeur d'annotations
   (détail : [`docs/dependances.md`](dependances.md)).
3. `application.properties`, `application-dev.properties`, `application-prod.properties`,
   `src/test/resources/application-test.properties` : comprendre la différence profils / BOM
   (détail : [`docs/seed-et-configuration.md`](seed-et-configuration.md)).
4. Feuilleter [`docs/modelisation/README.md`](modelisation/README.md) pour avoir une carte visuelle
   du domaine avant d'entrer dans le code.

**Acquis visé** : savoir expliquer le rôle de chaque starter et pourquoi `ddl-auto=validate`.

### Étape 1 — Le démarrage et la configuration (30 min)
Lire :
- `DemoRestApiApplication.java` (`@ConfigurationPropertiesScan`)
- `config/AppProperties.java` : configuration typée `app.*`, validée au démarrage (*fail fast*)
- `config/RequestIdFilter.java` : premier filtre exécuté, MDC SLF4J, en-tête `X-Request-Id`
- `config/OpenApiConfig.java` et `config/JpaAuditingConfig.java`

**Acquis visé** : expliquer pourquoi les secrets viennent de `.env` / variables d'environnement,
ce qu'est le MDC, et comment configurer une propriété sans `@Value` dispersé.

### Étape 2 — Le socle persistance (1 h)
Lire :
1. `entities/BaseEntity.java` : audit (`@CreatedDate`, `@LastModifiedDate`, `@CreatedBy`,
   `@LastModifiedBy`) et verrouillage optimiste (`@Version`).
2. `entities/` : `Article`, `Client`, `Fichier`, `Commande`, `LigneCommande`, `Utilisateur`,
   `Role`, `Permission`, `RefreshToken`, enums `CategorieArticle`, `StatutCommande`.
3. `repository/` : que fournit `JpaRepository` ? Que rajoute `JpaSpecificationExecutor` ?
   Que font `@EntityGraph`, `@Query`, `@Modifying` ?
4. `src/main/resources/db/migration/V1__schema_initial.sql` : le schéma réel, colonne par colonne.

**Notions clés à savoir réexpliquer** :
- `@MappedSuperclass` vs `@Entity` ; `GenerationType.IDENTITY` ; `@Enumerated(EnumType.STRING)` ;
- `LAZY` vs `EAGER`, problème N+1 et solution par `@EntityGraph` / `@BatchSize` ;
- `cascade = ALL` + `orphanRemoval` sur les lignes de commande ;
- `@Version` : comment deux mises à jour concurrentes déclenchent un 409 ;
- Flyway : `V1__*.sql` s'exécute une seule fois, historique dans `flyway_schema_history` ;
  `baseline-on-migrate=true` + `baseline-version=0` pour reprendre une base existante.

**Supports** : [`docs/sql.md`](sql.md) (schéma détaillé, index, requêtes de contrôle) et
[`docs/modelisation/diagramme-classes.md`](modelisation/diagramme-classes.md) (diagramme de classes
et invariants).

### Étape 3 — Le fil rouge : un CRUD complet de bout en bout (1 h 30)
Suivre **l'article** dans cet ordre exact :
1. `controller/ArticleController.java` : URL, verbes HTTP, `@Valid`, `@PreAuthorize`, codes de retour.
2. `dto/request/ArticleRequest.java`, `dto/filter/ArticleFilter.java` : contraintes Jakarta Validation.
3. `service/ArticleService.java` : `@Transactional`, création/modification/suppression, upload d'image.
4. `specification/ArticleSpecifications.java` + `specification/SpecificationUtils.java` +
   `util/PageUtils.java` : recherche, filtres optionnels, tri sur liste blanche, pagination.
5. `repository/ArticleRepository.java` : `findAll(Specification, Pageable)` + `@EntityGraph`.
6. `entities/Article.java` → `mapper/ArticleMapper.java` → `dto/response/ArticleResponse.java` +
   `PageResponse.java`.
7. En cas d'erreur : `exception/GlobalExceptionHandler.java` (voir étape 6).

Puis comparer avec **le client** (`ClientController` → `ClientService` → `ClientSpecifications` →
`ClientRepository` → `ClientMapper`) : même patron, identifier ce qui change (unicité d'email,
filtre `vip`, interdiction de suppression si commandes).

**Acquis visé** : pouvoir coder seul un CRUD paginé/trié/filtré complet, sans exposer d'entité JPA.

### Étape 4 — Les cas riches : commandes et fichiers (1 h 30)
**Commandes** : `CommandeService`, `CommandeRequest`, `LigneCommandeRequest`, `StatutCommande`,
`CommandeMapper`, `CommandeSpecifications`, `CommandeController`.
Observer : prix et total calculés côté serveur, stock vérifié/décrémenté/restauré, machine à états
des statuts, référence `CMD-AAAA-NNNNNN` générée après le premier `flush`, suppression encadrée.

**Fichiers** : `FichierService`, `FichierController`, `ReponseFichierUtils`, `FichierMapper`,
`FichierSpecifications`.
Observer : `MultipartFile`, validation MIME + *magic bytes*, taille maximale (5 Mo, 413),
nom UUID sur disque (anti-traversée de chemin), SHA-256, écriture disque puis compensation en cas
d'échec, suppression physique après commit (`TransactionSynchronization`),
`ResponseEntity<Resource>` avec `Content-Disposition` inline/attachment, `@RequestPart`.

**Acquis visé** : maîtriser les transactions et les effets de bord hors base (système de fichiers).

### Étape 5 — Sécurité JWT et RBAC (2 h)
Suivre une requête authentifiée puis le parcours de connexion :
1. `config/SecurityConfig.java` : chaîne de filtres, `SessionCreationPolicy.STATELESS`, CSRF,
   CORS, règles d'URL, `AuthenticationManager` + `DaoAuthenticationProvider` + `BCryptPasswordEncoder`.
2. `security/JwtAuthenticationFilter.java` → `security/JwtService.java` (HS512, `iss`, `exp`, `jti`).
3. `security/CustomUserDetailsService.java` → `security/UserPrincipal.java` → `security/SecurityUtils.java`.
4. `security/RestAuthenticationEntryPoint.java`, `RestAccessDeniedHandler.java`,
   `SecurityErrorWriter.java` : 401 et 403 au format ProblemDetail.
5. `controller/AuthController.java` → `service/AuthService.java` → `service/RefreshTokenService.java`
   → entité `RefreshToken` : jetons opaques hachés SHA-256, rotation, détection de réutilisation
   (révocation de toutes les sessions), `@Transactional(noRollbackFor = ...)`.
6. RBAC : `security/PermissionCode.java`, `security/RoleName.java`, entités `Role`/`Permission`,
   `UtilisateurService`, `RoleService`, `PermissionService`, leurs contrôleurs, garde-fous
   (dernier administrateur actif, auto-suppression interdite).
7. Synthèse : relire `config/DataSeeder.java` qui relie tout (permissions, rôles, comptes, données).

**Acquis visé** : expliquer la différence jeton d'accès (stateless, court) / jeton de rafraîchissement
(stateful, long, révocable), `hasAuthority` vs `hasRole`, pourquoi CSRF est désactivé sans cookies,
pourquoi un 401 ne doit pas dire si l'email existe.

**Supports** : [`docs/securite.md`](securite.md) (JWT, refresh, RBAC, CORS, garde-fous) et les
diagrammes de séquence de [`docs/modelisation/sequences.md`](modelisation/sequences.md)
(connexion, requête authentifiée, rotation, réutilisation, déconnexion).

### Étape 6 — Erreurs normalisées et observabilité (45 min)
Lire `exception/*` puis `GlobalExceptionHandler.java` en entier :
hiérarchie d'exceptions, mapping exception → code HTTP, `ProblemDetail` + extensions
(`code`, `timestamp`, `requestId`, `erreurs`), journalisation corrélée par `traceId`, aucune fuite
technique en 500. Voir `management.*` (Actuator) et les annotations Swagger (`@Tag`, `@Operation`).

Points d'attention à connaître par cœur :
- `type` est posé explicitement à `about:blank` (Jackson 3 omet les null) ;
- le handler 405 pose l'en-tête `Allow` en plus de `methodesAutorisees` ;
- les 401/403 émis par les filtres passent par `SecurityErrorWriter`, avec le même format.

**Support** : [`docs/erreurs.md`](erreurs.md) (catalogue complet des codes, exemples, absence de
fuite) et la séquence « erreur de validation » dans
[`docs/modelisation/sequences.md`](modelisation/sequences.md).

### Étape 7 — Tests, documentation, production (1 h 30)
Lire et exécuter :
- `src/test/java/.../AbstractIntegrationTest.java` puis une classe au choix
  (`CommandeIntegrationTest` est un bon représentant) : `@SpringBootTest`, `@AutoConfigureMockMvc`,
  `@ActiveProfiles("test")`, `@Transactional`, `viderContexteJpa()`.
- `src/test/resources/application-test.properties` : base dédiée, stockage `target/test-uploads`.
- Lancer la suite : `cmd /c "mvnw.cmd test > target\test.log 2>&1"` → **68 tests, 0 échec**.
- Lire [`docs/journal-de-bord.md`](journal-de-bord.md) (audit, anomalies, corrections, leçons) et
  [`docs/tests-et-qualite.md`](tests-et-qualite.md) (inventaire des tests, pièges `@Transactional`).
- Parcourir la documentation thématique : [`api-endpoints.md`](api-endpoints.md),
  [`fichiers-images.md`](fichiers-images.md), [`architecture.md`](architecture.md),
  [`depannage.md`](depannage.md) et la modélisation [`modelisation/`](modelisation/README.md).
- Profil `prod` : seed désactivé, Swagger désactivé, SQL muet, CORS et secrets par variables
  d'environnement, stockage `/var/lib/demo-rest-api/uploads`.
- Réutiliser le projet : [`docs/guide-reference-futurs-projets.md`](guide-reference-futurs-projets.md)
  (checklist, patrons, anti-patrons, Definition of Done).

**Acquis visé** : pouvoir expliquer comment on prouve qu'une API fonctionne (tests d'intégration,
smoke test, matrice de couverture) et comment on la livre (profils, secrets, sauvegarde).

---

## 4. Comment t'appliquer : la méthode en 5 gestes

Pour **chaque tranche verticale**, fais ces 5 gestes dans l'ordre :

1. **Lire avec une question** : « Quel est le contrat HTTP ? Que se passe-t-il si le client envoie
   une donnée invalide ? Où commence et où finit la transaction ? »
2. **Reformuler** : dessine le trajet (contrôleur → service → repository → table → mapper → réponse)
   et note les noms exacts des méthodes/annotations dans `docs/journal-de-bord.md`.
3. **Exécuter et observer** : lance l'application, appelle l'endpoint (Swagger UI ou `curl`),
   regarde la requête SQL dans les logs, puis la ligne en base avec `psql`.
4. **Casser volontairement** : envoie un JSON invalide, un tri interdit, un id inexistant, un jeton
   expiré, une image de 6 Mo, un fichier texte renommé `.png`… et lis la réponse `ProblemDetail`
   + le `traceId` dans les logs.
5. **Étendre et tester** : ajoute une petite évolution et écris le test d'intégration correspondant.

### Exercices progressifs suggérés
| # | Exercice | Couches touchées |
|---|---|---|
| 1 | Ajouter le filtre `stockMin` sur `GET /api/v1/articles` | `ArticleFilter` → `ArticleSpecifications` → test |
| 2 | Ajouter le tri `stock` sur les articles puis tester un tri interdit (`sort=prix,asc`) | `PageUtils` / liste blanche → réponse 400 `TRI_INVALIDE` |
| 3 | Ajouter une permission `ARTICLE_EXPORT` réservée à `ADMIN` | `PermissionCode` → `RoleName` → contrôleur `@PreAuthorize` → seed → tests 200/403 |
| 4 | Ajouter un champ `codeBarres` unique aux articles | entité → migration `V2__*.sql` → DTO → mapper → service (409 doublon) → test |
| 5 | Provoquer et analyser chaque erreur : 400 validation, 401 sans jeton, 403 `LECTEUR` qui crée, 404, 409 email client en double, 413 image trop lourde, 415 contenu XML | lecture de `GlobalExceptionHandler` et des logs |

### Outils de travail
- **Swagger UI** : `http://localhost:8080/swagger-ui.html` (profil dev) — bouton *Authorize* avec le JWT.
- **Santé** : `http://localhost:8080/actuator/health`.
- **Ligne de commande** : `curl` ou `Invoke-RestMethod` (PowerShell) pour les tests manuels.
- **Base** : `psql -U postgres -d demo_rest_api` (voir [`docs/sql.md`](sql.md) pour les requêtes utiles).
- **Logs** : chaque ligne contient `[traceId]` = en-tête `X-Request-Id` de la réponse.
- **Visualisation** : ouvrir `docs/modelisation/demo-rest-api-uml.drawio` dans draw.io / diagrams.net
  ou consulter les diagrammes Mermaid dans `docs/modelisation/*.md`.

---

## 5. Où nous en sommes exactement (20 décembre 2026)

### Fait et validé à l'exécution
- **Socle** : `pom.xml` (starters Boot 4, jjwt 0.13.0, springdoc 3.2.1, tests modulaires), profils
  `dev` / `prod` / `test`, `AppProperties` validé au démarrage, `.env` ignoré par Git.
- **Base de développement `demo_rest_api`** : sauvegarde préalable hors dépôt, baseline Flyway 0,
  `V1__schema_initial.sql` appliquée sans perte, `ddl-auto=validate` sans erreur, seed idempotent
  (10 articles, 6 clients, 3 commandes, 8 lignes, stocks décrémentés, montants corrects).
- **Base de test `demo_rest_api_test`** : recréée, migrée et seedée par Flyway + `DataSeeder`.
- **Code** : 108 fichiers Java principaux (≈ 6 300 lignes) ; 9 contrôleurs, 45 endpoints
  (41 applicatifs + 4 d'infrastructure) ; 9 services, 8 repositories, 9 entités,
  5 Specifications, 7 mappers, 13 DTO de requête, 5 filtres, 12 DTO de réponse.
- **Sécurité** : JWT HS512, refresh tokens opaques hachés SHA-256 avec rotation et détection de
  réutilisation, RBAC 19 permissions / 3 rôles, garde-fous d'administration, CORS.
- **Erreurs** : `ProblemDetail` RFC 9457 unifié, 20 codes fonctionnels, `X-Request-Id` corrélé
  aux logs, aucune fuite technique.
- **Fichiers** : pipeline complet (magic bytes, UUID, SHA-256, compensation, suppression après
  commit, `inline`/`attachment`), image principale d'article.
- **Tests** : **68 tests, 0 échec, 0 erreur, BUILD SUCCESS** (9 classes exécutables + 1 classe de
  base abstraite, ≈ 3 250 lignes) ; smoke test HTTP **181 vérifications / 181** (hors dépôt).
- **Documentation** : `README.md` + 15 documents dans `docs/` + 8 documents de modélisation dans
  `docs/modelisation/` + classeur `demo-rest-api-uml.drawio`.
- **Nettoyage** : logs temporaires de `target/` supprimés, `uploads/` vide, aucun secret ni
  sauvegarde dans le dépôt, port 8080 libre, application arrêtée.

### Chiffres clés

| Indicateur | Valeur |
|---|---:|
| Endpoints applicatifs | 41 |
| Endpoints d'infrastructure | 4 |
| Permissions / rôles | 19 / 3 |
| Tables / entités JPA | 12 / 9 (+ `BaseEntity`, 2 enums) |
| Tests automatisés | 68 (0 échec) |
| Vérifications smoke test | 181 (0 échec) |
| Lignes de migration `V1` | 361 |
| Documents `docs/` | 15 + 8 UML |

### Pistes ouvertes (non bloquantes)
Voir [`docs/roadmap.md`](roadmap.md) : couverture JaCoCo, tests de contrat OpenAPI, pagination par
curseur, journal d'audit, rate limiting, cache, observabilité, Docker/CI-CD.

---

## 6. Pour continuer

1. **Réviser** : refaire les exercices de la section 4 sur une branche ou une copie.
2. **Explorer la conception** : lire `docs/modelisation/resultats-et-interpretations.md` pour la
   matrice exigence → preuve, puis le diagramme de classes et les séquences.
3. **Étendre proprement** : suivre la Definition of Done de
   [`docs/guide-reference-futurs-projets.md`](guide-reference-futurs-projets.md) (migration `V2`,
   permission, DTO, test, documentation, changelog).
4. **Préparer la production** : relire la checklist de [`docs/roadmap.md`](roadmap.md) section 7
   et [`docs/seed-et-configuration.md`](seed-et-configuration.md) section 2 (variables d'environnement).

> **Comment travailler ensemble** : annonce simplement l'étape ou le domaine que tu veux
> approfondir (« explique-moi `CommandeService` », « montre-moi le diagramme de séquence de
> l'upload », « ajoutons une pagination par curseur »…) et nous le décortiquons fichier par
> fichier, avec schéma, questions de contrôle et exercice pratique.
