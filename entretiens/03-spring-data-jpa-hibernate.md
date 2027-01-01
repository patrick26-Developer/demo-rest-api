# 03 — Spring Data JPA, Hibernate, transactions & SQL

> Le sujet le plus discriminant en entretien backend. Les recruteurs creusent jusqu'à ce que tu dises « je ne sais pas ».
> Objectif : comprendre le **fonctionnement**, pas seulement les annotations.

---

## 1. JPA, Hibernate, Spring Data : les rôles

### Q1. Différence entre JDBC, JPA, Hibernate, Spring Data JPA ?
| Technologie | Rôle |
|---|---|
| **JDBC** | API Java standard d'accès à la base (SQL, `Connection`, `Statement`, `ResultSet`) ; verbeux, mapping manuel |
| **JPA (Jakarta Persistence)** | **Spécification** (interfaces + annotations) de mapping objet-relationnel : `EntityManager`, `@Entity`, `@Transactional` (JTA) ; pas d'implémentation |
| **Hibernate** | **Implémentation** de JPA (la plus courante) ; fournit le moteur ORM, le cache, HQL, `Session`, etc. |
| **Spring Data JPA** | Surcouche **Spring** au-dessus de JPA : génère les implémentations de repositories à partir d'interfaces (`JpaRepository`), requêtes dérivées, pagination, `Specification`, `Example`, projections |
| **JdbcTemplate / Spring Data JDBC** | Alternatives plus simples/sql-first quand on ne veut pas d'ORM complet |

**Piège :** « JPA n'est pas un ORM, c'est une spécification. Hibernate est un ORM qui l'implémente. Spring Data JPA n'est pas un ORM, c'est une couche d'abstraction d'accès aux données au-dessus de JPA. »

### Q2. Qu'est-ce qu'une entité JPA ? Que signifient les annotations de base ?
- `@Entity` : classe persistée, doit avoir un constructeur sans argument (au moins `protected`/`public`), ne pas être `final` (Hibernate peut créer des proxies pour le lazy loading), champs mappés.
- `@Table(name = "...")`, `@Column(name, nullable, unique, length, precision, scale)`, `@Id`, `@GeneratedValue(strategy = ...)`, `@Enumerated(EnumType.STRING)`, `@Temporal` (legacy), `@Lob`, `@Transient` (non persisté), `@Embedded`/`@Embeddable`, `@MappedSuperclass`, `@EntityListeners`.
- `@Id` : identifiant. Stratégies `IDENTITY` (auto-increment DB, `INSERT` immédiat car l'ID est généré par la base), `SEQUENCE` (préférable avec allocationSize, batch), `TABLE`, `AUTO` (défaut ; avec Hibernate moderne = SEQUENCE ou IDENTITY selon dialecte). `UUID` possible (généré Java ou DB).
- `equals`/`hashCode` : avec Hibernate, utiliser l'identifiant avec prudence (un ID null avant persistance), ou une clé métier immuable ; ne pas baser sur tous les champs mutables. Souvent Lombok `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` ou ne pas mettre les entités dans des Sets avant persistance.
- `toString()` : ne pas inclure les relations lazy (déclenche des requêtes / `LazyInitializationException`, boucles infinies) ; logger uniquement l'ID.
- `@Version` : verrouillage optimiste (champ `long`/`int`/`Timestamp`), incrémenté à chaque update ; Hibernate ajoute `WHERE version=?` et lève `OptimisticLockException` (Spring → `OptimisticLockingFailureException`) si 0 ligne modifiée. Ton projet : `BaseEntity` avec `@Version` → 409.

### Q3. Explique le cycle de vie d'une entité JPA.
États :
1. **Transient/New** : objet Java non associé à la persistance (`new`), pas d'ID.
2. **Managed/Persistent** : associé au `EntityManager` (contexte de persistance) ; les modifications sont détectées au **flush** (dirty checking) et génèrent des `UPDATE`.
3. **Detached** : était managed, le contexte est fermé ou `detach()`/`clear()` ; modifications non suivies ; `merge()` pour réattacher.
4. **Removed** : marqué pour suppression (`remove()`), supprimé au flush.

Transitions : `persist()` (transient→managed), `find()`/`getReference()` (managed ou proxy), `merge()` (detached→managed copy), `remove()`, `refresh()`, `detach()`, `clear()`, `flush()`.
- **Dirty checking** : Hibernate compare le snapshot chargé à l'état actuel au flush ; pas besoin de `save()` explicite dans une transaction pour une entité managed (mais `repository.save()` fait `persist` ou `merge`).
- **Flush** : quand ? Avant une requête JPQL sur les tables concernées (auto-flush), avant commit, ou manuellement (`flush()`). `flush()` n'écrit pas en base de façon visible aux autres transactions avant commit ; `FlushModeType` peut être `COMMIT`/`AUTO`.
- **`save()` vs `saveAndFlush()`** : `save` persiste/merge et retourne l'entité, le flush est différé ; `saveAndFlush` force le flush (utile pour déclencher une contrainte ou récupérer un ID immédiat). `save` fait `persist` si `isNew()` (ID null ou `@Version` null selon `Persistable`), sinon `merge` (requête SELECT puis UPDATE).
- **`getOne`/`getReferenceById`** : retourne un **proxy** sans requête immédiate (accès à un champ non-ID → requête ; `EntityNotFoundException` à l'usage si absent). **`findById`** : requête immédiate, `Optional.empty()` si absent.
- **`EntityManager` vs `Session`** : `EntityManager` est l'API JPA, `Session` est l'API Hibernate (extends EntityManager) ; en Spring, injection de `EntityManager` (proxy partagé par thread via `@PersistenceContext`).

### Q4. Explique le contexte de persistance (persistence context / session) et le cache de 1er niveau.
- Le **persistence context** est l'ensemble des entités managed pour une transaction/`EntityManager`. C'est le **cache de 1er niveau** (toujours actif, par session).
- Une même entité chargée deux fois dans la même transaction → même instance Java (identité garantie), pas de 2e requête.
- Il est vidé à la fin de la transaction (sauf transaction longue / OSIV) ; `clear()` le vide.
- Conséquences : dirty checking, écritures regroupées au flush, ordre d'insertion/update contrôlé, mais aussi mémoire qui grossit sur de gros lots (batch/clear), et données potentiellement obsolètes si une autre transaction a modifié la base pendant la tienne.

### Q5. Le cache de 2e niveau et le cache de requêtes ?
- **Cache L2** : partagé entre sessions, optionnel (désactivé par défaut), fournisseurs Ehcache/Redis/Hazelcast/Infinispan ; `@Cacheable` JPA (`@Cache(usage = READ_WRITE)`), stratégies `READ_ONLY`, `NONSTRICT_READ_WRITE`, `READ_WRITE`, `TRANSACTIONAL` ; gère l'invalidation aux updates mais pas les requêtes JPQL par défaut (invalidation du cache requête à configurer). Risques de données périmées et complexité en cluster.
- **Cache de requêtes** : cache les résultats d'une requête JPQL pour des paramètres donnés ; à utiliser avec précaution (invalidation à chaque modification des tables concernées).
- En pratique : préférer un cache applicatif explicite (Spring Cache/Redis) au cache L2 Hibernate, plus prévisible pour l'architecture. Ne pas mettre de cache sur des données critiques sans stratégie d'invalidation.
- Ton projet n'utilise pas de cache L2 ; pistes d'évolution : cache Redis pour les lectures de référentiels, attention à la cohérence.

### Q6. Relations JPA : les annotations et le piège du côté propriétaire.
- `@OneToOne`, `@ManyToOne`, `@OneToMany`, `@ManyToMany`.
- **Côté propriétaire (owning side)** : celui qui possède la colonne de clé étrangère et qui définit le mapping (`@JoinColumn` ou `@JoinTable`). L'autre côté est le côté inverse avec `mappedBy = "nomDuChamp"` — **pas de colonne supplémentaire**, simple reflet en mémoire.
- ⚠️ Si on ne met à jour que le côté inverse (`mappedBy`), **la base n'est pas mise à jour** (pas de SQL). Solution : méthode utilitaire qui met à jour les deux côtés (`commande.ajouterLigne(ligne)` fait `ligne.setCommande(this)` + `this.lignes.add(ligne)`), ou `mappedBy` seulement pour la lecture.
- `@JoinColumn` sur `@OneToOne`/`@ManyToOne` ; `@JoinTable` pour `@ManyToMany` ; `@OrderBy`/`@OrderColumn` pour l'ordre des collections ; `Set` vs `List` (avec `@OneToMany` + `List`, utiliser `@OrderColumn` ou `LinkedHashSet` pour éviter les problèmes de performance).
- **Cascade** : `PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`, `ALL`. À utiliser avec discernement : `CascadeType.REMOVE` sur une relation `@ManyToOne` peut supprimer des données partagées (rarement voulu). `orphanRemoval = true` supprime l'enfant quand on le retire de la collection (et `CascadeType.ALL` / `PERSIST`/`MERGE` sur le parent). Ton projet : `Commande` → `@OneToMany(cascade = ALL, orphanRemoval = true)` lignes.
- `@ManyToMany` : table de jointure, attention aux `Set` et au chargement ; souvent préférable de modéliser une entité d'association si la relation porte des attributs.
- **`equals`/`hashCode`** : attention aux entités avec collections/relations lazy.

### Q7. Fetch types `LAZY` vs `EAGER` : que choisir ?
- **`@ManyToOne`/`@OneToOne`** : `EAGER` par défaut en JPA — ⚠️ souvent une mauvaise idée en pratique : forcer `LAZY` (`fetch = FetchType.LAZY`) pour éviter les jointures inutiles et le sur-chargement.
- **`@OneToMany`/`@ManyToMany`** : `LAZY` par défaut — bon défaut.
- `LAZY` = proxy/collection non initialisée ; accès hors session → `LazyInitializationException` ; accès dans la boucle → **N+1**.
- `EAGER` = jointure ou requête secondaire immédiate ; peut créer des jointures énormes et des `MultipleBagFetchException` si plusieurs collections `List` fetchées en même temps.
- Bonne pratique : tout en `LAZY` par défaut, puis **charger explicitement** ce dont le cas d'usage a besoin (`@EntityGraph`/`join fetch`/DTO projection). Ne pas répondre « EAGER partout pour éviter les erreurs » : c'est un anti-pattern.

---

## 2. Performance : N+1, requêtes, projections

### Q8. Qu'est-ce que le problème N+1 ? Comment le détecter et le corriger ?
**Définition :** une requête initiale charge N entités, puis pour chaque entité une requête supplémentaire est déclenchée (souvent pour une relation `LAZY` ou un `@ManyToOne` EAGER mal géré) → 1 + N requêtes.

Exemple : 100 commandes chargées, puis `commande.getClient().getNom()` dans la boucle → 1 requête commandes + 100 requêtes clients.

Détection : activer les statistiques Hibernate (`hibernate.generate_statistics=true`), logs SQL (`spring.jpa.show-sql` en dev, `logging.level.org.hibernate.SQL=DEBUG` + binder), p6spy/datasource-proxy, Micrometer, revue des logs ; en test, compter les requêtes (Hibernate `Statistics`/assertions).

Solutions :
1. **`@EntityGraph`** sur la méthode repository (ton projet : `findByIdAvecImage`, `findDetailleeParId`, `findByEmailAvecDroits`, `findAllAvecPermissions`) — charge la relation en une jointure/requête secondaire.
2. **`JOIN FETCH`** en JPQL : `select c from Commande c join fetch c.client where ...` — attention : pagination avec `join fetch` sur collection → Hibernate pagine en mémoire (`HHH000104: firstResult/maxResults specified with collection fetch; applying in memory`) → dangereux sur gros volumes. Utiliser `@BatchSize` ou une requête d'IDs + seconde requête.
3. **`@BatchSize(25)`** sur la collection/entité : charge les associations par lots (`IN (...)`), moins de requêtes sans jointure (ton projet sur rôles/permissions).
4. **`@Fetch(FetchMode.SUBSELECT)`** : charge toutes les collections en une sous-requête.
5. **DTO projections** (`interface`/`record` constructor expression `select new ...`) : ne charger que les colonnes utiles, une seule requête, pas d'entité gérée.
6. **`hibernate.default_batch_fetch_size`** global (ex. 20–50).
7. Repenser le cas d'usage (vue en 2 requêtes : entités + données liées par `IN`).

⚠️ `join fetch` + plusieurs collections `List` → `MultipleBagFetchException` (utiliser `Set` ou split en plusieurs requêtes). `distinct` nécessaire avec `join fetch` sur collection pour dédupliquer.

### Q9. Qu'est-ce que le problème du `LazyInitializationException` ? Lié à OSIV ?
- L'exception survient quand on accède à une association/collection `LAZY` alors que le **contexte de persistance est fermé** (après la transaction du service, dans le contrôleur ou pendant la sérialisation Jackson).
- **OSIV (Open Session In View)** : Spring Boot active `spring.jpa.open-in-view=true` par défaut → garde le `EntityManager` ouvert pendant toute la requête HTTP (jusqu'à la sérialisation). Ça masque les erreurs de chargement, mais :
  - garde une **connexion du pool** pendant toute la requête (y compris attente réseau client, sérialisation lente) → épuisement du pool ;
  - les accès lazy pendant la sérialisation déclenchent des requêtes cachées impossibles à contrôler ;
  - la transaction peut être terminée mais la session reste ouverte → comportements subtils.
- Ton projet met `spring.jpa.open-in-view=false` → tout chargement lazy doit être fait dans le service (`@Transactional`), les mappers sont appelés dans la transaction et renvoient des DTO.
- Bonne réponse entretien : « Désactiver OSIV, mapper dans le service avec les données nécessaires (`EntityGraph`/projection) ; l'exception doit être une erreur de conception, pas un problème à masquer. »

### Q10. Que sont les projections Spring Data ? DTO vs interface vs entité.
- **Entité** : complète, gérée, dirty checking — à éviter pour la lecture API.
- **Projection d'interface** (fermée : accesseurs simples ; ouverte : SpEL `@Value` — attention perf/sécurité) : Spring Data génère un proxy ; pratique mais peut déclencher des chargements inattendus. Ex : `interface ArticleSummary { Long getId(); String getLibelle(); }`.
- **Projection DTO** : `record ArticleSummaryDto(Long id, String libelle, BigDecimal prix)` ; requêtes JPQL `select new com...ArticleSummaryDto(a.id, a.libelle, a.prix) from Article a` ou `@Query` native ; plus performant et explicite (contrat). `@EntityGraph` + DTO projection : attention aux champs non chargés.
- **Projection dynamique** (`Class<T> type` param du repository) : souplesse avec couplage.
- **Ton projet** : les entités ne sortent jamais ; mappers manuels entité → DTO records. Pour les lectures lourdes/listes, une projection DTO directe en JPQL serait une optimisation possible (discuter du compromis).

### Q11. Spring Data JPA : comment fonctionnent les repositories et les requêtes dérivées ?
- Interface qui étend `JpaRepository<T, ID>` (ou `CrudRepository`, `PagingAndSortingRepository`, `JpaSpecificationExecutor`).
- Spring Data génère un proxy à l'exécution ; chaque méthode est analysée par nom (`findByEmailIgnoreCase`, `findByStatutAndClientId`, `existsByEmail`, `countByCategorie`, `deleteBy...`, `findTop10ByOrderByDateCreationDesc`, `@Query` si trop complexe).
- `@Query` (JPQL ou `nativeQuery=true`) avec paramètres nommés (`:email`) ou positionnels ; `@Param` ; `@Modifying` (+ `clearAutomatically`/`flushAutomatically`) pour UPDATE/DELETE ; attention aux mises à jour en masse qui contournent le contexte de persistance (entités en cache obsolètes → `clearAutomatically=true`).
- `@Transactional` sur les méthodes de repository : les méthodes CrudRepository sont déjà transactionnelles (lecture `readOnly=true` pour les getters, écriture pour save/delete) ; `@Modifying` en requête custom nécessite `@Transactional`.
- **`findAll(Specification, Pageable)`** : voir Q13.
- Limites : requêtes dérivées trop longues = illisibles → `@Query` ; `findAll()` non paginé sur grosse table = danger ; les noms de méthodes avec `In`, `Between`, `Like`, `IsNull`, `IgnoreCase`, `OrderBy` sont générés, attention aux jointures implicites (`findByClientNom` crée une jointure).
- `deleteAll()` en JPA fait des SELECT + DELETE un par un ; `deleteAllInBatch()` fait un DELETE bulk (mais ne déclenche pas les callbacks/cascades JPA).

### Q12. Qu'est-ce qu'une `Specification` JPA et quand l'utiliser ?
`Specification<T>` (Spring Data JPA) encapsule un `Predicate` construit avec le **Criteria API** (`CriteriaBuilder`, `Root<T>`, `Join`, `Path`). Permet des filtres dynamiques combinés avec `AND`/`OR` selon les paramètres présents.
```java
public static Specification<Article> avecFiltre(ArticleFilter f) {
    return (root, query, cb) -> {
        List<Predicate> predicates = new ArrayList<>();
        if (f.categorie() != null) predicates.add(cb.equal(root.get("categorie"), f.categorie()));
        if (f.recherche() != null) {
            String motif = "%" + SpecificationUtils.echapper(f.recherche().trim().toLowerCase()) + "%";
            predicates.add(cb.like(cb.lower(root.get("libelle")), motif, '\\'));
        }
        return cb.and(predicates.toArray(new Predicate[0]));
    };
}
```
- Avantages : type-safe, dynamique, réutilisable, combinable (`and`, `or`, `not`), compatible `Pageable` et `JpaSpecificationExecutor`.
- Pièges : `root.get("relation.champ")` crée des jointures implicites ; utiliser `root.join("relation", JoinType.LEFT)` et vérifier le `count` query ; `query.distinct(true)` si jointure sur collection ; échapper `%`/`_` dans `LIKE` ; éviter les filtres non indexés sur grosses tables ; `Specification.where(null)` déprécié/remplacé par `Specification.unrestricted()` selon versions.
- Alternatives : QueryDSL (plus puissant, types générés), Criteria manuel, JPQL dynamique avec `@Query` (pas dynamique par nature), `ExampleMatcher` (limité, pas de portée de jointures). En entretien : expliquer pourquoi ton projet a choisi `Specification` (pas de génération de code, standard Spring Data, filtres optionnels).

### Q13. Pagination et tri avec Spring Data : comment ça marche ?
- `Pageable` (`PageRequest.of(page, size, Sort)`), retour `Page<T>` (total + contenu, déclenche une requête `count`), `Slice<T>` (pas de count, savoir s'il y a une page suivante), `List<T>` avec `Pageable` (pas de total).
- `Page` : `getContent()`, `getTotalElements()`, `getTotalPages()`, `getNumber()`, `getSize()`, `hasNext()` ; `PageImpl`, `Pageable.unpaged()`.
- Spring Data applique tri/pagination en JPQL/SQL, **sauf** avec `join fetch` sur collection → pagination en mémoire (voir Q8). Solutions : `@EntityGraph` (Hibernate applique pagination via requête secondaire pour collection), `@BatchSize`, ou deux requêtes (IDs paginés puis fetch).
- Tri : `Sort.by("prix").descending()`, plusieurs critères ; **toujours valider** les noms de champs contre une liste blanche (sinon 500 ou fuite de modèle) — ton `PageUtils`. Spring éclate `sort=prix,desc` en liste `["prix","desc"]` via `@RequestParam List<String> sort` : il faut recoller les paires.
- **`PageResponse<T>`** (ton projet) découple le contrat API de `Page` de Spring (stable, documenté, pas de sérialisation de `PageImpl` qui change selon versions) ; avantage aussi pour OpenAPI.
- Grosses tables : `count(*)` peut être très coûteux ; utiliser `Slice`/`hasNext` ou pagination par curseur ; index sur les colonnes de tri/filtre.

### Q14. Comment optimiser une requête SQL lente ? (méthode + PostgreSQL)
1. **Reproduire** et mesurer : logs SQL + temps, `EXPLAIN (ANALYZE, BUFFERS)` en PostgreSQL.
2. Lire le plan : `Seq Scan` sur grosse table → index manquant ou filtre non sélectif ; `Nested Loop` avec beaucoup de lignes ; `Sort` coûteux ; `Rows Removed by Filter` élevé ; estimations vs réel (statistiques obsolètes → `ANALYZE`).
3. **Index** : B-tree pour `=`, `<`, `>`, `BETWEEN`, `ORDER BY`, `IN` ; index composites (ordre des colonnes : égalité d'abord, puis plage/tri) ; index partiels (`WHERE actif`), expressions (`lower(email)` pour recherche insensible à la casse), GIN pour JSONB/tableaux/recherche plein texte (`pg_trgm` pour `LIKE '%...%'`), BRIN pour très grosses tables append-only, HNSW/ivfflat pour vecteurs (pgvector).
4. **Requête** : sélectionner seulement les colonnes nécessaires, éviter `SELECT *`, limiter les jointures inutiles, `EXISTS` vs `IN` (attention aux NULL), `UNION ALL` vs `UNION`, éviter les fonctions sur colonne indexée (`WHERE lower(col)=...` sans index d'expression), `LIMIT` avec tri indexé, `count` exact évité si possible.
5. **Schéma** : types adaptés (`BIGINT` vs `INT`, `TIMESTAMPTZ`, `NUMERIC` pour montants), normalisation vs dénormalisation réfléchie, partitionnement (par date/tenant) sur très grosses tables, index de couverture (`INCLUDE`).
6. **Accès** : N+1, pool Hikari, fetch size/batch, cache si pertinent, pagination par curseur.
7. **Maintenance** : `ANALYZE`/autovacuum, bloat, index inutilisés (`pg_stat_user_indexes`), surveillance lente (`pg_stat_statements`).
8. **Côté JPA** : `@EntityGraph`/projection, éviter EAGER, `hibernate.jdbc.batch_size`, `order_inserts`/`order_updates` pour batching, désactiver `show-sql` en prod.

### Q15. Qu'est-ce que le batching Hibernate ? Comment configurer ?
- Regrouper plusieurs `INSERT`/`UPDATE` en paquets JDBC (`addBatch`/`executeBatch`) pour réduire les allers-retours réseau.
- Config : `hibernate.jdbc.batch_size=30`, `hibernate.order_inserts=true`, `hibernate.order_updates=true`, `hibernate.batch_versioned_data=true` (si `@Version`) ; pour `IDENTITY` le batching des inserts est **impossible** (la base génère l'ID à chaque ligne) → préférer `SEQUENCE` avec `allocationSize` (pool d'IDs) pour les insertions en masse.
- Penser à `flush()`/`clear()` périodiquement dans les traitements de masse pour éviter la croissance du persistence context (sinon OOM et dirty checking coûteux) ; ou `JdbcTemplate`/batch SQL pour la vraie perf de masse.

---

## 3. Transactions

### Q16. Qu'est-ce qu'une transaction ACID ?
- **Atomicité** : tout ou rien (commit/rollback).
- **Cohérence** : respecte les contraintes/intégrité (passage d'un état valide à un autre).
- **Isolation** : les transactions concurrentes ne se perturbent pas selon le niveau d'isolation.
- **Durabilité** : une fois commitée, survit à un crash (WAL, fsync en PostgreSQL).
En Java/Spring : `@Transactional` (Spring TX) délègue au `PlatformTransactionManager` (`JpaTransactionManager`/`DataSourceTransactionManager`/`JtaTransactionManager`). La transaction est liée au thread (`ThreadLocal`).

### Q17. `@Transactional` : attributs principaux et règles de rollback.
- `propagation`, `isolation`, `readOnly`, `timeout`, `rollbackFor`/`noRollbackFor`, `rollbackForClassName`.
- Rollback par défaut : `RuntimeException` et `Error` ; **pas** les exceptions checked (sauf `rollbackFor = Exception.class`).
- `readOnly=true` : optimisations Hibernate (pas de dirty checking/flush, `FlushMode.MANUAL`), utile pour lectures ; ne **garantit pas** l'absence d'écriture (ce n'est pas un garde-fou), et certains SGBD routent vers un replica.
- `timeout` : en secondes, annule (rollback) si dépassé (attention : timeout local, pas magique).
- Ton projet : lectures `@Transactional(readOnly=true)`, écritures `@Transactional`, rotation refresh token `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que la révocation en masse soit commitée même si l'erreur 401 est levée.

### Q18. Pièges `@Transactional` (la question préférée des recruteurs).
1. **Auto-invocation** : `this.methode()` ne traverse pas le proxy → annotation ignorée. (Solution : autre bean, `TransactionTemplate`, `AopContext`.)
2. **Méthode private/final/static** : non interceptée.
3. **Classe non gérée** (`new`) : pas de proxy.
4. **Exception checked avalée** → pas de rollback ; `catch` qui ne relance pas → commit partiel.
5. **Exception dans un thread/future** : la transaction est liée au thread ; le rollback dans un autre thread n'annule pas la transaction principale.
6. **`@Transactional` sur contrôleur** : mauvaise frontière.
7. **Transaction trop longue** : connexions retenues, locks, timeouts ; les appels HTTP/IO ne doivent pas être dans la transaction.
8. **`REQUIRES_NEW`** : peut deadlocker si la transaction externe tient un verrou sur la même ligne ; la transaction interne ne voit pas les modifications non commitées de l'externe.
9. **`open-in-view`** : garde la session ouverte hors transaction → mauvaises pratiques masquées.
10. **Lazy loading dans une boucle sans EntityGraph** : N+1 à l'intérieur de la transaction, silencieux.
11. **`readOnly` puis écriture** : pas de flush ou comportement inattendu selon le provider.
12. **Tests `@Transactional`** : le test rollback à la fin ; les appels HTTP réels (`TestRestTemplate`/`RANDOM_PORT`) sont dans un autre thread → ne voient pas les données non commitées ; `MockMvc` oui (même thread). Voir fichier 09.
13. **Plusieurs `PlatformTransactionManager`** (JPA + JMS) : `@Transactional("nomManager")` explicite, sinon ambiguïté.
14. **Evénements** : `@EventListener` synchrone s'exécute dans la transaction ; `@TransactionalEventListener(AFTER_COMMIT)` évite d'agir sur un rollback, mais si l'écouteur échoue après commit, la transaction métier n'est pas annulée → utiliser outbox/retry.

### Q19. Propagation `REQUIRED` vs `REQUIRES_NEW` : exemple concret.
- `REQUIRED` : le service A `@Transactional` appelle le service B `@Transactional` → B rejoint la transaction de A ; si B lève une RuntimeException, **tout** rollback (A et B), même si A catch (si l'exception a traversé le proxy de B, le rollback-only est marqué ; un commit ensuite lève `UnexpectedRollbackException`).
- `REQUIRES_NEW` : B ouvre sa propre transaction ; si A rollback, les écritures de B restent commitées (utile pour audit/log d'erreur), mais B ne voit pas les données non commitées de A ; attention aux deadlocks et à la cohérence métier.
- `NESTED` : savepoint ; rollback de B seul possible (si l'exception est gérée), A peut continuer ; support JDBC (pas JTA).
- `MANDATORY` : B exige une tx (sinon `IllegalTransactionStateException`) ; `NEVER` l'inverse.

### Q20. Comment gérer un rollback partiel / une transaction longue ?
- Découper en plusieurs transactions indépendantes (`REQUIRES_NEW` ou appels via un autre bean) pour les étapes qui doivent survivre.
- `TransactionTemplate` pour un contrôle programmatique (`execute(status -> { ... status.setRollbackOnly(); })`).
- **Outbox pattern** pour fiabiliser l'envoi d'événements : écrire l'événement dans la même transaction que la donnée métier, puis un relais publie vers Kafka et marque comme envoyé. Évite le double write problème (DB commit + broker publish).
- `@TransactionalEventListener(phase = AFTER_COMMIT)` pour les effets post-commit ; pour la suppression de fichier disque (ton projet), supprimer seulement après commit, avec risque d'orphelin à nettoyer si échec.
- **Saga** pour les transactions distribuées (fichier 06).

### Q21. Verrouillage optimiste vs pessimiste.
| | Optimiste (`@Version`) | Pessimiste (`PESSIMISTIC_WRITE`/`_READ`, `SELECT ... FOR UPDATE`) |
|---|---|---|
| Principe | Pas de verrou en base ; on détecte le conflit au commit via la version | Verrou en base pendant la transaction |
| Concurrence | Bonne (lecture libre) | Bloque les autres transactions sur la ligne |
| Conflit | `OptimisticLockException` → retry ou 409 | Attente/timeout/deadlock |
| Usage | Modifications rares conflictuelles (formulaires, CRUD) | Sections critiques courtes (décrément stock, séquence) |
| Inconvénients | Nécessite de gérer le retry/échec, pas de garantie de succès | Blocages, deadlocks, transactions courtes obligatoires |

Bonnes pratiques : transactions courtes, ordonner les accès aux lignes pour éviter les deadlocks, retenter les échecs optimistes avec limite, ne pas faire d'appels réseau sous verrou, `@Lock(LockModeType.PESSIMISTIC_WRITE)` avec `@Query` + `@Transactional`. Pour un compteur/stock, une mise à jour atomique SQL conditionnelle (`UPDATE ... WHERE quantite >= :qte`) est souvent plus simple et robuste qu'un verrou explicite.

### Q22. Requêtes en lecture seule, réplicas, cohérence de lecture.
- `@Transactional(readOnly = true)` + `AbstractRoutingDataSource` ou configuration multi-datasource pour router vers un réplica en lecture.
- Réplication asynchrone → **lag de réplication** : lire immédiatement après écriture sur un réplica peut renvoyer une donnée périmée. Pour les opérations « lire après écrire », forcer la lecture sur le primaire ou utiliser une session sticky/consistency token.
- Attention aux transactions qui écrivent puis lisent via un réplica si le routing est par méthode.

### Q23. Qu'est-ce que `@EntityListeners` / l'auditing Spring Data ?
- `AuditingEntityListener` avec `@CreatedDate`, `@LastModifiedDate`, `@CreatedBy`, `@LastModifiedBy` ; activer `@EnableJpaAuditing` + bean `AuditorAware<...>` (ton projet : `JpaAuditingConfig`, `BaseEntity`).
- `@MappedSuperclass` pour les champs communs (audit, version, id).
- Alternative : Hibernate Envers pour l'historisation complète (tables `_aud`), plus lourd ; ou triggers DB.
- Pièges : l'audit `@CreatedDate` se remplit au `persist`/flush ; en mise à jour groupée (`@Modifying`), les listeners ne s'appliquent pas → mettre `updatedAt` dans la requête. Horloge : `Instant` UTC.

### Q24. Migration de schéma : Flyway vs Liquibase, `ddl-auto`.
- **Flyway** : migrations SQL versionnées (`V1__init.sql`, `V2__ajout_colonne.sql`), simples, SQL natif maîtrisé ; table `flyway_schema_history` avec checksums ; `validate` détecte les fichiers modifiés après application (ne jamais modifier une migration appliquée → nouvelle migration).
- **Liquibase** : changelogs XML/YAML/JSON/SQL, abstractions de dialectes, rollback intégré, plus adapté multi-SGBD.
- **`ddl-auto`** : `none`/`validate` en prod ; `update` pratique en dev mais dangereux (pas de revue, pas de rollback, peut échouer/dériver), `create`/`create-drop` pour tests éphémères.
- Ton projet : Flyway source de vérité + `ddl-auto=validate` (Hibernate échoue au démarrage si écart) + `baseline-on-migrate` pour base existante + `clean-disabled=true` (ne jamais laisser Flyway clean en prod).
- Bonnes pratiques migrations : additives et rétrocompatibles (expand-contract) pour des déploiements zero-downtime : ajouter colonne nullable → backfill → code lit les deux → basculer → supprimer l'ancienne ; index `CONCURRENTLY` en PostgreSQL pour éviter les locks longs ; migrer séparément du déploiement applicatif si besoin.

### Q25. Que faire des données de seed / initialisation ?
- En dev/test : `CommandLineRunner`/`ApplicationRunner` idempotent (ton `DataSeeder` : vérifie l'existence avant de créer, activé par `app.seed.enabled`, jamais en prod), ou migrations de données dédiées, ou `data.sql` (simple mais non idempotent/rejouable, à éviter en prod).
- En prod : créer les données de référence via migrations versionnées ou procédure d'admin ; ne jamais exécuter un seed de démo.
- Attention aux mots de passe de démo : jamais en prod ; génération de secrets, hash BCrypt.

---

## 4. Pool, persistance et SQL utile

### Q26. HikariCP : que configurer et comment dimensionner le pool ?
- Pool de connexions JDBC par défaut dans Spring Boot (`spring.datasource.hikari.*`).
- Paramètres clés : `maximum-pool-size` (défaut 10), `minimum-idle` (= max par défaut), `connection-timeout` (30s), `idle-timeout`, `max-lifetime` (30 min, doit être **inférieur** au timeout côté DB/proxy), `leak-detection-threshold` (alerte sur connexions non rendues), `validation-timeout`, `auto-commit`.
- **Dimensionnement** : formule indicative de Hikari/PostgreSQL : `connections = ((core_count * 2) + effective_spindle_count)` par pool — en pratique, un pool **petit** (10–20) suffit souvent ; multiplier les instances d'app → multiplier par le nombre d'instances et vérifier `max_connections` PostgreSQL. Un pool trop grand empire la contention DB. Prévoir des pools séparés si plusieurs datasources.
- **Épuisement du pool** : cause = transactions longues, appels réseau dans une transaction, fuite de connexion (pas de fermeture), OSIV, requêtes lentes, deadlocks. Symptômes : timeout d'acquisition (`HikariPool-1 - Connection is not available, request timed out`), latence qui explose. Diagnostic : métriques Hikari (`hikaricp.connections.*` via Micrometer), thread dump (threads bloqués sur `getConnection`), logs SQL lents.
- **Requêtes préparées** : `data-source-properties.cachePrepStmts=true`, `prepStmtCacheSize`, `prepStmtCacheSqlLimit` (driver PostgreSQL) ; Hikari n'a pas de cache de statements lui-même.

### Q27. SQL/PostgreSQL : les questions classiques.
- **Clés** : primaire (unique, non null), étrangère (intégrité référentielle, `ON DELETE CASCADE/SET NULL/RESTRICT`), unique, composite.
- **Index** : accélèrent lectures/filtres/tri/jointures, ralentissent écritures et prennent de l'espace ; B-tree par défaut ; comprendre quand un index n'est **pas** utilisé (fonction sur colonne, `LIKE '%x'`, faible sélectivité, petite table, type incompatible, statistiques périmées).
- **Jointures** : `INNER` (intersection), `LEFT` (toutes lignes gauche + match droite ou NULL), `RIGHT`, `FULL OUTER`, `CROSS` (produit cartésien), auto-jointure. Piège : filtre sur table de droite dans `WHERE` après `LEFT JOIN` → transforme en INNER (mettre la condition dans `ON`, ou `IS NULL` pour anti-jointure).
- **NULL** : `NULL = NULL` n'est pas vrai → `IS NULL` ; `COUNT(col)` ignore les NULL, `COUNT(*)` non ; `NOT IN` avec NULL renvoie vide ; fonctions `COALESCE`/`NULLIF`.
- **GROUP BY / HAVING** : agrégats (`COUNT`, `SUM`, `AVG`, `MIN`, `MAX`) ; `WHERE` filtre avant agrégation, `HAVING` après ; depuis PostgreSQL, `GROUP BY` peut utiliser la clé primaire pour les colonnes dépendantes ; attention aux colonnes non agrégées.
- **Fenêtres** : `ROW_NUMBER()`, `RANK()`, `DENSE_RANK()`, `LAG()`, `LEAD()`, `SUM() OVER (PARTITION BY ... ORDER BY ...)` — top N par groupe, cumuls, écarts. Voir exercices dans le fichier 11.
- **CTE / `WITH`** : lisibilité, récursif (`WITH RECURSIVE` pour arbres/graphes), `MATERIALIZED`/`NOT MATERIALIZED` (PostgreSQL 12+). Attention aux `MATERIALIZED` sur grosses données.
- **Transactions PostgreSQL** : MVCC, `VACUUM`/`autovacuum`, WAL, `SERIALIZABLE` (SSI), `SELECT FOR UPDATE`, `SKIP LOCKED` (file de jobs), `ON CONFLICT DO NOTHING/UPDATE` (upsert), `RETURNING`.
- **JSONB** : stockage/document, opérateurs `->`, `->>`, `@>`, index GIN ; ni normalisé ni typé → à utiliser quand le schéma est vraiment flexible, pas pour éviter de modéliser.
- **Vues / vues matérialisées** : `CREATE MATERIALIZED VIEW` + `REFRESH` (pas automatique) pour agrégats coûteux ; vues simples pour abstraction.
- **Partitionnement** : `PARTITION BY RANGE` (dates), `LIST` (pays/tenant), `HASH` ; utile au-delà de dizaines de millions de lignes ; index locaux, attention aux contraintes globales et au nombre de partitions.
- **Réplication / HA** : streaming replication (primaire → réplicas en lecture, async/sync), failover (Patroni), PITR (WAL archive + backup), sauvegardes testées.
- **Sharding** : partitionnement horizontal across instances (application/Citus) — complexité forte, à éviter sauf contrainte de taille/écriture.

### Q28. SQL vs NoSQL : comment choisir ? Cite des types de bases.
- **Relationnel** : schéma fort, jointures, contraintes ACID, transactions multi-lignes, cohérence ; idéal pour transactions métier (commandes, paiements, utilisateurs).
- **Document (MongoDB, DocumentDB)** : documents JSON flexibles, dénormalisation, scaling horizontal ; bon pour catalogues hétérogènes, contenus, prototypage.
- **Clé-valeur (Redis, DynamoDB)** : très rapide, cache, sessions, compteurs, files simples ; pas de requêtes complexes.
- **Colonne large (Cassandra, HBase)** : écritures massives, séries temporelles, IoT ; modèle de requêtes-first, cohérence réglable.
- **Graphe (Neo4j)** : relations complexes, recommandations, détection de fraude.
- **Recherche (Elasticsearch/OpenSearch)** : recherche plein texte, facettes, logs ; index secondaire, pas source de vérité.
- **Time-series (InfluxDB, TimescaleDB)**, **vecteurs (pgvector, Milvus)**.
Critères : besoin de transactions/cohérence, modèle de lecture/écriture, volume, échelle, latence, compétences, coût opérationnel. Réponse attendue : « Je choisis d'abord selon le domaine et les requêtes ; le relationnel reste le défaut ; NoSQL si un besoin précis (échelle horizontale, flexibilité, volume) le justifie, en acceptant les compromis. » Piège : « NoSQL est plus rapide » est faux en général (souvent plus simple à scaler, mais perte de jointures/transaction/contraintes).

### Q29. Problèmes de concurrence classiques et solutions.
- **Two users update same row** → verrou optimiste + 409/retry, ou verrou pessimiste court.
- **Overselling stock** → `UPDATE ... SET stock = stock - 1 WHERE id = ? AND stock >= 1` (atomique, vérifie rows affected) ou `SELECT FOR UPDATE` + transaction courte ; ne pas faire lire-modifier-écrire en Java sans protection.
- **Double soumission (double-clic, retry réseau)** → idempotency key (`UNIQUE` sur clé), token à usage unique, contrainte unique métier, redirection PRG côté web.
- **Deadlock** → ordre constant des mises à jour, transactions courtes, niveau d'isolation adapté, retry sur deadlock (PostgreSQL annule une des transactions avec erreur 40P01) ; analyser `pg_stat_activity`/logs.
- **Lost update** → verrou optimiste ou SQL atomique (`SET compteur = compteur + 1`).
- **Race sur unicité email** → contrainte `UNIQUE` en base + traduction en 409 ; le `existsByEmail` seul ne suffit pas.

### Q30. Les pièges JPA/Hibernate prêts à tomber en entretien.
1. **`save()` sur entité détachée** : fait un `merge` → SELECT puis UPDATE ; un `persist` sur une entité avec ID lève une exception/détachement. Ne pas confondre.
2. **`@GeneratedValue(strategy = IDENTITY)`** : empêche le batching des inserts ; `saveAll` en boucle ne fait pas magiquement du batch.
3. **Entité dans `Set`/`HashMap` avant persistance** : `hashCode` basé sur ID null → comportement incohérent après génération d'ID ; utiliser une clé stable/clé métier.
4. **`@Transactional` sur une méthode appelée depuis le même bean** : ignoré (voir Q18).
5. **`open-in-view=true`** : masque les problèmes, garde la connexion (voir Q9).
6. **Requêtes `@Modifying`** sans `@Transactional` → exception ; sans `clearAutomatically` → entités en cache obsolètes.
7. **`@Query` avec `nativeQuery=true`** : attention aux noms de colonnes, au mapping (`Object[]`/interface), au portage multi-SGBD, aux injections si concaténation.
8. **`List` vs `Set` avec `@OneToMany`** : `List` + `join fetch` multiple → `MultipleBagFetchException` ; collections `Set` + `equals`/`hashCode` mal définis → doublons/erreurs.
9. **Cascade `REMOVE` sur `@ManyToOne`** : peut supprimer des entités partagées ; préférer `orphanRemoval` sur le parent.
10. **Champs `final`/`transient`** : Hibernate a besoin de constructeur no-arg et d'accès (proxy) ; records Java **ne sont pas des entités JPA** (pas de setters/no-arg, immuables).
11. **`@Enumerated(EnumType.ORDINAL)`** : casse si on réordonne/ajoute l'enum → toujours `STRING` (ton projet).
12. **Montants en `double`/`float`** : jamais → `BigDecimal` + `NUMERIC` (ton projet).
13. **`LocalDateTime` sans fuseau pour un instant global** : préférer `Instant`/`OffsetDateTime`, stocker UTC.
14. **Requête `count` d'une `Page`** sur jointure/collections : peut être faux ou coûteux ; vérifier `query.distinct(true)` et le `countQuery` explicite si nécessaire.
15. **`findAll()`** : jamais sur une table non bornée dans une API ; toujours paginer.
16. **Lazy dans `toString`/`equals`/`hashCode`/Jackson** : déclenche des requêtes ou `LazyInitializationException`.
17. **`@Column(unique=true)`** ne crée la contrainte que si `ddl-auto` génère le schéma ; avec Flyway+validate, c'est la migration SQL qui fait foi (ton projet).
18. **`@Version` et mises à jour en masse** : les `@Modifying` bulk n'incrémentent pas la version et contournent l'optimistic lock ; à savoir.
19. **`flush()`/`clear()`** : `clear()` détache toutes les entités ; ne pas l'appeler au milieu d'une logique qui utilise encore les entités.
20. **Deux `EntityManager`/DataSource** : configuration explicite (`@PersistenceContext(unitName=...)`, `@Transactional("txManager")`), sinon erreurs de transaction ou de routing.

### Q31. Mini exercices de conception (à faire à blanc)
1. Modéliser `Commande` (client, lignes, articles, prix historisé, statut) : relations, cascades, contraintes, index, `@Version`. → Voir ton projet (`Commande`, `LigneCommande`, prix unitaire historisé, machine à états, réservation stock).
2. Écrire une `Specification` pour filtrer articles par catégorie, prix min/max, recherche texte insensible à la casse et en stock uniquement.
3. Écrire la requête JPQL paginée des commandes d'un client avec le nombre de lignes sans N+1 (projection DTO ou `@EntityGraph` + `@BatchSize`).
4. Écrire la migration SQL ajoutant une colonne `date_livraison` nullable + index sans casser l'existant.
5. Expliquer comment garantir qu'un email est unique malgré 100 requêtes concurrentes.
6. Expliquer la différence entre `@Transactional(readOnly = true)` et ne pas mettre de transaction (pour un `findById`).
7. Un service A appelle un service B dans la même classe (`this.methodeB()`) avec `@Transactional(REQUIRES_NEW)` : que se passe-t-il ? Pourquoi ? Comment corriger ?
8. Pourquoi `@EntityGraph` sur une méthode paginée est-il préférable à `join fetch` sur une collection ? (Requêtes séparées : une pour l'ID paginé, une pour charger les collections.)
9. Un client reçoit 409 sur une mise à jour : que faire côté API et côté client ? (Conflit de version : renvoyer le message/version actuelle, client recharge et réapplique, retry limité ou résolution manuelle.)
10. Expliquer le compromis entre stockage des images sur disque et BLOB PostgreSQL (ton projet : disque + métadonnées, sauvegarde séparée, streaming ; vs BLOB : transactionnel/atomique, mais base lourde et sauvegardes volumineuses).
