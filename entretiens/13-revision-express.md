# 13 — Révision express, flashcards & plan 7 jours

> Dernière ligne droite : plan de révision, top questions/réponses en une phrase, flashcards, checklist veille et jour J.

---

## 1. Plan de révision sur 7 jours (2 à 3 h/jour)

| Jour | Matin (1 h lecture active) | Après-midi (1 h oral) | Soir (30 min auto-test) |
|---|---|---|---|
| **J-7** | Fichiers 01 + 02 : Spring Boot core, MVC, REST, erreurs | Expliquer à voix haute : cycle de vie d'une requête Spring MVC + auto-configuration | QCM questions 1–15 |
| **J-6** | Fichier 03 : JPA/Hibernate/transactions | Expliquer N+1, OSIV, `@Transactional` pièges, propagation, verrous | Refaire les 20 pièges JPA |
| **J-5** | Fichier 04 : Spring Security/JWT | Expliquer chaîne de filtres + JWT/refresh + CSRF/CORS + OWASP | QCM questions 16–30 |
| **J-4** | Fichiers 05 + 07 : écosystème + Spring Cloud/messaging | Expliquer Spring Batch vs Scheduling, Kafka vs RabbitMQ, Resilience4j | Flashcards écosystème |
| **J-3** | Fichier 06 : microservices/architecture | Dessiner de mémoire : saga commande, outbox, URL shortener | QCM questions 31–45 |
| **J-2** | Fichiers 08 + 09 : Java/concurrence + tests/DevOps/observabilité | Expliquer JVM/GC, virtual threads, pyramide de tests, debug incident | Refaire « que retourne ce code ? » |
| **J-1** | Fichiers 10 + 11 : projet + scénarios | Répéter le pitch projet 2 min (chronométré) + 3 questions pièges du projet | Fichier 12 + 13 uniquement |
| **Jour J** | Relire pitch projet + top 60 ci-dessous + questions au recruteur | Simulation mentale : respirer, structurer | — |

**Méthode Feynman** : pour chaque sujet, explique en 2 min comme à un junior, sans notes. Si tu bloques, c'est le point à retravailler. **Entraîne-toi à voix haute** : l'oral révèle les trous de compréhension.

**Niveau senior/architecte/auditeur** : après J-2, ajoute une journée pour les fichiers 16, 17, 18 (architecture, audit, cas pratiques) ; pour un poste axé audit, privilégie 16–18 + 04 + 09 et prépare 2–3 exemples de gouvernance/revue.

---

## 2. Top 60 réponses en une phrase (à savoir par cœur)

1. **Spring Boot vs Spring** : Spring = socle IoC/AOP/MVC ; Boot = auto-configuration, starters, serveur embarqué, Actuator pour développeur vite.
2. **IoC/DI** : le conteneur crée et injecte les dépendances ; injection par constructeur avec champs `final`.
3. **Bean par défaut** : singleton (un par contexte), pas thread-safe si état mutable.
4. **Auto-configuration** : classes candidates conditionnelles (`@ConditionalOnClass/MissingBean/Property`) choisies selon classpath/config ; back-off si bean utilisateur.
5. **`@SpringBootApplication`** : `@SpringBootConfiguration` + `@EnableAutoConfiguration` + `@ComponentScan`.
6. **Scopes** : singleton (défaut), prototype, request, session, application, websocket.
7. **Cycle de vie bean** : instanciation → injection → `@PostConstruct` → BeanPostProcessors/proxies → usage → `@PreDestroy`.
8. **AOP** : proxies autour des méthodes publiques de beans ; auto-invocation/private/final non interceptés.
9. **`@Transactional` rollback** : par défaut sur `RuntimeException`/`Error` ; `rollbackFor` pour checked ; `noRollbackFor` pour commit malgré exception.
10. **Propagation défaut** : `REQUIRED` ; `REQUIRES_NEW` = transaction indépendante.
11. **`readOnly=true`** : optimisation Hibernate (pas de flush), pas un garde-fou.
12. **Profils** : `application-{profil}.properties`, `@Profile`, variables d'env prioritaires ; secrets hors dépôt.
13. **`@ConfigurationProperties`** : liaison typée + validation fail-fast (`@Validated`).
14. **Actuator** : health, info, metrics, prometheus… exposer le minimum et sécuriser.
15. **DispatcherServlet** : front controller → HandlerMapping → HandlerAdapter → contrôleur → convertisseur → vue/JSON.
16. **Filtre vs interceptor vs AOP** : servlet (toutes requêtes, wrapping) / handler MVC / beans Spring.
17. **`@RestController`** : `@Controller` + `@ResponseBody`.
18. **Validation** : `@Valid` sur le DTO + `@RestControllerAdvice` → 400 structuré (ProblemDetail).
19. **401 vs 403** : non authentifié/invalide vs authentifié sans droit.
20. **Codes clés** : 200, 201+Location, 202, 204, 400, 401, 403, 404, 409, 429, 500, 502, 503+Retry-After.
21. **Idempotence** : GET/HEAD/PUT/DELETE idempotents ; POST non ; clé `Idempotency-Key` pour créer sans doublon.
22. **CORS** : protection navigateur via en-têtes et préflight OPTIONS ; pas un contrôle d'accès serveur.
23. **CSRF** : attaque par cookies automatiques ; désactivable pour API stateless sans cookie de session ; sinon protéger (token/SameSite).
24. **JPA vs Hibernate vs Spring Data** : spécification vs implémentation ORM vs abstraction repositories.
25. **États entité** : transient, managed, detached, removed ; dirty checking au flush.
26. **`save`** : `persist` si nouvelle, `merge` (SELECT+UPDATE) sinon.
27. **`findById` vs `getReferenceById`** : requête immédiate vs proxy lazy.
28. **`LAZY` vs `EAGER`** : chargement différé vs immédiat ; mettre `@ManyToOne` en LAZY en pratique.
29. **N+1** : 1 + N requêtes ; corriger par `@EntityGraph`, `join fetch`, `@BatchSize`, projections DTO.
30. **`LazyInitializationException`** : accès lazy hors session ; mapper dans la transaction, `open-in-view=false`.
31. **OSIV** : session ouverte pendant la sérialisation ; garde une connexion et masque les N+1 → désactiver.
32. **Pagination + `join fetch` collection** : pagination en mémoire (HHH000104) → `@EntityGraph`/requêtes séparées.
33. **Cache L1 vs L2** : contexte de persistance par session vs cache partagé optionnel (invalidation complexe).
34. **Verrou optimiste vs pessimiste** : `@Version` + 409/retry vs `SELECT FOR UPDATE` bloquant (tx courte).
35. **Isolation PostgreSQL** : défaut `READ_COMMITTED` ; `SERIALIZABLE` coûteux ; verrous optimistes/contraintes souvent suffisants.
36. **ACID** : atomicité, cohérence, isolation, durabilité.
37. **Flyway + `ddl-auto=validate`** : migrations versionnées immuables source de vérité, Hibernate vérifie au démarrage.
38. **HikariCP** : pool borné et mesuré ; épuisement = tx longues/fuites/OSIV/requêtes lentes ; timeouts et métriques.
39. **Sécurité Spring** : `SecurityFilterChain`, `AuthenticationManager`/`DaoAuthenticationProvider`/`UserDetailsService`/`PasswordEncoder`.
40. **JWT** : `header.payload.signature` base64url, signé pas chiffré ; vérifier signature, `exp`, `iss`, `aud`, algorithme.
41. **Access + refresh** : access court stateless ; refresh long opaque haché en base, rotation + détection de réutilisation + révocation.
42. **Révocation JWT** : difficile sans état ; expiration courte + refresh révocable, rechargement utilisateur (ton projet), blacklist `jti`/version.
43. **BCrypt/Argon2** : hachage lent salé, jamais réversible ; BCrypt max 72 octets ; `matches` compare.
44. **`@PreAuthorize`** : contrôle fin par permission via SpEL avant l'appel ; `hasRole` attend `ROLE_`.
45. **OAuth2/OIDC** : autorisation déléguée vs authentification ; Authorization Code + PKCE (utilisateur) / Client Credentials (service).
46. **OWASP Top 10** : broken access control, crypto failures, injection, insecure design, misconfig, vulnerable components, auth failures, integrity failures, logging failures, SSRF.
47. **SOLID** : SRP, OCP, LSP, ISP, DIP (une phrase chacun + exemple Spring).
48. **Design patterns Spring** : Singleton (beans), Factory (BeanFactory), Proxy (AOP), Template Method (JdbcTemplate), Observer (événements), Strategy (PasswordEncoder), Chain (filtres), Adapter (HandlerAdapter).
49. **Streams** : lazy jusqu'à opération terminale, une seule consommation ; parallel streams pour CPU uniquement.
50. **HashMap** : buckets, hash, load factor 0.75, liste→arbre rouge-noir, rehash ; non thread-safe.
51. **Concurrence** : `synchronized` (exclusion+visibilité), `volatile` (visibilité seule), `Atomic`/CAS, `ExecutorService` borné, `ConcurrentHashMap`.
52. **Virtual threads** : threads légers JVM pour I/O massif, pas de pooling, attention pinning/limites de dépendances ; pas d'accélération CPU.
53. **JVM/GC** : heap young/old, meta, stacks, G1 par défaut, ZGC faible latence ; OOM heap/meta/direct/OOMKilled cgroup.
54. **`CompletableFuture`** : composition async (`thenApply/Compose/Combine/allOf/handle`) ; exécuteur dédié ; ne pas ignorer les exceptions.
55. **Tests** : pyramide ; `@SpringBootTest` complet, `@WebMvcTest` slice web, `@DataJpaTest` slice JPA (attention H2), Testcontainers pour la fidélité.
56. **`@Transactional` en test** : rollback, données invisibles d'un autre thread (RANDOM_PORT), flush différé.
57. **Microservices** : par capacité métier/bounded context, database per service, autonomie ; coût distribué ; monolithe modulaire d'abord.
58. **Cohérence distribuée** : saga (compensations), outbox (double write), idempotent consumer, at-least-once + idempotence = effectively-once.
59. **Kafka vs RabbitMQ** : log persistant/partitions/replay/haut débit vs files/routage riche/DLQ/tâches.
60. **Résilience** : timeout, retry+backoff+jitter (idempotent), circuit breaker, bulkhead, rate limiter, fallback, backpressure, load shedding.
61. **Observabilité** : logs (corrélés), métriques (RED/USE, p95/p99), traces (OpenTelemetry) ; golden signals, SLO/error budget.
62. **K8s** : Deployment/Pod/Service/Ingress/ConfigMap/Secret, probes liveness (redémarrer) vs readiness (trafic), resources requests/limits, graceful shutdown, HPA.
63. **CI/CD** : build → tests → analyse qualité/sécurité → artefact signé → staging → prod (rolling/blue-green/canary), GitOps, rollback, migrations expand/contract.
64. **12-factor** : config env, stateless, logs flux, build/release/run, disposability, dev/prod parity, admin processes.
65. **Architecte** : attributs de qualité mesurables, ADR, C4, ATAM, trade-offs, dette technique, DORA, FinOps, STRIDE, SLO.
66. **Audit** : risques (vulnérabilité × menace × impact), contrôles, preuves, moindre privilège, séparation des tâches, audit trail, ISO 27001/SOC 2/RGPD, PCA/PRA/RTO/RPO, revue des changements, chaîne d'approvisionnement.

---

## 3. Flashcards (masque la colonne de droite)

### Spring Boot
| Question | Réponse |
|---|---|
| Que fait `@EnableAutoConfiguration` ? | Charge les auto-configurations conditionnelles selon classpath/config |
| Comment exclure une auto-config ? | `@SpringBootApplication(exclude=...)` ou `spring.autoconfigure.exclude` |
| Comment voir les conditions évaluées ? | `--debug` ou Actuator `/conditions` |
| Différence `@Bean`/`@Component` ? | Méthode de config vs classe scannée |
| Pourquoi l'injection constructeur ? | Immuabilité, testabilité, échec au démarrage, pas de cycles cachés |
| Que fait `@Lazy` ? | Proxy, initialisation au premier usage |
| Runner après démarrage ? | `ApplicationRunner`/`CommandLineRunner` (ordre `@Order`) |
| Événement « prêt » ? | `ApplicationReadyEvent` |
| Profil actif ? | `spring.profiles.active`, défaut `spring.profiles.default` |
| Validation config ? | `@ConfigurationProperties` + `@Validated` + `@ConfigurationPropertiesScan` |
| Endpoint Actuator santé ? | `/actuator/health` (probes liveness/readiness si activé) |
| Pourquoi `@Configuration(proxyBeanMethods=false)` ? | Évite les proxies CGLIB (auto-configs) |
| Changer le port ? | `server.port` / `--server.port` / `SERVER_PORT` |
| Arrêt propre ? | `server.shutdown=graceful` + timeout |

### Web/REST
| Question | Réponse |
|---|---|
| Annotations d'injection de paramètres ? | `@PathVariable`, `@RequestParam`, `@RequestBody`, `@ModelAttribute`, `@RequestHeader` |
| Gérer les erreurs globalement ? | `@RestControllerAdvice` + `@ExceptionHandler` → `ProblemDetail` |
| Statut création + Location ? | `ResponseEntity.created(uri).body(dto)` |
| `@Valid` vs `@Validated` ? | Validation argument vs validation méthode/groupes |
| Filtre vs interceptor ? | Servlet (toutes requêtes) vs autour du handler MVC |
| CORS préflight ? | Requête `OPTIONS` avant les requêtes non simples |
| Pagination curseur ? | Clé stable `(created_at, id)` au lieu d'offset |
| Upload sécurisé ? | Taille, whitelist, magic bytes, nom généré, stockage hors webroot |
| RestClient vs WebClient ? | Bloquant moderne vs réactif non bloquant |
| 404/405/415/406 ? | Inexistant / méthode non permise / type non supporté / type accepté non satisfiable |
| ProblemDetail ? | RFC 9457 : type, title, status, detail, instance + extensions |
| Versionner une API ? | URI `/v1`, header, query, media type ; rétrocompatibilité d'abord |

### JPA/DB
| Question | Réponse |
|---|---|
| `mappedBy` ? | Côté inverse, ne définit pas la colonne FK |
| `orphanRemoval` ? | Supprime l'enfant retiré de la collection |
| `@Enumerated` ? | Toujours `STRING` pour stabilité |
| Optimistic lock exception → HTTP ? | 409 Conflict |
| `@Modifying` ? | Requête update/delete JPQL/native + `@Transactional` + `clearAutomatically` |
| `Specification` ? | Prédicat Criteria dynamique combinable, avec `JpaSpecificationExecutor` |
| Projections ? | Interface (proxy) ou DTO constructor expression (perf/contrôle) |
| Batch inserts ? | `hibernate.jdbc.batch_size`, `order_inserts`, éviter `IDENTITY`, `flush/clear` |
| Index composite ? | Colonnes d'égalité d'abord, puis plage/tri |
| `EXPLAIN ANALYZE` ? | Plan réel PostgreSQL avec temps/lignes/buffers |
| `ON CONFLICT DO NOTHING` ? | Upsert/idempotence PostgreSQL |
| `FOR UPDATE SKIP LOCKED` ? | File de jobs sans contention |
| Migration sans downtime ? | Expand-contract, index `CONCURRENTLY`, backfill par lots |
| `ddl-auto` prod ? | `validate` ou `none` (jamais update) |

### Sécurité
| Question | Réponse |
|---|---|
| Où est stocké le contexte de sécurité ? | `SecurityContextHolder` (ThreadLocal par défaut) |
| Différence `Authentication`/`UserDetails` ? | Résultat d'authentification (principal+authorities) vs source des données utilisateur |
| Pourquoi recharger l'utilisateur ? | Révocation/changement de rôle immédiat |
| Rotation refresh token ? | Un seul usage, ancien révoqué, réutilisation → révocation globale |
| Traiter `JwtException` ? | Retourner vide/401 générique, logguer en DEBUG |
| Secret JWT taille ? | ≥ 256 bits (HS256), ≥ 512 bits pour HS512 ; hors code, rotation |
| Rôles vs permissions ? | Rôles = groupes de permissions ; contrôle fin par permission |
| Protéger contre brute force ? | Rate limiting, verrouillage/backoff, MFA, messages génériques |
| Audit trail ? | Journal immuable des actions sensibles (qui/quoi/quand/résultat) |
| Sécurité des images Docker ? | Non-root, minimale, épinglée, sans secrets, scannée, signée |

### Microservices/messaging
| Question | Réponse |
|---|---|
| Saga ? | Transactions locales + compensations, cohérence éventuelle |
| Outbox ? | Table d'événements dans la même tx + relais/CDC |
| Idempotent consumer ? | Déduplication messageId/contrainte unique dans la même transaction |
| Kafka partition ? | Unité d'ordre et de parallélisme ; clé hashée → même clé = même partition |
| Consumer group ? | Charge répartie entre consumers, une partition par consumer max |
| Offset commit ? | Après traitement pour at-least-once |
| DLT/DLQ ? | Messages en échec après retries, à monitorer et rejouer |
| Circuit breaker états ? | FERMÉ, OUVERT, SEMI-OUVERT |
| Retry ? | Transitoire + idempotent, backoff exponentiel + jitter, limité |
| Pattern double write ? | DB + broker non atomiques → outbox ou idempotence/compensation |
| API Gateway ? | Point d'entrée : routage, TLS, auth grossière, rate limit, CORS, tracing |
| Service discovery K8s ? | DNS/Service natif (souvent préféré à Eureka) |
| Config centralisée ? | Spring Cloud Config (Git) + Vault (secrets) |
| Tracing actuel ? | Micrometer Tracing (Brave/OTel), Sleuth supprimé |
| Resilience4j ? | CB, Retry, Bulkhead, RateLimiter, TimeLimiter (remplace Hystrix) |

### Java/tests/DevOps
| Question | Réponse |
|---|---|
| Pourquoi `String` immuable ? | Sécurité, pool, hash stable, thread-safe |
| `equals`/`hashCode` ? | Mêmes champs, cohérents, sinon Map/Set cassés |
| `HashMap` collision ? | Liste chaînée → arbre rouge-noir (≥8, capacité ≥64) |
| `volatile` ? | Visibilité + ordre, pas atomicité |
| Deadlock ? | 4 conditions ; prévenir par ordre de verrous/transactions courtes |
| Fuite `ThreadLocal` ? | Pool réutilise threads → `remove()` dans `finally` |
| Virtual threads ? | I/O concurrente massive, pas de pool, pas de gain CPU |
| GC par défaut ? | G1 ; ZGC/Shenandoah faible latence |
| OOMKilled ? | Limite cgroup dépassée (heap+meta+threads+direct) |
| `@WebMvcTest` ? | Slice web, mocker les services |
| `@DataJpaTest` ? | Slice JPA, rollback, DB embarquée par défaut (attention H2) |
| Testcontainers ? | Vraies dépendances en conteneurs pour tests fidèles |
| Mockito `@MockitoBean` ? | Remplace un bean dans le contexte (remplace `@MockBean` déprécié) |
| Risque de `@Transactional` en test ? | Rollback et données invisibles des autres threads |
| Readiness vs liveness ? | Recevoir trafic vs être redémarré |
| RTO/RPO ? | Délai max de rétablissement / perte max de données |
| SLI/SLO/SLA ? | Mesure / objectif interne / contrat client |
| DORA metrics ? | Fréquence déploiement, lead time, change failure rate, MTTR |
| 12-factor ? | Config env, stateless, logs flux, build/release/run, parité, disposability |

---

## 4. Checklist la veille et le jour J

### La veille
- [ ] Relire le pitch projet (2 min) et les 10 questions pièges du projet (fichier 10).
- [ ] Relire les tableaux comparatifs (fichier 12) et le top 60 (ci-dessus).
- [ ] Préparer 2–3 questions à poser au recruteur (voir fichier 15).
- [ ] Préparer ses exemples STAR (projet, conflit, échec, apprentissage, pression).
- [ ] Vérifier l'offre : entreprise, produit, stack annoncée, poste, niveau, lieu/télétravail.
- [ ] Préparer logistique : lien visio/casque/micro, chemise, eau, CV, carnet virtuel, environnement calme, test technique éventuel (IDE lancé, Maven/Gradle, JDK).
- [ ] Dormir 7–8 h ; pas de bourrage de dernière minute après minuit.

### Le jour J
- [ ] Arriver 5–10 min en avance (visio : se connecter 2 min avant, caméra/micro testés).
- [ ] Se présenter en 30 s : prénom, parcours, rôle actuel, pourquoi ce poste.
- [ ] Écouter la question jusqu'au bout, reformuler si besoin, répondre structuré (définition → mécanisme → exemple → limite).
- [ ] Si on ne sait pas : le dire, expliquer ce qu'on sait, comment on chercherait/validerait — jamais inventer.
- [ ] Montrer sa démarche : hypothèses, trade-offs, sécurité, tests, observabilité, coût.
- [ ] Poser des questions : équipe, stack réelle, legacy, tests/CI, déploiement, astreinte, dette, roadmap, processus de décision.
- [ ] Envoyer un mot de remerciement dans les 24 h (bref, personnalisé, réaffirmer l'intérêt).

### Comportements qui éliminent (à éviter absolument)
- Prétendre connaître ce qu'on ignore et se faire démasquer par les relances.
- Ne répondre que par des définitions sans exemple ni compréhension du « pourquoi ».
- Nier les limites d'un choix technique (« mes microservices n'ont aucun inconvénient »).
- Ne pas connaître son propre CV/projet (impossible d'expliquer une ligne du projet).
- Critiquer méchamment l'ancien employeur/équipe.
- Parler négativement de soi (« je ne sais pas faire grand-chose ») ou être arrogant.
- Ignorer les questions de sécurité/tests/qualité comme si c'était secondaire.
- Ne poser aucune question à la fin.
- Se disperser sur une question : répondre à côté parce qu'on récite un sujet appris.
- Mentir sur le salaire/prétentions ou sur des diplômes/certifications.
