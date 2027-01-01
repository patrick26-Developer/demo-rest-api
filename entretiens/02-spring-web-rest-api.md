# 02 — Spring Web & API REST

> Questions fréquentes sur Spring MVC, la conception d'API REST, la validation, les erreurs, les filtres, CORS, la pagination, les uploads et les clients HTTP.
> Les pièges sont signalés par ⚠️.

---

## 1. Spring MVC — mécanique interne

### Q1. Décris le cycle d'une requête HTTP dans Spring MVC.
1. Le **conteneur servlet** (Tomcat) reçoit la requête et la transmet au `DispatcherServlet` (Front Controller), configuré par Spring Boot sur `/`.
2. Les **filtres servlet** s'exécutent autour (Spring Security, `RequestIdFilter`, CORS, encodage, compression).
3. Le `DispatcherServlet` interroge les `HandlerMapping` pour trouver le **handler** (méthode de contrôleur) correspondant à l'URL + méthode HTTP ; il récupère les `HandlerInterceptor` applicables.
4. Les `HandlerAdapter` invoquent la méthode : résolution des arguments (`@PathVariable`, `@RequestParam`, `@RequestBody` via `HttpMessageConverter`, `@ModelAttribute`, `@Valid`), puis exécution.
5. La valeur de retour est traitée par un `ReturnValueHandler` (`@ResponseBody` → `HttpMessageConverter` → JSON via Jackson ; `ResponseEntity` → statut/headers/corps ; vue → `ViewResolver`).
6. En cas d'exception : `HandlerExceptionResolver` → `@ExceptionHandler`/`@ControllerAdvice` → réponse d'erreur.
7. La réponse repart à travers les filtres ; le `DispatcherServlet` est « aware » de la requête.

**Piège :** Spring Boot enregistre `DispatcherServlet` automatiquement (`spring.mvc.servlet.path=/`), mapper par défaut. Les filtres s'exécutent **avant** le DispatcherServlet ; les intercepteurs **autour** du handler ; l'AOP **autour** du bean contrôleur/service.

### Q2. Différence entre filtre servlet, `HandlerInterceptor` et aspect AOP ?
| Mécanisme | Portée | Peut modifier la requête/réponse ? | Cas d'usage |
|---|---|---|---|
| `Filter` (servlet) | Toutes les requêtes, avant/après le DispatcherServlet | Oui (wrapping possible) | Sécurité, CORS, request ID/MDC, compression, logging, rate limiting |
| `HandlerInterceptor` | Autour du handler MVC (pré/post/après vue) | Accès à `HttpServletRequest`/`Response`, pas de wrapping du body | Vérifications liées au handler, timing, locale |
| AOP (`@Aspect`) | Autour des méthodes de beans Spring | Non (pas de contexte HTTP direct sauf injection) | Logs, métriques, transactions, cache, sécurité method-level |
| `OncePerRequestFilter` | Filtre garanti une exécution par requête (forward inclus) | Oui | JWT (`JwtAuthenticationFilter`), `RequestIdFilter` |

⚠️ Un filtre déclaré comme simple `@Component` qui étend `Filter` est enregistré automatiquement par Boot sur `/*` — il peut aussi s'exécuter deux fois s'il est aussi déclaré dans une `SecurityFilterChain` ou un `FilterRegistrationBean`. Dans Spring Security, un filtre de sécurité n'est **pas** un bean `@Component` typique ou doit être désactivé d'enregistrement auto. Vérifier l'ordre via `@Order`/`FilterRegistrationBean`/`addFilterBefore(...)`.

### Q3. `@Controller` vs `@RestController`, `@ResponseBody`, `@RequestMapping` ?
- `@Controller` : retourne un nom de vue (Thymeleaf/JSP) ou, avec `@ResponseBody`, un corps.
- `@RestController` = `@Controller` + `@ResponseBody` (sur la classe). Toutes les méthodes écrivent le corps directement (JSON).
- `@RequestMapping(method = RequestMethod.GET, path = "/x")` ou raccourcis `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`.
- `@RequestMapping` sur la classe définit un préfixe (`/api/v1/articles`).

### Q4. Explique les annotations d'extraction des paramètres.
| Annotation | Source | Exemple | Piège |
|---|---|---|---|
| `@PathVariable` | Segment d'URL | `/articles/{id}` | `@PathVariable("id")` ou nom si `-parameters` ; conversion échoue → 400/`MethodArgumentTypeMismatchException` |
| `@RequestParam` | Query string ou form-urlencoded | `?page=0&size=5` | `required=true` par défaut → 400 si absent ; `defaultValue` |
| `@RequestBody` | Corps HTTP (JSON) | `@RequestBody @Valid ArticleRequest req` | Un seul `@RequestBody` ; désérialisation Jackson ; erreur JSON → 400 (`HttpMessageNotReadableException`) |
| `@ModelAttribute` | Query + form (liaison objet) | Objet filtre | Utilise setters/constructeur ; énumération invalide → `BindException` → 400 |
| `@RequestHeader` | En-tête | `@RequestHeader("X-Request-Id")` | `required=false` si optionnel |
| `@RequestPart` | Partie multipart | fichier + métadonnées | Voir upload |
| `@AuthenticationPrincipal` | Principal du SecurityContext | `UserPrincipal p` | Null si non authentifié |
| `@CookieValue` | Cookie | — | Attention aux cookies non sécurisés |
| `@MatrixVariable` | Variables matricielles | rare | — |

⚠️ Un `record` comme `@ModelAttribute` : Spring peut l'instancier via le constructeur canonique si les noms de paramètres sont disponibles (`-parameters` activé par le parent Boot). Pour les filtres de liste, vérifier la liaison des enums et la normalisation.

### Q5. Comment fonctionne la validation Jakarta Bean Validation dans Spring MVC ?
- Ajouter `spring-boot-starter-validation` (Hibernate Validator).
- Annoter le DTO (`@NotBlank`, `@Email`, `@Size`, `@Positive`, `@PositiveOrZero`, `@DecimalMin`, `@Digits`, `@Min`, `@Max`, `@NotEmpty`, `@NotNull`, `@Pattern`, `@Future`…).
- Activer avec `@Valid` (ou `@Validated`) sur l'argument `@RequestBody` / `@ModelAttribute`.
- En cas d'échec : `MethodArgumentNotValidException` (body) ou `BindException` (query/model) → 400 avec détails.
- Validation en cascade : `@Valid` sur une collection/objet imbriqué.
- `@Validated` au niveau classe méthode pour les contraintes sur les paramètres et les **groupes** (`@Validated(OnCreate.class)`).
- Validator custom : annotation + `ConstraintValidator<MonAnno, MonType>`, enregistrement automatique par Spring.
- Erreur : renvoyer un format stable (dans ton projet `ProblemDetail` + carte `erreurs` champ → message), ne pas exposer les détails internes.

⚠️ Pièges :
- `@Valid` n'est **pas** exécuté sans l'annotation (ou `@Validated`) sur l'argument.
- La validation de service (`@Validated` sur le bean service) lève `ConstraintViolationException`, à traiter aussi.
- Les contraintes sur une entité JPA ne protègent pas l'API si le DTO n'est pas validé — valider le DTO.
- `@Email` accepte des adresses partielles sans domaine ; ne remplace pas une vérification d'email réelle.
- `@Size` sur un mot de passe : BCrypt limite à 72 octets ; penser à borner.

### Q6. Comment gérer proprement les erreurs d'une API REST ?
- **Point central** : `@RestControllerAdvice` + `@ExceptionHandler` (dans ton projet : `GlobalExceptionHandler`), qui convertit exceptions métier et techniques en réponses standard.
- Format standard **RFC 9457 / Problem Details** (`application/problem+json`) : `type`, `title`, `status`, `detail`, `instance`, + extensions (`code`, `requestId`, `erreurs`).
- Codes HTTP corrects : 400 validation, 401 non authentifié, 403 interdit, 404 introuvable, 409 conflit (doublon, `@Version`), 422 éventuellement, 429 trop de requêtes, 500 erreur interne, 503 indisponible.
- Ne jamais exposer stacktrace, message SQL, nom de table, classe interne. Logguer côté serveur avec corrélation (`X-Request-Id`/MDC), renvoyer un message générique + identifiant.
- Gérer aussi les erreurs **hors contrôleur** : 401/403 de la chaîne Spring Security (`AuthenticationEntryPoint`, `AccessDeniedHandler`), 404 (NoResourceFound/NoHandlerFound si configuré), erreurs de filtre, erreurs de désérialisation, erreurs de type de paramètre, 405, 415, 406.
- Un handler dédié pour `OptimisticLockException` / `ObjectOptimisticLockingFailureException` → 409 ; `DataIntegrityViolationException` → 409 (contrainte unique).
- Tester chaque famille d'erreur (ton `ErreursIntegrationTest`).

⚠️ Piège : mettre `server.error.include-message=always` ou `include-stacktrace=always` fuite des informations. Ton projet met tout à `never` et gère tout via ProblemDetail.

### Q7. Qu'est-ce qu'un `ResponseEntity` ? Quand l'utiliser vs retourner directement le DTO ?
`ResponseEntity<T>` encapsule statut + headers + body. Utile pour :
- créer : `201 Created` + header `Location` (ton projet le fait),
- pas de contenu : `204 No Content`,
- téléchargement : `200` + `Content-Type`, `Content-Disposition`, `Content-Length`,
- réponses conditionnelles (`ETag`, `304`), `202 Accepted`, etc.
Retourner directement le DTO (200 OK) est plus simple et lisible pour les GET/POST standards. `@ResponseStatus` sur une méthode/classe fixe le statut par défaut.

### Q8. Les méthodes HTTP et leurs propriétés (sécurité sémantique).
| Méthode | Rôle | Safe | Idempotent | Body |
|---|---|---|---|---|
| GET | Lire | Oui | Oui | Non (pas de body significatif) |
| HEAD | En-têtes seuls | Oui | Oui | Non |
| POST | Créer / action | Non | Non | Oui |
| PUT | Remplacer entièrement | Non | Oui | Oui |
| PATCH | Modifier partiellement | Non | Non (pas garanti) | Oui |
| DELETE | Supprimer | Non | Oui | Non |
| OPTIONS | Capacités / CORS | Oui | Oui | Non |

- **Safe** = pas d'effet de bord. **Idempotent** = rejouer la requête donne le même état final.
- `PUT` vs `PATCH` : PUT remplace la ressource complète (champs absents → null/écrasés), PATCH modifie partiellement (JSON Merge Patch, JSON Patch). En pratique, beaucoup d'API utilisent PUT pour une mise à jour partielle par simplicité — le dire si demandé.
- `POST` n'est pas idempotent : pour les paiements/commandes, prévoir une **clé d'idempotence** (`Idempotency-Key`) ou une contrainte unique métier.

### Q9. Les codes HTTP à connaître par cœur.
| Code | Signification | Quand l'utiliser |
|---|---|---|
| 200 OK | Succès avec corps | GET/PUT/PATCH |
| 201 Created | Ressource créée + `Location` | POST création |
| 202 Accepted | Traitement asynchrone accepté | POST long/queue |
| 204 No Content | Succès sans corps | DELETE/PUT sans retour |
| 301/302/307/308 | Redirections | 307/308 préservent méthode |
| 304 Not Modified | Cache conditionnel | ETag/If-None-Match |
| 400 Bad Request | Requête mal formée / validation | JSON invalide, champs invalides |
| 401 Unauthorized | **Non authentifié** (pas de token valide) | « Unauthorized » veut dire authentifie-toi ! |
| 403 Forbidden | Authentifié mais non autorisé | Permission manquante |
| 404 Not Found | Ressource inexistante | Ne pas révéler l'existence d'une ressource sensible si risque d'énumération |
| 405 Method Not Allowed | Méthode non supportée | + header `Allow` |
| 406 Not Acceptable | Négociation de contenu impossible | Accept non satisfiable |
| 408 Request Timeout | Timeout requête | — |
| 409 Conflict | Conflit d'état / doublon / verrou optimiste | Email déjà utilisé, version modifiée |
| 410 Gone | Ressource supprimée définitivement | — |
| 415 Unsupported Media Type | Content-Type non géré | JSON attendu, XML reçu |
| 422 Unprocessable Entity | Validation sémantique (débat 400 vs 422) | Erreurs métier structurées |
| 429 Too Many Requests | Rate limiting | + `Retry-After` |
| 500 Internal Server Error | Bug serveur | Jamais de détail technique |
| 502 Bad Gateway | Réponse invalide d'un upstream | Erreur passerelle/proxy |
| 503 Service Unavailable | Indisponible / surcharge / maintenance | + `Retry-After` |
| 504 Gateway Timeout | Timeout upstream | — |

⚠️ Piège : renvoyer 200 avec un champ `success:false` pour des erreurs. Les clients HTTP, gateways, métriques et caches se basent sur les statuts. Utiliser les bons codes.

### Q10. Qu'est-ce qu'une API REST ? Ses contraintes / maturité de Richardson ?
REST (Representational State Transfer, Fielding) : style architectural autour de ressources identifiées par URI, manipulées par des représentations (JSON/XML), via une interface uniforme (méthodes HTTP, statuts, HATEOAS), sans état côté serveur, avec cache.
- Niveaux de maturité de Richardson :
  0. Un seul endpoint / tunnel RPC (tout en POST).
  1. Ressources (plusieurs URIs).
  2. Verbes HTTP + codes de statut.
  3. HATEOAS (liens hypermédia dans les réponses) — rare en pratique.
- Bonnes pratiques : noms de ressources au pluriel (`/articles`), pas de verbes dans l'URL (`/articles/{id}`, pas `/getArticle`), hiérarchie (`/clients/{id}/commandes`), filtrage/tri/pagination via query string, versionnement, cohérence des noms JSON (`camelCase` ou `snake_case`, mais constant), documentation OpenAPI, contrat stable et rétrocompatible, erreurs standardisées, idempotence, sécurité.
- Exceptions : actions métier complexes → sous-ressource d'action (`POST /commandes/{id}/annulation`) ou endpoint dédié (`POST /auth/connexion`).

### Q11. Comment versionner une API ?
- **URI** (`/api/v1/...`) : simple, visible, cacheable ; c'est le plus répandu (ton projet).
- **Header** (`Accept: application/vnd.api+json;version=1` ou `X-API-Version`) : URL propre, moins visible/cacheable.
- **Query param** (`?version=1`) : simple mais moins propre.
- **Content negotiation** (media types dédiés) : rigoureux, plus complexe.
- Spring Framework 7 / Boot 4 propose un support intégré du versioning (`@RequestMapping(version = ...)`, stratégies header/path/query/media type) pour éviter les hacks maison.
Règles : versionner dès le début si API publique ; évolutions **rétrocompatibles** (ajout de champs optionnels, ne pas retirer/renommer) ; déprécier avec en-têtes (`Deprecation`, `Sunset`) et migration ; ne multiplier les versions majeures que si nécessaire.

### Q12. Comment gérer pagination, tri et filtres ?
- **Offset/limit (page)**: `page`, `size`, `sort=champ,desc` ; réponse avec `contenu`, `page`, `taille`, `totalElements`, `totalPages`, `premiere`, `derniere`. Simple, mais coûteux sur grandes offsets (`OFFSET 100000` scanne) et instable si données mutent (éléments sautés/doublons).
- **Curseur (keyset pagination)** : `after=<curseur>&size=20`, basé sur `(created_at, id)` trié, indexé ; performant et stable, mais pas de saut de page ni total facile.
- **Tri** : liste blanche des champs (`sort` → attribut JPA), jamais accepter un nom de champ arbitraire (500 Hibernate ou fuite du modèle). Ton projet : `PageUtils.construire` valide page ≥ 0, size 1..100, champ/direction, valeurs éclatées par Spring (`sort=prix,desc` → `["prix","desc"]` à recoller !).
- **Filtres** : query params liés à un objet filtre (`@ModelAttribute`) + `Specification` JPA pour les prédicats dynamiques (AND). Échapper les jokers `%`/`_`/`\` dans les `LIKE` (ton `SpecificationUtils.motifContient`), normaliser la casse en base avec `lower(...)`, indexer les colonnes filtrées.
- **Ne pas** construire de SQL/JPQL par concaténation → injection. Utiliser Criteria/JPA ou requêtes paramétrées.
- **Performance** : retourner des DTO/projections (pas d'entités), éviter le count si inutile ou le faire séparément, `@EntityGraph` pour les relations affichées.

### Q13. Comment gérer l'upload et le téléchargement de fichiers ?
- Endpoint `multipart/form-data` avec `@RequestPart("fichier") MultipartFile` + éventuels champs (`@RequestPart`/`@RequestParam`), ou `@ModelAttribute`.
- Limites : `spring.servlet.multipart.max-file-size`, `max-request-size` (ton projet 5MB/6MB), `file-size-threshold`, et vérification applicative.
- **Sécurité** : ne jamais faire confiance au nom de fichier ni au `Content-Type` déclaré ; vérifier les **magic bytes** (JPEG `FF D8 FF`, PNG `89 50 4E 47`, GIF `47 49 46`, WEBP `RIFF....WEBP`), taille, extension, éventuellement scan antivirus ; générer un nom interne (UUID), stocker hors webroot, empêcher le path traversal (`../`), restreindre les types servis.
- Servir avec un `Content-Type` sûr et `Content-Disposition: inline` (affichage) ou `attachment` (téléchargement) + `X-Content-Type-Options: nosniff`. Préférer un stockage objet (S3/MinIO) + URL signées en prod ; en base = BLOB (simple mais base lourde, streaming moins bon).
- **Streaming** : `StreamingResponseBody`/`Resource` pour éviter de charger tout en mémoire ; réponses avec `InputStreamResource`.
- **Cohérence** : écrire le fichier puis la métadonnée, ou l'inverse ? Ton projet supprime le binaire **après commit** (`afterCommit`) pour éviter un fichier supprimé alors que la transaction SQL a rollback. À l'inverse, un échec de suppression disque laisse un orphelin → tâche de nettoyage/compensation. En entretien, dire qu'il y a un compromis et mentionner le nettoyage.

### Q14. Qu'est-ce que CORS ? Pourquoi l'erreur CORS n'apparaît-elle que dans le navigateur ?
- **Same-Origin Policy** : un navigateur bloque par défaut les requêtes XHR/fetch vers une autre origine (schéma+hôte+port).
- **CORS** : le serveur autorise explicitement des origines via en-têtes (`Access-Control-Allow-Origin`, `-Methods`, `-Headers`, `-Credentials`, `-Max-Age`, `Access-Control-Expose-Headers`). Pour les requêtes non simples (ex. `Authorization` + `Content-Type: application/json`, ou PUT/DELETE), le navigateur envoie une **pré-vérification OPTIONS**.
- Configuration Spring : `CorsConfigurationSource` bean + `http.cors(Customizer.withDefaults())` (ou `@CrossOrigin` local). Ton projet : origines depuis `app.cors.allowed-origins`, méthodes, headers, exposés (`Content-Disposition`, `X-Request-Id`, `Location`), `allowCredentials=false`, `maxAge=3600`.
- CORS est une protection **navigateur**, pas serveur : Postman/curl ne l'appliquent pas. Ne jamais remplacer l'authentification par CORS. Ne pas mettre `*` avec `allowCredentials=true` (interdit par la spec).
- Piège microservices : gérer CORS au niveau de l'**API Gateway** (point d'entrée unique), sinon chaque service doit le refaire. Attention aux doublons d'en-têtes si gateway + service ajoutent `Access-Control-Allow-Origin`, et aux `OPTIONS` qui doivent être publics / ne pas passer par l'auth.

### Q15. CSRF : pourquoi le désactiver pour une API JWT ?
- **CSRF** exploite les cookies envoyés automatiquement par le navigateur (session) : un site tiers fait envoyer une requête authentifiée.
- Avec un jeton `Authorization: Bearer` stocké côté JS et **pas de cookie de session**, le navigateur n'ajoute pas le header automatiquement → risque CSRF réduit ; on désactive CSRF (`http.csrf(AbstractHttpConfigurer::disable)`) pour les API stateless.
- ⚠️ Si l'application utilise des **cookies** (même pour le refresh token), il faut CSRF (SameSite=Strict/Lax, jeton CSRF, double submit) ou un mécanisme équivalent. Ne pas désactiver CSRF par réflexe sans savoir pourquoi.
- XSS reste le danger principal si le token est dans `localStorage` : échapper/sanitiser, CSP, éviter les scripts tiers. Alternative : cookie `HttpOnly; Secure; SameSite=Strict` (protège du XSS mais introduit CSRF et nécessite CSRF protection).

### Q16. Quels en-têtes de sécurité et bonnes pratiques HTTP ?
- `Content-Type` correct (`application/json`, `application/problem+json`), `Accept` géré.
- HTTPS obligatoire (HSTS `Strict-Transport-Security`), redirection HTTP→HTTPS (au niveau proxy).
- `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Content-Security-Policy` (surtout front), `X-Frame-Options`/`frame-ancestors` (clickjacking).
- `Cache-Control` adapté : pas de cache sur les données sensibles (`no-store`), cache maîtrisé sur les ressources publiques (ETag, `max-age`).
- `Retry-After` sur 429/503.
- Ne pas exposer les versions serveur (`server` header), ni Swagger/Actuator en prod.
- Compression (`server.compression.enabled`), limites de taille de requête, timeouts.

### Q17. Comment documenter une API ? Swagger/OpenAPI ?
- **OpenAPI 3** : contrat standard (YAML/JSON) décrivant endpoints, schémas, réponses, codes, sécurité.
- **Swagger UI** : UI interactive pour explorer/tester (springdoc-openapi : `/swagger-ui.html`, `/v3/api-docs`).
- Annotations springdoc : `@Operation`, `@Parameter`, `@Tag`, `@ApiResponse`, `@Schema`, `@SecurityRequirement` ; ton projet configure `OpenApiConfig` + schéma `bearerAuth`.
- Générer depuis le code garde le contrat synchronisé ; mais pour API publique, un contrat "design-first" (OpenAPI écrit puis généré) est parfois préféré.
- Désactiver Swagger en prod (`springdoc.api-docs.enabled=false`, `swagger-ui.enabled=false`) ou le sécuriser.
- Alternatives : Spring REST Docs (tests génèrent la doc, très fiable), AsyncAPI (événements).

### Q18. Négociation de contenu, sérialisation Jackson : que retenir ?
- **Content negotiation** : Spring choisit le convertisseur selon `Accept` et `Content-Type` (JSON par défaut, XML si `jackson-dataformat-xml`). `produces`/`consumes` limitent les types acceptés ; sinon 406/415.
- **Jackson 3** (Boot 4) : annotations dans `tools.jackson` ? Les annotations historiques `com.fasterxml.jackson.annotation.*` restent utilisées (le module annotations reste `jackson-annotations`), mais le package `databind` change (`tools.jackson.databind`). Dans ton projet, ne pas mélanger Jackson 2/3 dans le classpath (`dependency:tree`).
- Annotations : `@JsonProperty`, `@JsonIgnore`, `@JsonInclude(NON_NULL)`, `@JsonFormat`, `@JsonValue`, `@JsonCreator`, `@JsonPropertyOrder`, `@JsonManagedReference`/`@JsonBackReference` ou `@JsonIgnoreProperties` pour les relations bidirectionnelles.
- Meilleure pratique : ne **jamais** sérialiser une entité JPA directement (cycles, lazy loading, champs sensibles, couplage du contrat au schéma). Utiliser des DTO records (ton projet) → contrat explicite, pas de fuite.
- Dates : `java.time` sérialisées en ISO-8601 (Boot 4) ; configurer timezone UTC ; éviter `java.util.Date`.
- Booléens/records : attention aux primitives nulles (Jackson 3 : `FAIL_ON_NULL_FOR_PRIMITIVES`) → utiliser wrappers `Boolean` pour les filtres optionnels (ton projet).
- Ignorer les champs inconnus à la désérialisation : décider consciemment (`FAIL_ON_UNKNOWN_PROPERTIES`), souvent `true` pour détecter les erreurs client, ou `false` pour tolérance rétrocompatible.

---

## 2. Clients HTTP et programmation réactive

### Q19. `RestTemplate`, `RestClient`, `WebClient`, `RestTemplateBuilder` : différences ?
| Client | Statut | Modèle | Cas d'usage |
|---|---|---|---|
| `RestTemplate` | Mode maintenance (plus d'évolutions majeures) | Bloquant, thread par appel | Legacy ; encore présent |
| `RestClient` | Recommandé (Spring 6.1+, Boot 3.2+) | Bloquant, API fluide moderne | Appels synchrones en MVC |
| `WebClient` | Recommandé pour le réactif | Non bloquant, Reactor (`Mono`/`Flux`) | WebFlux, streaming, forte concurrence I/O |
| `RestTemplate`/`RestClient` en MVC | OK | — | Avec virtual threads, `RestClient` bloquant reste simple et performant |
| Spring HTTP Interface (`@HttpExchange`) | Moderne | Déclaratif (comme Feign) par-dessus `RestClient`/`WebClient` | Clients REST typés, alternative légère à OpenFeign |
| OpenFeign (Spring Cloud) | Écosystème microservices | Déclaratif | Charge balancing, intégration Spring Cloud |

Bonnes pratiques clients : timeouts de connexion/lecture **obligatoires** (sinon threads bloqués indéfiniment), gestion des erreurs (`onStatus`/`ResponseErrorHandler`), retry prudent avec backoff + jitter **uniquement pour opérations idempotentes**, circuit breaker, métriques (Micrometer observation), pas de log du body sensible, réutilisation des clients (pool de connexions), TLS configuré.

### Q20. Quelles sont les limites d'un `RestTemplate` mal configuré ?
- **Pas de timeout par défaut** → thread bloqué, épuisement du pool Tomcat, cascading failure.
- **Retry sans idempotence** → double création/paiement.
- **Retry sans jitter** → tempête de requêtes (thundering herd) lors d'un rétablissement.
- **Codes 4xx traités comme 5xx** ou inversement ; ne pas retenter un 400/401/403/404/409.
- **Logs** : ne pas logguer les headers `Authorization` ni les bodies de carte bancaire/mots de passe.
- **Pool de connexions** : `RestClient`/`RestTemplate` sous le capot utilisent un client HTTP (JDK, Apache, Reactor Netty) ; configurer `maxConnections`, `connectTimeout`, `readTimeout`.

### Q21. Spring MVC vs Spring WebFlux : que choisir ?
| Critère | Spring MVC | Spring WebFlux |
|---|---|---|
| Modèle | Thread par requête (bloquant) | Événementiel non bloquant (Reactor, Netty) |
| Dépendances | Servlet API, Tomcat | Reactive Streams, Reactor Netty (ou Tomcat supporté) |
| Accès données | JPA/JDBC bloquant | R2DBC, Mongo reactif, Redis reactif ; JPA bloquant → à isoler |
| Force | Simplicité, écosystème, debugging | Forte concurrence I/O, streaming, backpressure |
| Backpressure | Non (via limites serveur) | Oui (`Flux`, `Mono`) |
| Piège | Épuisement du pool de threads si appels lents | Bloquer un thread event-loop (`block()`, JDBC) = catastrophe ; complexité, debug difficile |

**Réponse nuancée attendue :** « Par défaut MVC. WebFlux si besoin de streaming/SSE, de très nombreux appels I/O concurrents avec peu de threads, ou si toute la chaîne est réactive (R2DBC, clients réactifs). Avec Java 21+, les **virtual threads** (`spring.threads.virtual.enabled=true`) apportent une grande partie du bénéfice de scalabilité du non-bloquant en gardant la simplicité de MVC. Ne pas mélanger JPA bloquant dans une boucle WebFlux sans `boundedElastic`. »

### Q22. Qu'est-ce que le streaming SSE / WebSocket et comment les exposer ?
- **SSE (Server-Sent Events)** : flux unidirectionnel serveur→client sur HTTP (`text/event-stream`), reconnexion automatique, idéal notifications/progression. En MVC : `SseEmitter` ; en WebFlux : `Flux<ServerSentEvent<T>>`.
- **WebSocket** : bidirectionnel, persistant (Spring WebSocket + STOMP, ou `WebSocketHandler`). Utiliser pour chat/collaboration temps réel. Attention à la scalabilité (sessions en mémoire → nécessite broker/sticky sessions ou Redis pub/sub), sécurité (auth au handshake, validation des messages, origines).
- **Long polling** : fallback simple.
- Piège : derrière un proxy/load balancer, timeouts et buffering peuvent casser SSE/WebSockets (configurer proxy, `X-Accel-Buffering`).

### Q23. Comment gérer les tâches asynchrones / longues dans une API HTTP ?
- Ne pas bloquer la requête HTTP pour un traitement long : répondre `202 Accepted` + identifiant de tâche, traiter en asynchrone (`@Async`, file/message broker, Spring Batch, job queue) et exposer un endpoint de statut/résultat.
- Idempotence + suivi (table `jobs` : statut, progression, erreurs).
- Pour les erreurs d'un traitement asynchrone : logs/traces + retry/DLQ.
- Éviter `@Async` en mémoire seule si le traitement doit survivre à un crash → broker/DB job queue (ou outbox).

### Q24. Comment faire du rate limiting dans Spring Boot ?
- Filtre servlet ou filtre Spring Security, ou au niveau gateway (`RequestRateLimiter` Spring Cloud Gateway + Redis).
- Algorithmes : token bucket, leaky bucket, fixed window, sliding window log/counter.
- En mono-instance : Bucket4j en mémoire ; en cluster : Redis (scripts Lua atomiques), Bucket4j Redis, gateway.
- Réponse : `429 Too Many Requests` + `Retry-After` + headers `RateLimit-*` ; identifier par utilisateur/clé API/IP (attention aux proxys `X-Forwarded-For`).
- Différencier rate limiting (débit) et throttling/quota (volume) ; protéger aussi les endpoints d'authentification (brute force).

---

## 3. Pièges classiques (questions « senior »)

### Q25. Pourquoi ne faut-il pas exposer une entité JPA dans un contrôleur ?
- **Sécurité** : champs sensibles (`motDePasse`, jetons, données internes) exposés.
- **Sérialisation** : relations bidirectionnelles → récursion infinie / `StackOverflowError`, `LazyInitializationException` hors transaction, cycles Jackson, volume de données.
- **Couplage** : le schéma DB devient le contrat API ; toute migration casse les clients.
- **Sur-fetch/under-fetch** : pas de maîtrise des champs retournés.
- **Validation** : entités JPA avec contraintes ≠ validation d'entrée.
Solution : DTO records séparés (request/response), mappers explicites (ou MapStruct), jamais d'entité dans la couche web.

### Q26. Pourquoi le contrôleur ne doit-il pas être `@Transactional` ?
- La transaction doit englober la logique métier, pas la couche HTTP.
- Le contrôleur fait de la validation/binding ; si `@Transactional` est sur le contrôleur, la transaction s'ouvre avant et inclut la sérialisation, les conversions, etc. ; les appels à d'autres services deviennent ambigus.
- Un service public = une intention métier = une transaction ; les contrôleurs ne sont jamais transactionnels (règle de ton projet).

### Q27. Comment gérer un `LazyInitializationException` au niveau API ? (voir aussi fichier 03)
- Cause : accès à une association `LAZY` hors du contexte Hibernate (transaction fermée, `open-in-view=false`), souvent dans le mapper/contrôleur/Jackson.
- Solutions : charger ce dont on a besoin dans le service (`@EntityGraph`/`join fetch`), mapper **dans** la transaction, DTO projections, `@Transactional(readOnly=true)` sur la méthode qui construit la réponse. Éviter `EAGER` partout et `open-in-view=true` comme pansement.

### Q28. Comment gérer les conflits de concurrence dans une API REST ?
- **Verrou optimiste** (`@Version`) → `OptimisticLockException`/`ObjectOptimisticLockingFailureException` → mapper en `409 Conflict` avec message clair (recharger et réessayer côté client).
- **Verrou pessimiste** (`PESSIMISTIC_WRITE`) pour les sections critiques (stock) → attention aux deadlocks et timeouts, ordonner les accès.
- **Contraintes d'unicité** en base pour l'unicité réelle (email, référence) → `DataIntegrityViolationException` → 409 ; le check applicatif seul ne suffit pas (race condition).
- **Idempotence** pour les créations (clé d'idempotence/contrainte unique) ; opérations de stock en SQL atomique (`UPDATE stock SET qte = qte - ? WHERE id = ? AND qte >= ?`) ou verrou.
- Ton projet : `@Version` sur `BaseEntity` → 409 `CONFLIT_CONCURRENCE` ; commandes avec réservation/restauration de stock et machine à états.

### Q29. Que sont `@ControllerAdvice` et `@RestControllerAdvice` ?
- `@ControllerAdvice` : classe transversale pour `@ExceptionHandler`, `@InitBinder`, `@ModelAttribute` globaux. `@RestControllerAdvice` = + `@ResponseBody` (réponses JSON).
- Portée restreinte possible : `basePackages`, `assignableTypes`, `annotations`.
- Piège : l'ordre de résolution des `@ExceptionHandler` privilégie l'exception la plus spécifique, puis l'ordre des advices (`@Order`). Un handler qui attrape `Exception.class` peut masquer des problèmes → logger et renvoyer 500 générique ; ne pas avaler les exceptions des filtres de sécurité (hors DispatcherServlet → handlers dédiés `AuthenticationEntryPoint`/`AccessDeniedHandler`).

### Q30. `@Valid` vs `@Validated` ?
- `@Valid` (Jakarta) : déclenche la validation en cascade, s'applique aux arguments/paramètres, supporte `@Valid` sur champs/collections.
- `@Validated` (Spring) : variante Spring utilisée au niveau **classe** pour activer la validation des paramètres de méthodes et les **groupes** (`@Validated(Group.class)`), et au niveau bean service (`@Validated`).
- Piège : `@Validated` sur un contrôleur n'active pas la validation d'un `@RequestBody` si `@Valid` est absent (selon les cas) — mettre `@Valid` sur l'argument aussi.
- Groupes de validation : `@NotNull(groups=OnCreate.class)` ; `@Validated(OnCreate.class)` sur l'argument. Attention : si aucun groupe n'est précisé, seuls les contraintes `Default` sont validées.

### Q31. Comment gérer les dates et fuseaux horaires dans une API ?
- Stocker en UTC en base (`TIMESTAMPTZ` PostgreSQL, `hibernate.jdbc.time_zone=UTC`, `Instant`/`OffsetDateTime` côté Java).
- Sérialiser en ISO-8601 (`2026-12-20T10:15:30Z`) ; ne pas envoyer de dates locales ambiguës sans fuseau.
- `LocalDate` pour une date sans heure (date de naissance), `Instant` pour un instant absolu (audit), `ZonedDateTime` rarement pour l'API.
- Ne pas utiliser `java.util.Date`/`Calendar` (legacy, mutable, pièges).
- Attention aux tests et aux fuseaux serveur/DB.

### Q32. `@RequestParam` obligatoire vs optionnel, et gestion des erreurs de binding.
- `required=true` par défaut ; `defaultValue` rend optionnel.
- `Optional<T>` pour optionnel propre ; `@RequestParam Map<String,String>` pour tout capter (rare).
- Valeurs enum invalides → `MethodArgumentTypeMismatchException` (400) ; à gérer dans le `@RestControllerAdvice`.
- `@ModelAttribute` sur un objet avec erreurs → `BindException` ; renvoyer la carte des champs en erreur.
- Ne pas accepter de `sort`/`filter` arbitraires sans validation (voir Q12).

### Q33. Comment sécuriser une API contre les attaques courantes (côté web) ?
- **Injection SQL** : requêtes paramétrées/JPA/Criteria, jamais de concaténation ; attention aux `@Query(nativeQuery=true)` avec concat.
- **XSS** : échappement côté vue/front, `Content-Type` correct, jamais de HTML non échappé ; JSON n'est pas exécuté mais attention aux navigateurs qui renifflent (`nosniff`).
- **CSRF** : voir Q15.
- **IDOR** (accès direct à un objet) : vérifier l'autorisation **sur chaque ressource** (un utilisateur ne doit pas lire la commande d'un autre) ; ne pas se contenter de l'authentification.
- **Mass assignment** : ne pas lier directement l'entité ; DTO avec champs autorisés (éviter de recevoir `actif=true` ou `role=ADMIN` depuis un DTO non prévu).
- **Énumération de comptes** : message 401 générique identique email inconnu / mauvais mot de passe (ton projet).
- **Brute force** : rate limiting, verrouillage temporaire/backoff, captcha si exposition publique, journalisation.
- **SSRF** : si l'API appelle une URL fournie par l'utilisateur, valider/whitelister les schémas et hôtes (bloquer metadata cloud, localhost, IP privées).
- **Upload** : magic bytes, taille, noms générés, stockage hors racine web.
- **Déni de service** : limites de taille de requête, timeouts, pagination bornée, rate limiting, pas de regex catastrophiques.
- **Fuite d'informations** : erreurs génériques, Actuator/Swagger fermés en prod, pas de stacktrace, logs sans secrets.
- **Dépendances** : versions à jour, scan CVE (OWASP Dependency-Check, Dependabot/Renovate, Trivy).

### Q34. Questions pièges courtes (réponses attendues)
- **`@RequestBody` et `@RequestParam` dans la même méthode ?** Oui, combinables (ex. POST multipart ou body + query).
- **Peut-on avoir deux `@RequestBody` ?** Non, un seul corps ; regrouper dans un DTO.
- **Un GET peut-il avoir un body ?** Techniquement possible mais non standard, mal supporté par proxys/clients/caches → éviter.
- **`@RestController` retourne-t-il du HTML ?** Par défaut non : le contenu est écrit tel quel (String) ou sérialisé (JSON). Pour du HTML, `@Controller` + vue ou `produces = TEXT_HTML_VALUE` avec précaution.
- **`ResponseEntity<Void>` ?** Utile pour 204/201 sans corps (ou `ResponseEntity.noContent().build()`).
- **Comment retourner 201 avec Location ?** `ResponseEntity.created(URI.create("/api/v1/articles/" + id)).body(dto)`.
- **Pourquoi une erreur 401 au lieu de 403 ?** 401 = non authentifié / jeton invalide ; 403 = authentifié mais interdit. Ton projet renvoie 401 sans token et 403 pour permissions manquantes.
- **Que se passe-t-il si `@ExceptionHandler` est dans le contrôleur ET dans le `@RestControllerAdvice` ?** Le handler local du contrôleur a priorité.
- **Comment gérer un 404 pour une route inexistante en JSON ?** Personnaliser `NoResourceFoundException`/`NoHandlerFoundException` dans le handler global (sinon réponse par défaut whitelabel/JSON Boot). Ton projet gère les ressources inexistantes selon sa politique.
- **Différence `@GetMapping` et `@RequestMapping(method=GET)` ?** Sucre syntaxique, `@GetMapping` = `@RequestMapping(method = RequestMethod.GET)`.
- **Pourquoi `@PathVariable` avec un point tronque-t-il la valeur ?** Ancien piège d'extension de fichier (suffix pattern matching) : Spring moderne ne tronque plus par défaut ; utiliser `{filename:.+}` si nécessaire.
- **Comment désactiver la page d'erreur Whitelabel ?** `server.error.whitelabel.enabled=false` et/ou gérer les erreurs via `ErrorController`/ProblemDetail. En API, le handler global suffit pour les exceptions du DispatcherServlet.
- **`@ResponseStatus` vs `ResponseEntity` ?** `@ResponseStatus` fixe le statut (et éventuellement raison) de façon statique ; `ResponseEntity` est dynamique et permet headers/body.
