# Architecture et décisions de conception

> Ce document décrit l'architecture en couches, l'organisation des paquets, le trajet complet
> d'une requête, les frontières transactionnelles et les décisions structurantes du projet.
> Dernière mise à jour : 20 décembre 2026.

---

## 1. Vue d'ensemble

```mermaid
flowchart LR
    Client["Client HTTP<br/>(navigateur, mobile, Postman)"] --> Filtres["Filtres servlet<br/>RequestIdFilter<br/>JwtAuthenticationFilter<br/>CORS"]
    Filtres --> MVC["Spring MVC<br/>DispatcherServlet<br/>routage + validation"]
    MVC --> Controleurs["Contrôleurs REST<br/>@RestController<br/>@PreAuthorize"]
    Controleurs --> Services["Services<br/>@Transactional<br/>règles métier"]
    Services --> Repositories["Repositories<br/>Spring Data JPA<br/>Specifications / Pageable"]
    Repositories --> JPA["Entités JPA<br/>Hibernate 7"]
    JPA --> PostgreSQL[("PostgreSQL 17<br/>schéma Flyway")]
    Services --> Stockage[("Disque<br/>uploads/")]
    Controleurs --> Mappers["Mappers<br/>entité → DTO record"]
    Mappers --> JSON["Jackson 3<br/>JSON"]
    Services -.->|exceptions| Gestionnaire["GlobalExceptionHandler<br/>ProblemDetail RFC 9457"]
    Filtres -.->|401 / 403| Securite["SecurityErrorWriter<br/>ProblemDetail"]
```

Le projet est une API REST **sans vue serveur** : les contrôleurs renvoient uniquement des DTO
`record`, jamais une entité JPA. La logique métier et les transactions vivent dans les services ;
les repositories ne contiennent que des requêtes.

---

## 2. Organisation des paquets

```text
com.degrace.demo_rest_api
├── DemoRestApiApplication.java      @SpringBootApplication + @ConfigurationPropertiesScan
├── config/                           Configuration transverse
│   ├── AppProperties                 app.* typé et validé au démarrage
│   ├── SecurityConfig                chaîne de filtres, CORS, AuthenticationManager, BCrypt
│   ├── RequestIdFilter               X-Request-Id + MDC traceId
│   ├── JpaAuditingConfig             @CreatedDate/@LastModifiedDate + auditorAware
│   ├── OpenApiConfig                 métadonnées OpenAPI + schéma bearerAuth
│   └── DataSeeder                    seed idempotent (dev/test uniquement)
├── controller/                       9 contrôleurs REST (41 endpoints applicatifs + 4 infrastructure)
├── dto/
│   ├── request/                      13 records d'entrée (validation Jakarta)
│   ├── filter/                       5 objets de filtres de liste
│   └── response/                     12 records de sortie
├── entities/                         9 entités JPA + BaseEntity + 2 enums
├── exception/                        8 exceptions + GlobalExceptionHandler
├── mapper/                           7 mappers statiques (entité ↔ DTO)
├── repository/                       8 interfaces Spring Data JPA
├── security/                         JWT, filtre, UserPrincipal, RBAC, handlers 401/403
├── service/                          9 services métier @Transactional
├── specification/                    5 Specifications + SpecificationUtils
└── util/                             PageUtils, ReponseFichierUtils
```

### Rôle de chaque couche

| Couche | Responsabilité | Ne fait pas |
|---|---|---|
| **Contrôleur** | Routage HTTP, validation (`@Valid`), permissions (`@PreAuthorize`), codes et en-têtes (`Location`) | Pas de logique métier, pas d'accès direct aux repositories, pas d'entité exposée |
| **Service** | Règles métier, orchestration, frontière transactionnelle (`@Transactional`), vérifications d'unicité, stock, fichiers | Pas de HTTP, pas de `ResponseEntity` |
| **Repository** | Requêtes Spring Data, `Specification`, `Pageable`, `@EntityGraph` | Pas de règles métier |
| **Mapper** | Conversion entité → DTO et DTO → entité (manuel, lisible) | Pas d'accès base |
| **Specification** | Prédicats JPA Criteria dynamiques (filtres optionnels) | Pas de pagination ni de tri |
| **DTO** | Contrat public de l'API (`record` immuables) | Pas d'annotations JPA |
| **Exception** | Traduction exception → `ProblemDetail` | Pas de logique métier |

---

## 3. Trajet d'une requête

Exemple : `GET /api/v1/articles?categorie=PAPETERIE&sort=prix,desc&page=0&size=5` avec un JWT.

```text
1. RequestIdFilter
   - lit/génère X-Request-Id, MDC traceId, réponse enrichie de l'en-tête
2. Spring Security (CORS, CSRF désactivé, stateless)
   - JwtAuthenticationFilter : signature/exp/iss, recharge l'utilisateur + rôles + permissions
   - autorise l'URL (anyRequest authenticated)
3. DispatcherServlet → ArticleController.lister
   - @PreAuthorize("hasAuthority('ARTICLE_READ')")
   - liaison de ArticleFilter (@ModelAttribute), page, size, sort (List<String>)
   - validation/typage : catégorie inconnue → BindException → 400
4. ArticleService.lister (@Transactional(readOnly = true))
   - PageUtils.construire : page ≥ 0, size 1..100, liste blanche de tri, normalisation des
     valeurs éclatées par Spring, tri par défaut libelle,asc
   - ArticleSpecifications.avecFiltre : recherche échappée + prédicats optionnels
   - articleRepository.findAll(spec, pageable)
5. Hibernate → PostgreSQL (une requête count + une requête page)
6. PageResponse.depuis(page, ArticleMapper::toResponse) → JSON Jackson 3
7. Réponse 200 avec X-Request-Id ; en cas d'erreur, GlobalExceptionHandler → ProblemDetail
```

### Points de vigilance illustrés par ce trajet

- **Tri** : Spring MVC éclate `sort=prix,desc` en `["prix","desc"]` ; `PageUtils.normaliserTris`
  recolle les paires et valide le champ contre une liste blanche (sinon 500 Hibernate ou fuite de
  modèle). Un tri inconnu donne 400 `TRI_INVALIDE`.
- **Filtres** : les objets `*Filter` sont liés depuis la query string ; une énumération ou un
  nombre invalide produit 400 `VALIDATION_ECHOUEE` avec la carte `erreurs`.
- **Transactions** : `open-in-view=false` ; tout chargement `LAZY` doit avoir lieu dans le service.
  Les réponses sont construites avant la fermeture de la session (mappers appelés dans le service).
- **Lecture seule** : `@Transactional(readOnly = true)` sur les listes/lectures (optimisation
  Hibernate, pas de flush intempestif).

---

## 4. Modèle de données et persistance

### 4.1 Entités

| Entité | Table | Particularités |
|---|---|---|
| `Article` | `article` | `image` `@OneToOne(LAZY)` vers `Fichier`, enum `CategorieArticle`, `@Version` |
| `Client` | `clients` | email unique (unicité applicative insensible à la casse) |
| `Commande` | `commandes` | `@ManyToOne` client, `@OneToMany(cascade=ALL, orphanRemoval=true)` lignes, méthodes `ajouterLigne`, `recalculerMontantTotal` |
| `LigneCommande` | `ligne_commandes` | `@ManyToOne` commande/article, prix unitaire historisé |
| `Fichier` | `fichiers` | métadonnées seulement, contenu sur disque |
| `Utilisateur` | `utilisateurs` | BCrypt, `@ManyToMany` rôles avec `@BatchSize(25)` |
| `Role` | `roles` | `@ManyToMany` permissions avec `@BatchSize(25)` |
| `Permission` | `permissions` | code unique, catégorie |
| `RefreshToken` | `refresh_tokens` | hash SHA-256 unique, `@ManyToOne` utilisateur, `revoque` |

`BaseEntity` (`@MappedSuperclass`) fournit `createdAt`, `updatedAt`, `createdBy`,
`lastModifiedBy` (audit via `@EntityListeners(AuditingEntityListener.class)`) et `version`
(`@Version`, verrouillage optimiste → 409 `CONFLIT_CONCURRENCE`).

### 4.2 Choix JPA

- **`ddl-auto=validate`** : le schéma appartient à Flyway ; Hibernate échoue au démarrage en cas
  d'écart, ce qui détecte immédiatement une migration incomplète.
- **`open-in-view=false`** : pas de session ouverte pendant la sérialisation JSON ; les mappers
  sont exécutés dans la transaction du service.
- **`@EntityGraph`** ciblé (`findByIdAvecImage`, `findDetailleeParId`, `findByEmailAvecDroits`,
  `findAllAvecPermissions`) pour éviter le N+1 sur les relations nécessaires.
- **`@BatchSize(25)`** sur les collections de rôles/permissions pour les listes d'utilisateurs.
- **`@Modifying(flushAutomatically = true)`** pour les mises à jour groupées (révocation de jetons).
- **`Instant` + `TIMESTAMPTZ` + `jdbc.time_zone=UTC`** : cohérence temporelle multi-serveurs.
- **`BigDecimal` + `NUMERIC(12,2)`** pour les montants (jamais `double`).
- **`@Enumerated(EnumType.STRING)`** pour des valeurs lisibles et stables en base.

### 4.3 Spécifications et tri

- `SpecificationUtils.motifContient` : `trim`, minuscules, échappement de `\`, `%`, `_` ;
  `cb.like(cb.lower(...), motif, '\\')` → recherche sûre et insensible à la casse.
- Chaque domaine expose `avecFiltre(filtre)` qui combine des prédicats optionnels avec `AND`.
- `PageUtils.construire` centralise : validation page/taille, liste blanche (nom API → attribut
  JPA), direction `asc`/`desc`, tri multiple, tri par défaut.

---

## 5. Frontières transactionnelles

| Cas | Annotation | Remarque |
|---|---|---|
| Lectures, listes | `@Transactional(readOnly = true)` | Pas de flush, cohérence de lecture |
| Création / modification / suppression | `@Transactional` | Commit en fin de méthode ; rollback sur exception runtime |
| Rotation de refresh token | `@Transactional(noRollbackFor = AuthenticationFailedException.class)` | La révocation doit être validée même si un 401 est levé ensuite |
| Seed | `@Transactional` sur `run` | Une seule transaction pour toutes les données de démonstration |
| Suppression de fichier | `@Transactional` + `afterCommit` | Le binaire n'est supprimé qu'après le commit SQL |

Règles :

- Les contrôleurs ne sont **jamais** transactionnels.
- Un service public = une intention métier = une transaction (pas d'appels entre services qui
  multiplieraient les transactions sans raison ; `CommandeService` et `FichierService` sont
  appelés dans la transaction du service appelant).
- Les exceptions métier (`RuntimeException`) déclenchent le rollback ; les réponses d'erreur sont
  produites après la sortie de la transaction.

---

## 6. Contrats DTO

- **Entrée** : records annotés Jakarta Validation (`@NotBlank`, `@Email`, `@Size`, `@PositiveOrZero`,
  `@DecimalMin`, `@Digits`, `@Min`, `@NotEmpty`, `@NotNull`).
- **Sortie** : records sans annotation, construits par les mappers ; aucun champ sensible
  (`motDePasse`, jetons) n'est exposé.
- **Wrappers pour les booléens optionnels** (`Boolean vip`, `Boolean actif`) à cause de
  `FAIL_ON_NULL_FOR_PRIMITIVES` de Jackson 3.
- **`PageResponse<T>`** : enveloppe stable (`contenu`, `page`, `taille`, `totalElements`,
  `totalPages`, `premiere`, `derniere`, `nombreElements`, `vide`) qui découple le contrat public
  de `org.springframework.data.domain.Page`.
- **Mappers manuels** : pas de MapStruct ; conversion explicite, lisible et testable, avec des
  méthodes `toResponse`, `toEntity`, `appliquer` (mise à jour sans remplacer l'identité).

---

## 7. Configuration et démarrage

- `@SpringBootApplication` + `@ConfigurationPropertiesScan` : `AppProperties` est un bean validé
  (`@Validated`) ; une propriété obligatoire manquante empêche le démarrage (*fail fast*).
- `.env` importé via `spring.config.import=optional:file:.env[.properties]` ; en production, les
  variables d'environnement prennent le relais.
- Flyway s'exécute avant JPA ; `ddl-auto=validate` vérifie ensuite le schéma.
- `DataSeeder` s'exécute après le démarrage du contexte (`CommandLineRunner`), donc après Flyway
  et la validation Hibernate.
- Arrêt propre (`server.shutdown=graceful`) pour terminer les requêtes en cours.

---

## 8. Sécurité et erreurs (vue architecturale)

- La sécurité est **declarative** : règles d'URL dans `SecurityConfig`, permissions fines dans
  les contrôleurs. Aucun contrôle d'accès dispersé dans les services, sauf garde-fous métier
  (auto-suppression, dernier admin).
- Les 401/403 produits par les filtres et ceux produits par `@PreAuthorize` partagent le même
  format JSON (`SecurityErrorWriter` / `GlobalExceptionHandler`).
- Toutes les erreurs passent par un **point unique** (`@RestControllerAdvice`) → pas de fuite,
  codes stables, `requestId` corrélable.
- La traçabilité est transverse (`RequestIdFilter` + MDC) et ne dépend d'aucune couche métier.

---

## 9. Tests et qualité

- Tests d'intégration `@SpringBootTest` + `MockMvc` : contexte complet, vrais filtres, vraie
  sécurité, vraie base `demo_rest_api_test`, transactions annulées.
- Tests unitaires ciblés pour `PageUtils` (logique pure, sans Spring).
- Aucun mock des services dans les tests d'intégration : les scénarios traversent réellement
  contrôleur → service → repository → PostgreSQL.
- Voir [`tests-et-qualite.md`](tests-et-qualite.md).

---

## 10. Décisions structurantes (résumé)

| Décision | Alternative écartée | Raison |
|---|---|---|
| DTO records + mappers manuels | Exposer les entités / MapStruct | Contrat stable, pas de fuite JPA, lisibilité pédagogique |
| Flyway + `validate` | `ddl-auto=update` | Schéma versionné, reproductible, sûr en production |
| Tri sur liste blanche | `Sort` brut depuis les paramètres | Sécurité (pas d'attribut interne exposé), erreurs 400 maîtrisées |
| JWT court + refresh opaque haché | Session serveur / JWT long | Stateless, révocable, limite l'impact d'un vol de jeton |
| Rechargement utilisateur à chaque requête | Rôles figés dans le JWT | Changements de rôle/désactivation immédiats |
| `ProblemDetail` RFC 9457 | Messages d'erreur ad hoc | Format standard, codes stables, corrélation |
| Seed idempotent conditionnel | `data.sql` | Rejouable, respecte les données existantes, jamais en prod |
| Stockage disque + métadonnées | BLOB en base | Base légère, sauvegarde disque séparée, streaming efficace |
| Tests sur base dédiée + rollback | H2 en mémoire | Vraie compatibilité PostgreSQL (types, contraintes, index) |
