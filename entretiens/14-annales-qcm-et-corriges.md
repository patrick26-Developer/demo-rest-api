# 14 — QCM d'entraînement (60 questions + corrigés expliqués)

> Fais le QCM en 45 minutes sans notes, puis corrige. Une seule bonne réponse par question (sauf mention contraire).
> Les corrigés sont regroupés à la fin pour éviter de tricher… ou réponds sur une feuille.

---

## Partie 1 — Spring Boot & Spring Framework (Q1–15)

1. `@SpringBootApplication` n'inclut pas :
   a) `@SpringBootConfiguration` b) `@EnableAutoConfiguration` c) `@ComponentScan` d) `@EnableScheduling`

2. L'injection de dépendance recommandée en Spring est :
   a) par champ `@Autowired` b) par constructeur c) par setter d) par réflexion directe

3. Le scope par défaut d'un bean Spring est :
   a) prototype b) request c) singleton d) application

4. Une auto-configuration Spring Boot recule si :
   a) le profil est `prod` b) un bean utilisateur du même type existe (`@ConditionalOnMissingBean`)
   c) la classe est dans un autre package d) le serveur est Tomcat

5. Lequel n'est **pas** thread-safe par nature ?
   a) un service Spring sans état b) un bean singleton avec un champ `int compteur` mutable partagé
   c) un `String` d) un `ConcurrentHashMap`

6. `@Transactional` ne s'applique pas dans quel cas ?
   a) méthode publique appelée depuis un autre bean b) auto-invocation via `this`
   c) classe annotée `@Service` d) méthode publique avec `rollbackFor=Exception.class`

7. Par défaut, `@Transactional` rollback sur :
   a) toutes les exceptions b) aucune exception c) `RuntimeException` et `Error` d) seulement les exceptions checked

8. Quelle propagation crée une transaction indépendante suspendue à l'existante ?
   a) `REQUIRED` b) `MANDATORY` c) `REQUIRES_NEW` d) `SUPPORTS`

9. `@ConfigurationProperties` permet :
   a) d'injecter une seule propriété avec SpEL b) de lier un préfixe de propriétés typé et validable
   c) de créer des endpoints REST d) de sécuriser les méthodes

10. Quel endpoint Actuator est exposé par défaut ?
    a) `env` b) `heapdump` c) `health` d) `shutdown`

11. `@Bean` s'utilise :
    a) sur une classe scannée b) sur une méthode d'une classe `@Configuration`
    c) sur un constructeur d'entité d) sur un contrôleur uniquement

12. Un bean `prototype` injecté dans un singleton :
    a) est recréé à chaque appel de méthode b) reste la même instance
    c) provoque une exception au démarrage d) n'est pas autorisé

13. `@EventListener` sur `ApplicationReadyEvent` s'exécute :
    a) avant la création des beans b) après le démarrage complet de l'application
    c) avant Flyway d) à chaque requête HTTP

14. Laquelle de ces annotations n'existe pas dans Spring Boot moderne ?
    a) `@RestController` b) `@ConfigurationProperties` c) `@WebSecurityConfigurerAdapter` d) `@ControllerAdvice`

15. L'ordre de priorité le plus élevé parmi ces sources de config est :
    a) `application.properties` du classpath b) variables d'environnement
    c) arguments de ligne de commande `--server.port=9090` d) `@PropertySource`

---

## Partie 2 — Web, REST, erreurs (Q16–25)

16. `@RestController` équivaut à :
    a) `@Controller` + `@ResponseBody` b) `@Controller` + `@RequestBody` c) `@Component` + `@Valid` d) `@RequestMapping` seul

17. Pour retourner `201 Created` avec l'URL de la ressource :
    a) `return dto;` b) `ResponseEntity.status(201).body(dto)`
    c) `ResponseEntity.created(uri).body(dto)` d) `@ResponseStatus(CREATED)` seul sans header

18. Quel code HTTP pour « authentifié mais permission manquante » ?
    a) 400 b) 401 c) 403 d) 404

19. Le format d'erreur standard recommandé (RFC 9457) s'appelle :
    a) HAL b) Problem Details c) JSON:API d) OAuth error

20. `@Valid` sur un `@RequestBody` en cas d'échec lève :
    a) `BindException` b) `MethodArgumentNotValidException` c) `ConstraintViolationException` d) `IllegalArgumentException`

21. CORS est :
    a) une protection serveur contre les appels Postman b) un mécanisme navigateur basé sur des en-têtes et un préflight
    c) une méthode d'authentification d) un mécanisme de chiffrement

22. Désactiver CSRF est acceptable si :
    a) on utilise HTTPS b) l'API est stateless sans cookie d'authentification
    c) on utilise JWT dans un cookie sans protection d) toujours en REST

23. `@ExceptionHandler` global se place dans :
    a) un `@RestController` b) un `@RestControllerAdvice` c) une `@Configuration` d) un filtre servlet

24. Lequel est idempotent ?
    a) POST b) PATCH c) PUT d) CONNECT

25. Pour un téléchargement de fichier, l'en-tête indiquant un téléchargement plutôt qu'un affichage est :
    a) `Content-Encoding` b) `Content-Disposition: attachment` c) `Accept` d) `Cache-Control`

---

## Partie 3 — JPA, Hibernate, SQL, transactions (Q26–38)

26. JPA est :
    a) un ORM b) une spécification c) une implémentation de Hibernate d) un pool de connexions

27. Le côté `mappedBy` d'une relation :
    a) détient la clé étrangère b) est le côté inverse qui ne définit pas la colonne FK
    c) doit toujours être `EAGER` d) est interdit avec `@OneToMany`

28. Le fetch par défaut de `@ManyToOne` est :
    a) `LAZY` b) `EAGER` c) `SUBSELECT` d) `BATCH`

29. `getReferenceById` :
    a) exécute un SELECT immédiat b) retourne un proxy sans requête immédiate
    c) retourne toujours null d) ne fonctionne qu'avec `@Version`

30. Le problème N+1 se corrige par (plusieurs réponses possibles) :
    a) `@EntityGraph` b) `join fetch` c) `@BatchSize` d) `open-in-view=true`

31. Désactiver `open-in-view` :
    a) améliore la sécurité des mots de passe b) oblige à charger les données lazy dans la transaction
    c) supprime les transactions d) active le cache L2

32. `JOIN FETCH` d'une collection avec `Pageable` :
    a) pagine toujours en SQL b) déclenche une pagination en mémoire (HHH000104)
    c) supprime le `count` d) interdit Hibernate

33. L'exception de verrou optimiste doit typiquement être traduite en :
    a) 400 b) 401 c) 409 d) 500

34. Quel niveau d'isolation est le défaut de PostgreSQL ?
    a) `READ_UNCOMMITTED` b) `READ_COMMITTED` c) `REPEATABLE_READ` d) `SERIALIZABLE`

35. La stratégie d'ID qui empêche le batching des INSERT est :
    a) `SEQUENCE` b) `TABLE` c) `IDENTITY` d) `UUID` généré en Java

36. `ddl-auto=validate` signifie :
    a) Hibernate crée le schéma b) Hibernate vérifie que le schéma correspond au mapping au démarrage
    c) Flyway est désactivé d) Hibernate met à jour le schéma automatiquement

37. Le cache de premier niveau Hibernate est :
    a) le `EntityManager`/contexte de persistance, toujours actif b) Redis c) le cache L2 partagé d) désactivé par défaut

38. Pour une recherche `LIKE '%texte%'` performante sur PostgreSQL, on peut utiliser :
    a) un index B-tree standard sur la colonne b) `pg_trgm` + index GIN/GiST
    c) `SELECT *` d) `DISTINCT ON`

---

## Partie 4 — Sécurité (Q39–47)

39. Un JWT est :
    a) chiffré par défaut b) signé et encodé en Base64URL, donc lisible c) stocké en session serveur d) toujours asymétrique

40. `hasRole('ADMIN')` attend l'autorité :
    a) `ADMIN` b) `ROLE_ADMIN` c) `ROLE_ADMIN` ou `ADMIN` d) `GROUP_ADMIN`

41. Lequel n'est pas un flux OAuth2 recommandé aujourd'hui ?
    a) Authorization Code + PKCE b) Client Credentials c) Implicit d) Refresh Token

42. BCrypt est :
    a) un chiffrement réversible b) un hachage lent avec sel intégré c) un algorithme de signature JWT d) un protocole d'authentification

43. La rotation du refresh token consiste à :
    a) renvoyer le même token indéfiniment b) révoquer l'ancien et en émettre un nouveau à chaque utilisation
    c) stocker le token en clair d) supprimer le hash SHA-256

44. La détection de réutilisation d'un refresh token doit conduire à :
    a) ignorer la requête b) révoquer toutes les sessions de l'utilisateur et renvoyer 401
    c) émettre un access token quand même d) supprimer l'utilisateur

45. Pour que la révocation en masse soit persistée malgré une exception 401 levée ensuite, on utilise :
    a) `@Transactional(readOnly=true)` b) `@Transactional(noRollbackFor = AuthenticationFailedException.class)`
    c) `@Async` d) `REQUIRES_NEW` uniquement

46. OAuth2 est :
    a) un protocole d'authentification b) un protocole d'autorisation déléguée c) une base de données d'identités d) un algorithme de hachage

47. Contre l'énumération des comptes au login :
    a) renvoyer « email inconnu » vs « mot de passe incorrect » b) renvoyer un message 401 générique identique
    c) renvoyer 500 d) logger le mot de passe

---

## Partie 5 — Java, concurrence, architecture (Q48–54)

48. `Integer a = 128, b = 128; a == b;` retourne :
    a) true b) false c) compile error d) exception

49. `List.of("a","b").add("c")` :
    a) fonctionne b) lève `UnsupportedOperationException` c) lève `ConcurrentModificationException` d) retourne null

50. `volatile` garantit :
    a) l'atomicité de `count++` b) la visibilité (et l'ordre) mais pas l'atomicité c) l'exclusion mutuelle d) la persistance

51. Les virtual threads sont pertinents pour :
    a) accélérer les calculs CPU b) la concurrence massive d'opérations d'I/O
    c) remplacer les transactions d) supprimer le besoin de synchronisation

52. Dans un entretien, un agrégat DDD est :
    a) une table SQL b) un groupe d'entités cohérent accessible via une racine
    c) un service Spring d) un type de message Kafka

53. Un ADR sert à :
    a) documenter une décision d'architecture, ses alternatives et ses conséquences
    b) générer les contrôleurs REST c) remplacer les tests d'intégration d) chiffrer les secrets

54. Dans Spring MVC, le front controller est :
    a) `DispatcherServlet` b) `ApplicationContext` c) `HandlerInterceptor` d) `RequestMappingHandlerAdapter`

---

## Partie 6 — Tests, DevOps, observabilité, microservices (Q55–60)

55. `@WebMvcTest` :
    a) charge tout le contexte b) charge la couche web et nécessite de mocker les services
    c) ne peut pas tester la sécurité d) remplace PostgreSQL par H2

56. `@DataJpaTest` par défaut :
    a) utilise Testcontainers b) remplace la DataSource par une base embarquée (sauf surcharge)
    c) ne lance pas les transactions d) exécute un serveur Tomcat

57. Lequel n'est pas un pilier de l'observabilité ?
    a) logs b) métriques c) traces d) tests unitaires

58. La sonde Kubernetes qui détermine si un pod peut recevoir du trafic est :
    a) liveness b) readiness c) startup d) preStop

59. Dans Kafka, l'ordre des messages est garanti :
    a) globalement sur le topic b) par partition c) sur tout le cluster d) par consumer group

60. `Spring Cloud Gateway` remplace historiquement :
    a) Eureka b) Zuul c) Ribbon d) Hystrix

---

## Corrigés expliqués

**Partie 1**
1. **d** — `@EnableScheduling` est opt-in. `@SpringBootApplication` = Configuration + EnableAutoConfiguration + ComponentScan.
2. **b** — Constructeur : dépendances `final`, testable, échec au démarrage, pas de cycles cachés.
3. **c** — Singleton par contexte (pas global à la JVM si plusieurs contextes). Pas thread-safe pour autant.
4. **b** — `@ConditionalOnMissingBean` : l'auto-config recule devant un bean utilisateur.
5. **b** — Un singleton avec état mutable partagé nécessite synchronisation/concurrence ; les services sans état sont thread-safe.
6. **b** — Auto-invocation : le proxy AOP n'est pas traversé (idem private/final/static).
7. **c** — `RuntimeException` et `Error` ; checked non couvertes sans `rollbackFor`.
8. **c** — `REQUIRES_NEW` suspend l'existante et en crée une nouvelle indépendante (attention deadlocks).
9. **b** — Binding typé/structuré, relaxed binding, validation `@Validated`.
10. **c** — Seul `health` est exposé par défaut (et `info` dans ton projet).
11. **b** — Sur une méthode de classe `@Configuration` (ou `@AutoConfiguration`), pour déclarer un bean explicitement.
12. **b** — Injection unique dans le singleton ; pour une nouvelle instance à chaque fois : `ObjectProvider`, `@Lookup`, proxy scoped.
13. **b** — Après le démarrage du contexte/serveur et l'exécution des runners ; `ApplicationStartedEvent` est avant les runners.
14. **c** — `WebSecurityConfigurerAdapter` a été retiré (Security 6+), remplacé par le bean `SecurityFilterChain`.
15. **c** — Les arguments CLI priment sur les variables d'env, les fichiers et les propriétés par défaut.

**Partie 2**
16. **a** — `@RestController` = `@Controller` + `@ResponseBody`.
17. **c** — `ResponseEntity.created(URI)` ajoute 201 + header `Location`.
18. **c** — 403 Forbidden ; 401 = non authentifié/jeton invalide.
19. **b** — Problem Details for HTTP APIs (RFC 9457, ex-7807).
20. **b** — `MethodArgumentNotValidException` pour `@RequestBody` ; `BindException` pour `@ModelAttribute`/query.
21. **b** — CORS est appliqué par le navigateur via en-têtes et préflight OPTIONS ; curl/Postman l'ignorent.
22. **b** — Sans cookie d'authentification envoyé automatiquement, le vecteur CSRF disparaît ; sinon garder CSRF/SameSite.
23. **b** — `@RestControllerAdvice` (ou `@ControllerAdvice` + `@ResponseBody`).
24. **c** — GET, HEAD, OPTIONS, PUT, DELETE sont idempotents ; POST non, PATCH non garanti.
25. **b** — `Content-Disposition: attachment; filename="..."` (vs `inline`).

**Partie 3**
26. **b** — JPA est une spécification ; Hibernate l'implémente ; Spring Data JPA abstrait les repositories.
27. **b** — Le côté inverse (`mappedBy`) ne définit pas la colonne ; seul le propriétaire (`@JoinColumn`/`@JoinTable`) écrit la FK.
28. **b** — `@ManyToOne`/`@OneToOne` sont `EAGER` par défaut en JPA ; en pratique on les met `LAZY`.
29. **b** — Proxy sans requête immédiate ; l'accès déclenche le chargement, exception si absent.
30. **a, b, c** — `@EntityGraph`, `join fetch`, `@BatchSize`, projections DTO. `open-in-view=true` ne corrige pas le N+1, il le masque (et garde la session/connexion ouverte).
31. **b** — Plus de session ouverte pendant la sérialisation : les chargements lazy doivent être faits dans la transaction du service (map dans le service).
32. **b** — Hibernate pagine en mémoire (`HHH000104`) ; préférer `@EntityGraph`/batch/requêtes séparées.
33. **c** — 409 Conflict : l'état a changé entre lecture et écriture ; le client recharge et réessaie/résout.
34. **b** — `READ_COMMITTED` (PostgreSQL) ; MySQL InnoDB par défaut `REPEATABLE_READ`.
35. **c** — `IDENTITY` nécessite l'ID généré par la base à l'INSERT → pas de batch JDBC pour les inserts ; préférer `SEQUENCE` avec allocationSize.
36. **b** — Hibernate ne modifie pas le schéma ; il vérifie la correspondance et échoue au démarrage si écart (Flyway est la source de vérité).
37. **a** — Le contexte de persistance par transaction/session ; L2 est optionnel et partagé.
38. **b** — `LIKE '%...%'` (joker en tête) n'utilise pas un B-tree classique ; `pg_trgm` + index GIN/GiST (ou recherche plein texte) est adapté.

**Partie 4**
39. **b** — Signé (intégrité/origine) et encodé Base64URL → lisible ; jamais de secrets dans le payload (JWE si confidentialité).
40. **b** — `hasRole('ADMIN')` préfixe automatiquement `ROLE_` ; si l'autorité est `ADMIN`, utiliser `hasAuthority('ADMIN')`.
41. **c** — Implicit (et Password) sont dépréciés ; Code+PKCE pour utilisateur, Client Credentials pour service.
42. **b** — Hachage lent salé, non réversible, coût configurable (max 72 octets).
43. **b** — Usage unique : ancien révoqué, nouveau émis ; le token clair n'est renvoyé qu'une fois, le hash SHA-256 est stocké.
44. **b** — Signal de vol probable : révoquer toutes les sessions + 401.
45. **b** — `noRollbackFor` permet de commit la révocation puis renvoyer quand même l'échec d'authentification.
46. **b** — OAuth2 = autorisation déléguée (pas authentification) ; OIDC ajoute l'authentification.
47. **b** — Message/temps identiques pour email inconnu et mauvais mot de passe ; jamais de distinction.

**Partie 5**
48. **b** — Le cache d'`Integer` couvre −128 à 127 ; `128` créé deux fois → références différentes ; utiliser `equals`.
49. **b** — `List.of` est immuable ; `Arrays.asList` est de taille fixe mais permet `set`.
50. **b** — Visibilité et ordre des écritures ; `count++` reste non atomique → `AtomicInteger`/`LongAdder`/verrou.
51. **b** — Threads légers JVM pour I/O concurrente massive, sans pool ; pas d'accélération CPU, attention pinning/limites de dépendances.
52. **b** — Agrégat = entités/VO cohérents, racine unique, limites transactionnelles ; référencer les autres agrégats par ID.
53. **a** — Contexte, décision, alternatives, conséquences, statut, date ; versionné dans le dépôt.
54. **a** — `DispatcherServlet` route vers les handlers ; le contexte gère les beans ; les intercepteurs encadrent le handler.

**Partie 6**
55. **b** — Slice web (contrôleurs, filtres, advice), services/repositories à mocker via `@MockitoBean` ; ne charge pas la sécurité custom sans import.
56. **b** — Base embarquée par défaut (sauf `@AutoConfigureTestDatabase(replace=NONE)`/Testcontainers) ; transactions annulées.
57. **d** — Logs, métriques, traces = trois piliers ; les tests sont de la qualité, pas de l'observabilité.
58. **b** — Readiness = prêt à recevoir le trafic ; liveness = redémarrer si bloqué ; startup = protéger un démarrage lent.
59. **b** — Par partition uniquement ; même clé → même partition ; pas d'ordre global.
60. **b** — Zuul 1 (bloquant) est remplacé par Spring Cloud Gateway (réactif) ; Ribbon → LoadBalancer ; Hystrix → Resilience4j.

---

## Score et interprétation

- **≥ 54/60 (90 %)** : très solide, tu peux viser des postes confirmés/senior sur les bases.
- **45–53 (75–88 %)** : bon niveau ; revois les erreurs et les fichiers 12/13.
- **35–44 (58–73 %)** : bases correctes mais des trous ; refais les fichiers 01 à 04 en priorité.
- **< 35** : reprends le plan 7 jours sérieusement, en expliquant à voix haute et en refaisant le QCM quelques jours plus tard.

> Les questions pièges et de nuances (senior/architecte/auditeur) sont dans les fichiers 06, 12, 16, 17 et 18 : ce QCM couvre surtout les fondamentaux.
