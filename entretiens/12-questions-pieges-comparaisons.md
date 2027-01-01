# 12 — Comparaisons, pièges & « que retourne ce code ? »

> Fichier de révision rapide et de pièges. Idéal la veille de l'entretien.
> Pour chaque comparaison : savoir **critère de choix**, pas seulement « c'est différent ».

---

## 1. Tableaux comparatifs express

### Spring / annotations
| Sujet | Ce qu'il faut dire |
|---|---|
| Spring Framework vs Spring Boot | Socle IoC/AOP/MVC vs opinion/auto-config pour démarrer vite |
| `@Component` vs `@Service` vs `@Repository` vs `@Controller` | Stéréotypes ; `@Repository` traduit les exceptions de persistance ; `@RestController` = `@Controller` + `@ResponseBody` |
| `@Component` vs `@Bean` | Scan de classe vs déclaration explicite dans `@Configuration` (classes tierces, choix d'implémentation) |
| `@Autowired` champ vs constructeur | Constructeur recommandé : `final`, testable, échec au démarrage, pas de cycle caché |
| `@ConfigurationProperties` vs `@Value` | Groupe typé validé avec relaxed binding vs injection ponctuelle |
| `@SpringBootApplication` | `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan` (pas `@ConfigurationPropertiesScan`) |
| `@Transactional` propagation REQUIRED vs REQUIRES_NEW | Rejoint/rollback ensemble vs transaction indépendante qui peut commit même si l'autre rollback |
| `@Transactional` sur private/self-invocation | Ignoré (proxy AOP) → déplacer dans un autre bean/TransactionTemplate |
| `@Valid` vs `@Validated` | Déclenche la validation sur argument / active validation méthode et groupes au niveau classe |
| `@ControllerAdvice` vs `@RestControllerAdvice` | Gestion globale exceptions (+ `@ResponseBody`) |
| Filtre vs Interceptor vs AOP | Servlet (toutes requêtes, wrapping) vs autour du handler MVC vs autour des beans |
| `@PostConstruct` vs `ApplicationRunner` | Après injection du bean vs après contexte/serveur prêt |
| `@EventListener` vs `@TransactionalEventListener` | Réagit à un événement vs réagit selon la phase de transaction (ex. `AFTER_COMMIT`) |
| `@Scheduled` vs Spring Batch | Tâche périodique simple vs traitement par lots avec étapes/reprise/stats |
| `@Scheduled` multi-instances | Doublons → ShedLock/Quartz cluster/CronJob K8s |
| `@Cacheable` self-invocation | Ignoré (proxy) ; clé/TTL/invalidation à expliciter |

### Web / REST
| Sujet | Réponse |
|---|---|
| `@PathVariable` vs `@RequestParam` vs `@RequestBody` vs `@ModelAttribute` | Segment d'URL / query-form / corps JSON / liaison objet (query+form) |
| `@RequestParam` vs `@ModelAttribute` | Paramètre simple vs objet complet lié depuis query/form |
| GET vs POST vs PUT vs PATCH vs DELETE | Safe/idempotent : GET, HEAD, OPTIONS ; idempotent : PUT, DELETE ; POST non idempotent ; PATCH partiel |
| 401 vs 403 | Non authentifié (ou token invalide) vs authentifié mais interdit |
| 400 vs 422 | Requête mal formée/syntaxe/validation vs erreur sémantique/métier (usage variable, souvent 400 partout) |
| 404 vs 410 | Inexistant/volontairement masqué vs supprimé définitivement |
| 409 | Conflit : doublon, version (`@Version`), état incompatible |
| 429 vs 503 | Trop de requêtes (rate limit) vs indisponible/surcharge (avec `Retry-After`) |
| PUT vs PATCH | Remplacement complet vs modification partielle |
| REST vs GraphQL | Ressources/HTTP/cache simple vs requêtes typées flexibles ; coût/DoS/cache plus complexes |
| REST vs gRPC | JSON/HTTP1.1 lisible vs binaire/HTTP2/protobuf performant, streaming, inter-services |
| MVC vs WebFlux | Thread/requête bloquant vs non bloquant Reactor/backpressure ; virtual threads réduisent l'écart |
| RestTemplate vs RestClient vs WebClient vs Feign | Legacy/maintenance vs bloquant moderne vs réactif vs déclaratif Spring Cloud |
| Spring MVC `ResponseEntity` vs retour DTO | Statut/headers dynamiques vs 200 simple |
| Pagination offset vs curseur | Saut de page/total vs performance/stabilité sur grosses tables |
| CORS vs CSRF | Autorisation cross-origin navigateur (contrôlée par le serveur) vs attaque par cookies envoyés automatiquement |
| Problème d'entité exposée | Sécurité, cycles, lazy, couplage, mass assignment → DTO |

### Persistance / transactions
| Sujet | Réponse |
|---|---|
| JDBC vs JPA vs Hibernate vs Spring Data JPA | API SQL vs spécification ORM vs implémentation vs abstraction repositories |
| `findById` vs `getReferenceById` | Requête immédiate + Optional vs proxy lazy (erreur à l'usage si absent) |
| `persist` vs `merge` (`save` selon `isNew`) | Transient → managed vs copie managed d'une détachée ( SELECT+UPDATE ) |
| `save()` vs `saveAndFlush()` | Flush différé vs forced immédiat |
| `LAZY` vs `EAGER` | Chargé à l'accès vs immédiatement (par défaut souvent mauvais pour `@ManyToOne`) |
| `mappedBy` / owning side | Côté sans colonne = reflet ; seul le propriétaire écrit en base |
| `CascadeType.REMOVE` vs `orphanRemoval` | Supprime les enfants liés quand le parent est supprimé vs supprime l'enfant retiré de la collection |
| N+1 | 1 requête + N requêtes → `@EntityGraph`, `join fetch`, `@BatchSize`, projection |
| OSIV (`open-in-view`) | Session ouverte pendant la sérialisation → masque lazy, garde la connexion → désactiver |
| 1er vs 2e niveau cache | Contexte de persistance (toujours actif, par session) vs cache partagé optionnel (problèmes d'invalidation) |
| Verrou optimiste vs pessimiste | `@Version` + conflit au commit (409/retry) vs `SELECT FOR UPDATE` bloque (transactions courtes) |
| `readOnly=true` | Optimisations Hibernate (pas de flush/dirty checking) ; pas un garde-fou d'écriture |
| Rollback par défaut | `RuntimeException`/`Error` ; checked non (sauf `rollbackFor`) ; `noRollbackFor` pour commit malgré exception |
| `ddl-auto=validate` vs `update` | Vérifie contre Flyway (prod) vs modifie le schéma (dev only, dangereux en prod) |
| Flyway vs Liquibase | SQL versionné simple (checksums, immuable) vs changelogs multi-formats avec rollback |
| JDBC batching + `IDENTITY` | `IDENTITY` empêche le batch insert → `SEQUENCE`/`TABLE` avec allocationSize |
| SQL vs NoSQL | ACID/jointures/contraintes vs flexibilité/scaling horizontal/spécialisation ; choisir par domaine |
| HikariCP pool trop grand | Plus de contention DB, limite de connexions → pool petit et mesuré |

### Sécurité
| Sujet | Réponse |
|---|---|
| Authentification vs autorisation | Qui es-tu (401) vs qu'as-tu le droit (403) |
| `hasRole('ADMIN')` vs `hasAuthority('ARTICLE_READ')` | `hasRole` attend `ROLE_ADMIN` ; `hasAuthority` attend le code exact |
| JWT vs session | Stateless/scalable, révocation difficile vs état serveur, révocation immédiate, CSRF/cookie |
| Access token vs refresh token | Court, porté à chaque requête vs long, stocké/révocable, rotation |
| JWT signé vs chiffré | Signature = intégrité/origine (payload lisible) ; JWE = confidentialité |
| HS256 vs RS256 | Secret partagé symétrique vs clé privée signe/clé publique vérifie (JWKS) |
| BCrypt vs Argon2 | Hachage lent salé, standard Spring vs gagnant du PHC, mémoire configurable |
| CSRF désactivé quand ? | API stateless sans cookies d'auth ; sinon l'activer |
| OAuth2 vs OIDC | Autorisation déléguée vs couche d'authentification (id_token OIDC) |
| Authorization Code + PKCE vs Client Credentials | Utilisateur (web/mobile/SPA) vs machine-to-machine |
| RBAC vs ABAC | Rôles/permissions vs attributs/propriétaire/tenant (règles fines) |
| IDOR | Accès à la ressource d'autrui par changement d'ID → autorisation par ressource |
| XSS vs CSRF vs SQLi | Injection script navigateur vs requête forcée via cookies vs injection SQL |
| CORS `*` + credentials | Interdit par la spec ; ne pas mettre `allowCredentials=true` avec `*` |

### Messaging / microservices
| Sujet | Réponse |
|---|---|
| Kafka vs RabbitMQ | Log persistant/partitions/replay/haut débit vs files/routage riche/DLQ simple/tâches |
| Consumer group | Partition consommée par un seul consumer du groupe ; parallélisme ≤ partitions |
| Committed offset | Position de consommation ; commit après traitement pour at-least-once |
| `acks=all` + min ISR | Durabilité (pas de perte si leader meurt) vs latence |
| Exactly-once | Interne Kafka avec transactions ; de bout en bout = at-least-once + idempotence (« effectively once ») |
| Saga chorégraphie vs orchestration | Événements réactifs décentralisés vs coordinateur central (visibilité) |
| Outbox vs double write | Table d'événements dans la même tx + relais/CDC vs écriture DB + broker non atomique |
| Idempotent consumer | Déduplication par messageId/contrainte unique dans la même transaction |
| 2PC vs Saga | Verrouillant/coordinateur vs transactions locales + compensations, cohérence éventuelle |
| CQRS vs event sourcing | Séparation lecture/écriture vs événements comme source de vérité |
| Eureka vs Consul vs DNS K8s | Registre AP Java vs découverte+KV+mesh vs natif Kubernetes |
| Zuul vs Gateway | Zuul 1 bloquant/servlet (déprécié) vs Gateway réactif WebFlux |
| Ribbon vs LoadBalancer | Ancien client-side LB vs Spring Cloud LoadBalancer |
| Hystrix vs Resilience4j | Maintenance vs CB/Retry/Bulkhead/RateLimiter/TimeLimiter modulaires |
| Sleuth vs Micrometer Tracing | Supprimé vs standard actuel (Brave/OTel) |
| CAP vs PACELC | Partition → C/A ; sinon latence/cohérence aussi |
| Microservices vs monolithe modulaire | Autonomie/scaling indépendant vs simplicité/transactions ; commencer modulaire |

### Java / DevOps
| Sujet | Réponse |
|---|---|
| Checked vs unchecked | Récupérable déclarée vs bug/erreur non déclarée ; Spring rollback sur unchecked par défaut |
| `==` vs `equals` | Référence vs contenu ; `String` pool, `Integer` cache −128..127 |
| `final` vs `finally` vs `finalize` | Modificateur vs bloc toujours exécuté vs callback GC déprécié/supprimé (ne pas utiliser) |
| `String` vs `StringBuilder` vs `StringBuffer` | Immuable vs mutable non synchronisé vs mutable synchronisé |
| `abstract class` vs `interface` | État/constructeur/héritage simple vs contrat/multi-héritage, méthodes default/static/private |
| Surcharge vs redéfinition | Compile-time (même classe) vs runtime (héritage, covariance) |
| `HashMap` vs `ConcurrentHashMap` | Non thread-safe (1 null clé) vs thread-safe (pas de null, atomique) |
| `ArrayList` vs `LinkedList` | Accès O(1)/localité vs insertion tête O(1), accès O(n) ; préférer ArrayList/ArrayDeque |
| `Comparable` vs `Comparator` | Ordre naturel dans la classe vs comparateur externe |
| Thread vs virtual thread | Thread OS coûteux vs thread léger JVM, blocage I/O démonté, pas de parallélisme CPU |
| `synchronized` vs `volatile` | Exclusion mutuelle+visibilité vs visibilité seule (pas atomique) |
| `ExecutorService` vs `CompletableFuture` | Exécution de tâches vs composition asynchrone |
| Docker vs VM | Conteneurs partagent le noyau, légers/rapides vs OS invité complet, isolation plus forte |
| Deployment vs StatefulSet | Pods interchangeables/stateless vs identité stable/stockage (bases) |
| Liveness vs Readiness vs Startup | Redémarrer vs recevoir trafic vs protéger démarrage lent |
| Rolling vs Blue-green vs Canary | Progressif vs bascule complète vs pourcentage avec analyse |
| CI vs CD (delivery) vs CD (deployment) | Vérifier à chaque changement vs toujours déployable vs déploiement automatique |
| RTO vs RPO | Durée max de rétablissement vs perte de données max acceptable |
| SLI vs SLO vs SLA | Mesure vs objectif interne vs contrat client |
| Métrique vs log vs trace | Agrégat temporel vs événement horodaté vs chemin distribué d'une requête |

---

## 2. Vrai ou faux — corrigé

1. **Spring Boot remplace Spring Framework.** Faux : il l'emballe et l'auto-configure.
2. **Un bean singleton Spring est thread-safe.** Faux : seule l'unicité est garantie ; c'est au développeur d'éviter l'état mutable partagé.
3. **`@Transactional` fonctionne sur une méthode privée.** Faux : le proxy AOP ne l'intercepte pas.
4. **`@Transactional` annule la transaction sur toute exception.** Faux : par défaut seulement `RuntimeException`/`Error` ; il faut `rollbackFor` pour les checked.
5. **`@Transactional(readOnly=true)` empêche toute écriture.** Faux : c'est une optimisation/indication, pas un verrou ou un garde-fou.
6. **`open-in-view=false` peut provoquer des `LazyInitializationException`.** Vrai : si on accède à une relation lazy hors transaction ; c'est voulu pour révéler les mauvais chargements.
7. **`save()` fait toujours un INSERT.** Faux : `persist` si nouvelle entité, sinon `merge` (SELECT + UPDATE).
8. **`getReferenceById` exécute une requête immédiate.** Faux : proxy, requête à l'accès (et exception si absent).
9. **`@ManyToOne` est `LAZY` par défaut.** Faux : `EAGER` par défaut en JPA ; le mettre `LAZY` en pratique.
10. **Le côté `mappedBy` d'une relation est celui qui écrit la clé étrangère.** Faux : c'est le côté inverse ; le propriétaire (`@JoinColumn`) écrit.
11. **`join fetch` sur une collection avec pagination pagine en SQL.** Faux : Hibernate pagine en mémoire (alerte `HHH000104`) → préférer `@EntityGraph`/batch/requêtes séparées.
12. **Un index accélère toujours les requêtes.** Faux : il accélère certains filtres/tris/jointures, ralentit les écritures, coûte de l'espace, et n'est pas utilisé si non sélectif/fonction/type.
13. **`NOT IN` avec une sous-requête contenant NULL est sûr.** Faux : peut ne rien retourner ; utiliser `NOT EXISTS`.
14. **Un JWT est chiffré.** Faux : signé et encodé (lisible par quiconque) ; ne pas y mettre de secrets.
15. **On peut révoquer un JWT stateless immédiatement sans stockage.** Faux : il reste valide jusqu'à expiration, sauf blacklist/version/rechargement.
16. **Désactiver CSRF est toujours OK pour une API REST.** Faux : seulement sans cookies d'authentification ; avec cookies il faut une protection CSRF.
17. **CORS protège l'API contre les appels non autorisés.** Faux : c'est une protection navigateur ; curl/Postman l'ignorent ; l'autorisation se fait côté serveur.
18. **`hasRole('ADMIN')` fonctionne si l'autorité est `ADMIN`.** Faux : il attend `ROLE_ADMIN` ; sinon `hasAuthority('ADMIN')`.
19. **OAuth2 est un protocole d'authentification.** Faux : autorisation ; OIDC ajoute l'authentification.
20. **Un access token peut être stocké en `localStorage` sans risque.** Faux : vulnérable au XSS ; préférer mémoire/cookie HttpOnly avec compromis.
21. **Kafka garantit l'ordre global des messages.** Faux : ordre par partition uniquement (clé → partition).
22. **Kafka garantit exactly-once de bout en bout vers une DB.** Faux : au mieux dans Kafka ; côté DB il faut idempotence/transactions locales → effectively-once.
23. **Un consumer group Kafka peut avoir plus de consumers utiles que de partitions.** Faux : les consumers en trop restent inactifs.
24. **Le pattern outbox évite la perte d'événements entre DB et broker.** Vrai : écriture atomique locale + relais avec au moins une fois + consommateur idempotent.
25. **Les microservices sont toujours plus scalables qu'un monolithe.** Faux : la scalabilité dépend de la conception ; les microservices ajoutent latence/complexité ; le monolithe stateless scale très bien horizontalement.
26. **Le pattern Saga garantit l'isolation ACID.** Faux : cohérence éventuelle, états intermédiaires visibles, compensations.
27. **Un retry doit s'appliquer à toutes les erreurs.** Faux : seulement erreurs transitoires et opérations idempotentes ; jamais 4xx métier ; backoff+jitter.
28. **Un circuit breaker ouvert laisse passer tous les appels.** Faux : il échoue vite (fallback) ; après un délai il passe en half-open pour tester.
29. **`@Async` propage automatiquement le `SecurityContext` et le MDC.** Faux : contexte ThreadLocal non propagé par défaut → `TaskDecorator`/context propagation.
30. **Les virtual threads accélèrent le calcul CPU.** Faux : ils augmentent la concurrence pour l'I/O ; pour le CPU, threads classiques/parallel streams.
31. **`ThreadLocal` dans un pool de threads ne fuit pas si on oublie `remove()`.** Faux : fuite mémoire et fuite de données entre requêtes.
32. **`volatile` rend `count++` atomique.** Faux : seulement visibilité ; utiliser `AtomicInteger`/`LongAdder`/verrou.
33. **`parallelStream()` est adapté à un appel HTTP bloquant.** Faux : il utilise le `ForkJoinPool.commonPool`, partagé et dimensionné pour le CPU → famine/impact global.
34. **Un module Spring Boot peut être un monolithe modulaire.** Vrai : Spring Modulith structure/vérifie les modules et événements.
35. **Le cache L2 Hibernate est activé par défaut.** Faux : désactivé par défaut, configuré explicitement.
36. **`@Data` Lombok convient aux entités JPA.** Faux : `equals`/`hashCode`/`toString` sur relations lazy/champs mutables posent problème → utiliser explicitement `@Getter/@Setter`, `@EqualsAndHashCode(onlyExplicitlyIncluded=true)`.
37. **`ddl-auto=update` est une bonne stratégie de migration en production.** Faux : Flyway/Liquibase + `validate`/`none`.
38. **Un `record` Java peut être une entité JPA.** Faux : immuable, pas de constructeur no-arg ni setters ; parfait pour les DTO.
39. **`@SpringBootTest` avec `RANDOM_PORT` et `@Transactional` partage la transaction du test avec les requêtes HTTP.** Faux : requêtes dans un autre thread → données non commitées invisibles.
40. **La couverture de code à 100 % garantit l'absence de bugs.** Faux : indicateur, pas preuve ; mutation testing plus pertinent.

---

## 3. « Que retourne ce code ? » (pièges Java/Spring)

1. ```java
   Integer a = 127, b = 127;
   System.out.println(a == b);      // true (cache -128..127)
   Integer c = 128, d = 128;
   System.out.println(c == d);      // false (objets distincts)
   ```
   → Utiliser `equals` pour les wrappers.

2. ```java
   String s1 = "abc", s2 = "abc";
   String s3 = new String("abc");
   System.out.println(s1 == s2);            // true (pool)
   System.out.println(s1 == s3);            // false
   System.out.println(s1 == s3.intern());   // true
   ```

3. ```java
   int x = 5;
   try { return x; }
   finally { x = 10; }
   ```
   → Retourne **5** (la valeur de retour est évaluée avant `finally`). Piège : ne jamais modifier/retourner dans `finally`.

4. ```java
   try { throw new RuntimeException("A"); }
   finally { return 42; }
   ```
   → Retourne **42**, l'exception est avalée (très mauvaise pratique).

5. ```java
   List<Integer> list = Arrays.asList(1, 2, 3);
   list.remove(1); // UnsupportedOperationException : taille fixe
   // list.remove(Integer.valueOf(1)) fonctionnerait (enlève l'élément 1)
   ```
   → `Arrays.asList` : vue de taille fixe, `set` possible, pas `add/remove`.

6. ```java
   List<Integer> list = new ArrayList<>(List.of(10, 20, 30, 20));
   list.remove(20); // IndexOutOfBoundsException ? Non : remove(Object) ? Attention
   ```
   → `20` est un `int` littéral → appelle `remove(int index)` → `IndexOutOfBoundsException` (index 20) ! Utiliser `remove(Integer.valueOf(20))`.

7. ```java
   Map<String, Integer> map = new HashMap<>();
   map.put("a", 1);
   map.computeIfAbsent("a", k -> 2); // reste 1
   map.merge("a", 1, Integer::sum);   // devient 2
   ```
   → `computeIfAbsent` n'écrase pas une clé existante (même si valeur null associée, la fonction est appelée) ; `merge` combine.

8. ```java
   List<String> l = new ArrayList<>(List.of("a","b","c"));
   for (String s : l) { if (s.equals("b")) l.remove(s); }
   ```
   → `ConcurrentModificationException` (fail-fast) ; utiliser `removeIf` ou `Iterator.remove()`.

9. ```java
   Stream.of(1, 2, 3).map(x -> { System.out.print(x); return x; }).count();
   ```
   → `map` est lazy : le `peek`/`map` n'affiche rien si aucune opération terminale ne consomme (ici `count()` peut même ne pas exécuter le `map` car le count est optimisé via le spliterator en Java 9+). Ne jamais mettre d'effets de bord dans les streams.

10. ```java
    Map<Integer, String> m = Stream.of(1, 1, 2).collect(Collectors.toMap(x -> x, x -> "v" + x));
    ```
    → `IllegalStateException: Duplicate key 1` ; ajouter une fonction de fusion `(a, b) -> a`.

11. ```java
    Optional<String> o = Optional.of("x");
    String r = o.orElse(getDefault()); // getDefault() est toujours évalué
    ```
    → argument évalué avant l'appel ; utiliser `orElseGet(() -> getDefault())`.

12. ```java
    record Point(int x, int y) {}
    Point p = new Point(1, 2);
    p.x(); // 1 (accesseur sans get)
    // p.x = 3 → ne compile pas (immuable)
    ```

13. ```java
    @Service class A { @Transactional public void m() { this.n(); } @Transactional(propagation = REQUIRES_NEW) private void n() {} }
    ```
    → Ni le proxy sur `n` (privée) ni l'auto-invocation : pas de nouvelle transaction ; `m` s'exécute dans sa transaction (si appelée de l'extérieur).

14. ```java
    @Configuration
    class C {
      @Bean A a() { return new A(b()); }
      @Bean B b() { return new B(); }
    }
    ```
    → `proxyBeanMethods=true` par défaut : `b()` intercepté renvoie le singleton ; avec `proxyBeanMethods=false`, crée un second B. (En Boot 3+, `@Configuration(proxyBeanMethods=false)` pour auto-config.)

15. ```java
    class Parent { Parent() { m(); } void m() { System.out.println("parent"); } }
    class Child extends Parent { String s = "child"; void m() { System.out.println(s); } }
    new Child();
    ```
    → Appelle `m()` de `Child` pendant le constructeur de `Parent`, avant l'initialisation de `s` → affiche `null`. Ne jamais appeler une méthode redéfinissable dans un constructeur.

16. ```java
    Set<String> set = new HashSet<>(List.of("a", "b"));
    set.stream().forEach(set::remove); // ConcurrentModificationException
    ```
    → Modification de la source pendant l'itération.

17. ```java
    int a = 1; int b = 0;
    System.out.println(a / b);
    ```
    → `ArithmeticException: / by zero` (entiers). Pour `double`, `1.0/0` = `Infinity`.

18. ```java
    String s = null;
    System.out.println(s + "x"); // "nullx" (concaténation, pas de NPE)
    s.length();                  // NPE
    ```

19. ```java
    record R(int n) {}
    List<R> list = List.of(new R(1));
    // modifier l'état interne ? impossible sur le composant, mais List.of immuable → UnsupportedOperationException
    ```

20. ```java
    @SpringBootTest
    @Transactional
    class T { @Test void t() { repo.save(e); restTemplate.getForEntity("/api/x/"+e.getId(), ...); } }
    ```
    → En `RANDOM_PORT`, la requête HTTP tourne dans un autre thread : la donnée non commitée n'est pas visible → 404. En `MockMvc` même thread → visible.

21. ```java
    List<String> l = List.of("a","b","c");
    l.sort(Comparator.reverseOrder()); // UnsupportedOperationException (immuable)
    ```
    → `List.of` immuable ; `Stream.toList()` aussi ; `Collectors.toList()` renvoie une liste mutable.

22. ```java
    Map<String, List<String>> m = new HashMap<>();
    m.computeIfAbsent("k", k -> new ArrayList<>()).add("v"); // OK, liste mutable
    ```
    → Idiome fréquent ; attention à ne pas retourner une liste immuable si on ajoute après.

23. ```java
    ExecutorService ex = Executors.newFixedThreadPool(2);
    Future<Integer> f = ex.submit(() -> { throw new RuntimeException("boom"); });
    // si on ne fait jamais f.get() : l'exception est silencieuse (stockée dans le Future)
    ```
    → Toujours récupérer/observer les résultats ou utiliser `CompletableFuture.handle/whenComplete`.

24. ```java
    class X { final Object lock = new Object();
      void a() { synchronized(lock) { b(); } }
      void b() { synchronized(lock) { /* réentrant OK */ } } }
    ```
    → `synchronized` réentrant : le thread qui détient le verrou peut le reprendre ; pas de deadlock ici.

25. ```java
    for (int i = 0; i < 3; i++) {
      new Thread(() -> System.out.print(i)).start();
    }
    ```
    → Ne compile pas (variable de boucle non effectivement finale) ; utiliser `int j = i` final ou `IntStream`.

26. ```java
    Stream<String> s = Stream.of("a");
    s.count(); s.count(); // IllegalStateException: stream has already been operated upon or closed
    ```

27. ```java
    var x = 1 + 2; // int (compile-time)
    // var y; // erreur : initialisation obligatoire ; var ne peut pas être null seul
    ```

28. ```java
    sealed interface Forme permits Cercle, Carre {}
    record Cercle(double r) implements Forme {}
    double aire(Forme f) {
      return switch (f) {
        case Cercle c -> Math.PI * c.r() * c.r();
        case Carre c -> c.cote() * c.cote();
      };
    }
    ```
    → Pas de `default` nécessaire : switch exhaustif sur type scellé (Java 21+).

29. ```java
    Integer i = null;
    int j = i; // NullPointerException (unboxing)
    ```
    → Attention aux wrappers nullable dans les DTO et les filtres (`Boolean vip` et non `boolean`).

30. ```java
    @RestController class C { @GetMapping("/x") public String x() { return "ok"; } }
    ```
    → Renvoie `ok` (String écrite telle quelle, `text/plain` par défaut via StringHttpMessageConverter), pas du JSON `"ok"` ; en JSON, retourner un objet/DTO ou `ResponseEntity.ok(Map.of(...))`.

---

## 4. Questions pièges d'entretien (à connaître par cœur)

### « Pièges de compréhension »
1. **Peut-on injecter un `Optional<T>` comme dépendance Spring ?** Oui avec `@Autowired(required=false)`/`ObjectProvider`, mais `Optional` sur un paramètre de constructeur unique avec Spring moderne fonctionne (injecte vide si absent) ; préférer `ObjectProvider`.
2. **Difference `@Bean` et `@Component` sur une méthode ?** `@Bean` s'utilise sur une méthode, `@Component` sur une classe (ou méta-annotation).
3. **Un `@RestController` peut-il être transactionnel ?** Techniquement oui si proxy, mais mauvaise pratique (frontière transactionnelle dans le service).
4. **Spring Boot scanne-t-il les autres modules/jars ?** Seulement le package de la classe principale et sous-packages (sauf `@ComponentScan`/`@Import`/auto-config).
5. **Que se passe-t-il si deux beans implémentent la même interface sans `@Primary`/`@Qualifier` ?** `NoUniqueBeanDefinitionException` à l'injection par type ; solution `@Primary`, `@Qualifier`, ou injecter `List`/`Map`.
6. **Pourquoi `@Autowired` sur le constructeur n'est pas nécessaire ?** Un seul constructeur → injection implicite (Spring 4.3+).
7. **Que fait `@Lazy` sur une dépendance ?** Injecte un proxy et instancie la dépendance au premier usage (contourne un cycle, retarde le coût) ; ne pas en abuser.
8. **Différence `spring-boot-starter-parent` et BOM (`spring-boot-dependencies`)?** Parent = BOM + config plugins/propriétés ; BOM seul = gestion des versions à importer dans `<dependencyManagement>` (utile en multi-modules sans héritage).
9. **Pourquoi les tests Spring Boot sont lents ?** Démarrage du contexte, conteneurs, base ; réutiliser les contextes, slices, Testcontainers réutilisés, éviter `@DirtiesContext`.
10. **Pourquoi `@SpringBootTest` ne trouve pas mon bean de test ?** `@TestConfiguration` non détecté par le scan par défaut → `@Import(MaTestConfig.class)` ou classe statique imbriquée dans la classe de test.
11. **Que se passe-t-il si une exception est levée dans un `@ExceptionHandler` ?** Elle est propagée au conteneur (500) ou traitée par un autre resolver ; éviter les boucles et logger.
12. **Différence entre `@RestControllerAdvice` et `@ControllerAdvice` + `@ResponseBody` ?** Aucune fonctionnelle : `@RestControllerAdvice` est méta-annoté avec `@ResponseBody`.
13. **Pourquoi mon filtre Spring Security s'exécute deux fois ?** Enregistré à la fois comme bean `Filter` (`@Component`) et dans la chaîne de sécurité (ou deux fois via `FilterRegistrationBean`) → désactiver l'enregistrement auto ou ne pas annoter.
14. **Pourquoi un `@Async`/`@Transactional`/`@Cacheable` ne s'applique pas ?** Auto-invocation, méthode private/final/static, classe non Spring, proxy non créé, appel dans le constructeur.
15. **Différence entre `@Transactional` sur méthode et sur classe ?** S'applique à toutes les méthodes publiques (proxy) ; l'annotation de méthode surcharge celle de classe.
16. **Un bean `request`-scoped injecté dans un singleton ?** Nécessite un proxy scoped (`proxyMode=TARGET_CLASS`) sinon injection d'une instance unique/proxy invalide.
17. **Comment injecter une liste de stratégies ?** `List<Strategy>` ou `Map<String, Strategy>` (clé = nom du bean) ; `@Order` pour l'ordre.
18. **Que retourne un contrôleur si la méthode renvoie `null` ?** Corps vide (200 ou 204 selon la configuration `HttpMessageNotWritable`/`ResponseBodyAdvice`) ; mieux : `ResponseEntity.noContent()`.
19. **Un POST avec corps vide sur `@RequestBody` obligatoire ?** 400 `HttpMessageNotReadableException` ; utiliser `required=false`/`Optional` si légitime.
20. **Différence entre erreur de validation `@RequestBody` et `@RequestParam` ?** `MethodArgumentNotValidException` (body) vs `BindException`/`MissingServletRequestParameterException`/`MethodArgumentTypeMismatchException` (query/path) → à gérer dans le handler global.

### « Pièges de conception »
21. **Faut-il mettre `@Transactional` sur les méthodes de repository ?** Les CRUD Spring Data le sont déjà ; les `@Modifying` custom nécessitent `@Transactional`.
22. **Pourquoi ne pas faire de `findAll()` dans un endpoint ?** Table non bornée → mémoire/latence ; toujours paginer/filtrer/limiter.
23. **Pourquoi ne pas stocker un montant en `double` ?** Erreurs d'arrondi binaire → `BigDecimal` + `NUMERIC`.
24. **Pourquoi `EnumType.STRING` ?** L'ordinal casse si l'ordre change ; le string est lisible et stable (attention à la taille/renommage = migration).
25. **Pourquoi ne pas utiliser le numéro de ligne/offset seul pour paginer en temps réel ?** Insertions/suppressions → doublons/sauts ; curseur basé sur clé stable.
26. **Pourquoi `SELECT *` est-il déconseillé ?** Colonnes inutiles, index de couverture impossible, fragilité si schéma change, volume réseau.
27. **Pourquoi éviter les clés naturelles (email) comme clé primaire ?** Changement possible, taille, index, jointures, RGPD ; préférer ID technique + contrainte unique sur l'email.
28. **Faut-il utiliser des UUID ou des séquences ?** Séquence : compacte, ordonnée, index localisé ; UUID : génération distribuée, non devinable, mais plus volumineux et index fragmenté (UUIDv7/ULID ordonnables = compromis).
29. **Soft delete ou suppression physique ?** Soft delete (`supprime_le`) pour audit/récupération mais complique toutes les requêtes (filtres, contraintes uniques partielles) ; suppression physique + audit/historique si RGPD/volume ; expliciter le choix.
30. **Comment gérer les dates d'audit ?** `@CreatedDate`/`@LastModifiedDate` (Spring Data Auditing) en UTC ; pour les mises à jour bulk, mettre à jour manuellement.
31. **Pourquoi utiliser un `PageResponse` maison plutôt que `Page` ?** Contrat API stable, indépendant de la sérialisation interne de Spring Data (qui varie selon versions), maîtrise des champs exposés.
32. **Pourquoi ne pas exposer les IDs auto-incrémentés ?** Énumération facile (IDOR si autorisation faible, comptage concurrent) ; utiliser UUID/ULID ou vérifier l'autorisation par ressource ; en interne, ID séquentiel reste efficace.
33. **Pourquoi utiliser des transactions courtes ?** Limiter verrous, connexions, deadlocks, latence ; ne jamais faire d'appels réseau dans une transaction.
34. **Quand utiliser `REQUIRES_NEW` ?** Journalisation/audit qui doit survivre au rollback, traitement indépendant ; attention deadlocks/cohérence.
35. **Microservice ou module ?** Module dans un monolithe modulaire tant que l'autonomie/scaling/équipe ne l'exige pas ; extraire par bounded context.
36. **Comment gérer les évolutions d'API sans casser les clients ?** Ajout rétrocompatible, dépréciation/Sunset, versionnement si rupture, contrats/consumer-driven tests.
37. **Que faire si un cache et la DB divergent ?** Cache-aside : écrire DB puis invalider ; TTL court pour les données sensibles ; resynchronisation ; ne pas mettre à jour le cache avant la DB (race).
38. **Pourquoi un broker ne remplace-t-il pas une transaction ?** La publication n'est pas atomique avec la DB (double write) → outbox ; la consommation est asynchrone/éventuelle.
39. **Pourquoi ne pas partager une base entre microservices ?** Couplage par schéma, migrations coordonnées, couplage temporel, impossible de scaler/déployer indépendamment ; passer par API/événements/projections.
40. **Pourquoi le pattern database-per-service complique-t-il les jointures ?** Il faut composer via API/agrégation, dénormaliser dans le service, projections/CQRS, ou accepter des vues de lecture dédiées.

### « Pièges d'audit / sécurité / conformité » (niveau senior/auditeur)
41. **Un audit de code et un pentest sont-ils la même chose ?** Non : audit de code = revue statique/conformité aux pratiques et exigences (traçabilité, preuves, contrôle interne) ; pentest = test d'intrusion dynamique offensif. Complémentaires.
42. **Qu'est-ce qu'une piste d'audit (audit trail) ?** Journal immuable et horodaté des actions sensibles (qui, quoi, quand, où, résultat), conservé et protégé en intégrité, exploitable pour investigation/conformité ; à distinguer des logs applicatifs (rétention, PII).
43. **Principe du moindre privilège ?** Chaque identité (utilisateur, service, pipeline) n'a que les droits strictement nécessaires et pour la durée nécessaire ; revue périodique et retrait.
44. **Séparation des tâches (segregation of duties) ?** Celui qui développe ne déploie pas seul en prod sans contrôle ; celui qui demande un accès ne l'approuve pas ; roles/rôles incompatibles.
45. **Qu'est-ce qu'une preuve d'audit acceptable ?** Traçable, datée, vérifiable, conservée, liée au contrôle (ex. logs de déploiement signés, PR approuvées, rapports de tests, captures de revues d'accès, sauvegardes testées, tickets).
46. **Quelle différence entre risque, vulnérabilité, menace, impact ?** Vulnérabilité = faiblesse exploitable ; menace = acteur/événement potentiel ; risque = probabilité × impact ; impact = conséquence métier.
47. **ISO 27001 ?** Norme de système de management de la sécurité de l'information (SMSI) : politiques, analyse de risques, mesures (Annexe A), amélioration continue, certification par organisme accrédité.
48. **SOC 2 ?** Rapport d'assurance (trust services criteria : sécurité, disponibilité, intégrité, confidentialité, vie privée) sur les contrôles d'un prestataire, type I (à une date) ou type II (sur une période).
49. **RGPD : principes clés à citer ?** Licéité/loyauté/transparence, limitation des finalités, minimisation, exactitude, limitation de conservation, intégrité/confidentialité, responsabilité (accountability) ; droits (accès, rectification, effacement, portabilité, opposition, limitation) ; AIPD/DPIA pour traitements à risque ; notification violation 72 h ; sous-traitants (DPA), transferts hors UE (CCT/suffisance), privacy by design/default.
50. **Qu'est-ce qu'une DVFA / analyse de risques ?** Identification des actifs, menaces, vulnérabilités, impact (financier, opérationnel, réputationnel, légal), vraisemblance, criticité, mesures de traitement (réduire/accepter/transférer/éviter), risques résiduels, suivi.
51. **Quels contrôles attendre sur les accès en production ?** MFA, comptes nominatifs (pas de compte partagé), moindre privilège, revue périodique, accès temporaire (just-in-time), journalisation des actions, séparation dev/prod, alerting sur accès sensible, procédure de départ (revocation).
52. **Que vérifier dans la gestion des changements ?** Toute modification tracée (ticket/PR), revue par un pair, tests, approbation, déploiement reproductible, rollback possible, séparation des environnements, preuves conservées.
53. **Comment auditer la sécurité de la chaîne d'approvisionnement ?** Inventaire (SBOM), scan continu CVE, politique de patch, signature des artefacts, dépôts contrôlés, provenance de build, revue des dépendances, licences, secrets scanning.
54. **Qu'est-ce qu'un plan de continuité (PCA) et un PRA ?** PCA = maintenir l'activité en cas de sinistre (processus, organisation, mode dégradé) ; PRA = rétablir le SI (infrastructure, données, délais RTO/RPO, procédures de bascule/restauration, tests). Sauvegardes testées régulièrement.
55. **Qu'est-ce que le principe de défense en profondeur ?** Empiler des contrôles indépendants (réseau, identité, application, données, détection) pour qu'une défaillance d'un contrôle ne compromette pas tout.
