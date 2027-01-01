# 05 — L'écosystème Spring

> « Spring Boot tout son écosystème » : savoir situer chaque projet Spring, dire à quoi il sert, quand l'utiliser, et ses pièges.
> Réponds toujours : **problème résolu → mécanisme → exemple → limites**.

---

## 1. Cartographie de l'écosystème

### Q1. Fais la carte de l'écosystème Spring.
| Famille | Projets | Rôle |
|---|---|---|
| **Core** | Spring Framework (IoC, DI, AOP, événements, validation, MVC, WebFlux, TX, JDBC) | Socle |
| **Boot** | Spring Boot (auto-config, starters, Actuator, DevTools) | Productivité / exécution |
| **Données** | Spring Data JPA/JDBC/R2DBC/MongoDB/Redis/Elasticsearch/Cassandra/LDAP, Spring Data REST | Accès aux données |
| **Web** | Spring MVC, WebFlux, Web Services (SOAP), GraphQL, HATEOAS, REST Docs, Session, WebSocket, RSocket | APIs / web |
| **Sécurité** | Spring Security, Authorization Server, OAuth2 Client/Resource Server, Vault, LDAP | AuthN/AuthZ |
| **Intégration** | Spring Integration, Batch, Cloud Stream, Cloud Function, Kafka, AMQP (RabbitMQ), Pulsar, JMS, Retry | Messagerie & traitements |
| **Cloud** | Spring Cloud Config, Gateway, Netflix Eureka, Consul, OpenFeign, LoadBalancer, CircuitBreaker (Resilience4j), Bus, Contract, Task, Vault, Kubernetes | Microservices |
| **Observabilité** | Micrometer, Micrometer Tracing, Actuator, Spring Boot Admin | Métriques/traces |
| **Productivité/Architecture** | Spring Modulith, Spring Shell, Spring Statemachine, Spring AI, Spring Native (AOT) | Modulaire, CLI, IA |
| **Tests** | Spring Test, Spring Boot Test, Testcontainers, REST Docs, Cloud Contract | Qualité |

Versions : Spring Boot choisit des versions alignées de Spring Framework, Security, Data, Hibernate (via BOM). Spring Cloud a des **release trains** (ex. `2025.0.x`) dont la compatibilité avec une version de Boot est **stricte** : vérifier la matrice de compatibilité avant de monter Spring Boot. Erreur classique : mélanger Boot 4 et un Spring Cloud prévu pour Boot 3 → `NoSuchMethodError`/incompatibilités.

### Q2. Spring Data : quels projets et pour quels usages ?
- **Spring Data JPA / JDBC / R2DBC** : relationnel (ORM vs SQL-first vs réactif).
- **Spring Data MongoDB** : documents, `MongoRepository`, `MongoTemplate`, requêtes dérivées, agrégations.
- **Spring Data Redis** : `RedisTemplate`, `CrudRepository` Redis (hash), `StringRedisTemplate`, pub/sub, streams, compteurs, TTL ; Jackson serializer.
- **Spring Data Elasticsearch** : index de recherche, repositories, `ElasticsearchOperations`, requêtes plein texte, pagination.
- **Spring Data Cassandra**, **LDAP**, **Neo4j**, **Couchbase**, **Gemfire**, **Apache Solr**, **DynamoDB** (community), **R2DBC**.
- **Spring Data REST** : expose automatiquement des repositories en HAL/JSON (`/articles`, `/clients`) avec pagination, ALPS, événements — très rapide pour du CRUD/prototypage, mais **risque** d'exposer le modèle et manque de contrôle métier ; à éviter pour une API publique soignée ou à sécuriser fortement.
- **Spécifications, `Example`, projections, auditing, pagination** transverses.

Pièges : `save()` non déterministe en NoSQL ; transactions MongoDB multi-documents (réplica set) ; `@Transactional` JPA inopérant sur Mongo ; index à créer explicitement (`@Indexed`, `@CompoundIndex` ou migrations) ; sérialisation des IDs ; pagination `Page` coûteuse sur MongoDB ; injection dans les requêtes `@Query` (SpEL, JSON) ; Redis comme cache ne doit jamais être source de vérité sans persistance/compréhension de l'éviction.

### Q3. Spring Batch : concepts, quand l'utiliser, pièges.
- **Batch** = traitement par lots de données (fichiers, DB→DB, etc.) avec reprise, statistiques, partitionnement.
- Concepts : **Job** (ensemble d'étapes), **Step** (une étape), **Chunk** (`ItemReader` → `ItemProcessor` → `ItemWriter`, `commit-interval`) ou **Tasklet** (logique unique), **JobRepository** (métadonnées d'exécution : `BATCH_JOB_INSTANCE`, `JOB_EXECUTION`, `STEP_EXECUTION`…), **JobLauncher**, **JobParameters** (identification d'une instance, `run.id`), **skip/retry** (`skipLimit`, `faultTolerant`), **restart** (reprendre un job échoué avec les mêmes paramètres), **partitioning** (grille/manager), **listeners** (`JobExecutionListener`, `StepExecutionListener`, `ChunkListener`, `ItemReadListener`), **readers/writers** (JDBC, JPA, FlatFile, JSON, XML, Mongo), **`@StepScope`** pour injection de paramètres.
- Déclenchement : `@Scheduled` + `JobLauncher` (ou Spring Cloud Data Flow / Spring Batch Admin/Kubernetes CronJob) ; éviter de lancer dans un contrôleur HTTP.
- Pièges : `ItemWriter` JPA et transactions (flush par chunk), `@StepScope` obligatoire pour `#{jobParameters['x']}`, jobs non idempotents relancés, `run.id` nécessaire pour relancer, mémoire sur gros fichiers (streaming reader), concurrence (un seul JobRepository partagé), migration du schéma Batch (JobRepository) via Flyway, ne pas confondre `@Scheduled` simple et Batch.
- Alternative moderne : Spring Batch 5+ (obsolète `@EnableBatchProcessing` pour la config par défaut), Spring Batch Remote Partitioning, ou des jobs plus simples via `JdbcTemplate`/Kafka/stream processing si le besoin n'est pas batch.

### Q4. Spring Integration : principes et cas d'usage.
- Implémentation des **Enterprise Integration Patterns** (Hohpe/Woolf) : messages, canaux (`DirectChannel`, `QueueChannel`, `PublishSubscribeChannel`, `ExecutorChannel`), endpoints, routeurs, filtres, transformateurs, splitters, aggregators, **gateways** (`@MessagingGateway`), adaptateurs (FTP, SFTP, file, JMS, AMQP, Kafka, HTTP, mail), polling, retry/error channel.
- Cas d'usage : intégration de systèmes hétérogènes, ETL léger temps réel, orchestration de flux (file → transformation → routeur → JDBC/SFTP), événements internes.
- DSL Java (`IntegrationFlow`) + annotations (`@ServiceActivator`, `@Transformer`, `@Router`, `@Splitter`, `@Aggregator`, `@InboundChannelAdapter`).
- Pièges : debugging de flux complexes (activer logs/debug, visualisation), transactions et channels asynchrones (perte de contexte de transaction/ordre), backpressure/queues non bornées (mémoire), gestion d'erreurs (`errorChannel`, `ErrorMessageStrategy`), préférer un broker/Spring Cloud Stream pour la communication inter-services.
- **Spring Cloud Stream** (au-dessus de Kafka/RabbitMQ) : bindings (`Supplier`/`Function`/`Consumer` ou `@StreamListener` historique), abstraction du broker, groupes de consommateurs, partitions, DLQ, retry, `spring.cloud.stream.bindings.*`. Voir fichier 07.

### Q5. Spring Cache : fonctionnement, pièges, stratégies.
- Activer `@EnableCaching` ; abstractions : `CacheManager` (`ConcurrentMapCacheManager` par défaut, `RedisCacheManager`, Caffeine, Ehcache, Hazelcast), `@Cacheable`, `@CachePut`, `@CacheEvict`, `@Caching`, `@CacheConfig`, `CacheResolver`, `KeyGenerator`.
- **`@Cacheable`** : retourne la valeur en cache si la clé existe, sinon exécute la méthode et stocke (sauf `unless`/`condition`). `@CachePut` exécute et met à jour. `@CacheEvict` supprime (avant/après, `allEntries`). `sync=true` contre le cache stampede.
- Pièges :
  - **Auto-invocation** (comme `@Transactional`) : appel interne → pas de cache.
  - Clé par défaut = `SimpleKeyGenerator` sur les paramètres ; objets doivent avoir `equals`/`hashCode` corrects ; définir explicitement `key = "#id"`.
  - **Sérialisation** : avec Redis, les objets mis en cache doivent être sérialisables (JSON/Java) et versionnés ; éviter de changer la structure sans invalider.
  - **TTL/éviction** : sans expiration, données périmées et mémoire saturée ; configurer TTL et politique (LRU/LFU) côté cache (Redis `allkeys-lru`, Caffeine `maximumSize`).
  - **Invalidation** : sur update/delete, `@CacheEvict` ; attention aux mises à jour en masse/DB directes qui ne passent pas par le service → données périmées. Pattern cache-aside : écrire en base puis invalider le cache (pas mettre à jour puis écrire, risque de désynchro en concurrence).
  - **Cohérence** : cache distribué = cohérence éventuelle ; ne pas cacher des données d'autorisation critiques sans TTL court.
  - **Cache stampede/breakdown/penetration** : `sync=true`/verrou, rafraîchissement anticipé, cache de valeurs nulles (sentinel avec TTL court), Bloom filter, rate limiting sur DB.
  - **Cache à plusieurs niveaux** (Caffeine local + Redis distribué) : complexité d'invalidation.
- Ton projet n'a pas de cache : piste d'évolution pour les référentiels (permissions, catégories), avec invalidation lors des changements d'utilisateurs/rôles.

### Q6. Spring Session : à quoi ça sert ?
- Sort la session HTTP du conteneur (Tomcat en mémoire) vers un stockage partagé : Redis, JDBC, Hazelcast, MongoDB.
- Permet le scaling horizontal sans sticky sessions, redémarrages sans perte de session, contrôle de l'expiration, événements de session.
- `spring-session-data-redis` + `@EnableRedisHttpSession` (ou auto-config Boot) ; cookie `SESSION` (configurable : nom, SameSite, secure, httpOnly).
- Pièges : sérialisation des attributs de session, sécurité (session fixation, cookie flags), temps de chargement Redis, nettoyage des expirations, sessions orphelines ; en API JWT stateless, Spring Session est inutile pour l'auth (mais peut servir pour d'autres états web).
- Alternative : Spring Session JDBC si pas de Redis.

### Q7. Spring Modulith : pourquoi, comment ?
- Framework pour structurer un **monolithe modulaire** : chaque module (package) a une API publique (package racine) et des types internes ; vérification des dépendances à la compilation/au test (`ApplicationModules.of(...).verify()`), documentation générée (C4/PlantUML), événements inter-modules via `ApplicationEventPublisher` + `@ApplicationModuleListener` (transactionnel, asynchrone), persistance d'événements (event publication registry) pour la fiabilité, remplacement progressif par des services/microservices.
- Avantage : retrouver la discipline des microservices dans un monolithe (frontières explicites, couplage contrôlé), bonne étape avant/alternative à l'extraction de microservices.
- Pièges : ne pas confondre avec OSGi/modules JPMS ; événements synchrones par défaut (latence) ; nécessite discipline d'équipe ; ne résout pas la scalabilité indépendante.

### Q8. Spring Events, `@Async`, scheduling : bonnes pratiques.
- Voir fichier 01 (événements, AOP). En plus :
  - **`@Async`** : activer `@EnableAsync` ; retour `CompletableFuture`/`Future`/`void` ; configurer un `TaskExecutor` (pool borné, nom de threads, `TaskDecorator` pour propager MDC/SecurityContext) ; ne pas utiliser l'executor simple par défaut pour la prod ; gérer les exceptions non observées (`AsyncUncaughtExceptionHandler`).
  - **`@Scheduled`** : `fixedDelay` (attente entre fin et début suivant), `fixedRate` (fréquence fixe), `cron` (expression à 6 champs : seconde minute heure jour mois jour-semaine, `?` supporté, fuseau `zone`), `initialDelay`. Activer `@EnableScheduling` ; ne pas lancer de traitement long sans verrou ; dans un cluster, plusieurs instances exécutent la tâche → **ShedLock** (`@SchedulerLock` avec table ou Redis), **Quartz** en mode cluster (JDBC JobStore), ou leader election K8s. Voir fichier 07.
  - Événements : préférer `@TransactionalEventListener(AFTER_COMMIT)` pour les effets externes ; pour la fiabilité → outbox (fichier 06).

### Q9. Spring Batch vs `@Scheduled` vs Spring Integration vs Kafka Streams vs Spring Cloud Stream : que choisir ?
| Besoin | Outil |
|---|---|
| Traitement périodique simple (nettoyage, rapport) | `@Scheduled` + ShedLock |
| Traitement par lots volumineux, reprise, stats, skip/retry | Spring Batch |
| Intégration de systèmes (fichiers, FTP, mail, transformations) | Spring Integration |
| Communication asynchrone entre services (événements) | Kafka/RabbitMQ (Spring Kafka/AMQP ou Spring Cloud Stream) |
| Traitement de flux continu avec état, fenêtres, jointures | Kafka Streams / Kafka Streams binder |
| Orchestration de workflow métier long (Saga) | Camunda/Temporal/Step Functions, ou événements + outbox maison |
| Jobs distribués planifiés | Quartz cluster / Kubernetes CronJob + Spring Batch |

### Q10. Spring Statemachine : quand et comment ?
- Modélise des **machines à états finis** (états, événements, transitions, guards, actions, hiérarchie, régions concurrentes, historique) avec persistance de l'état (JPA/Redis), configuration par builder ou `@EnableStateMachine`.
- Cas d'usage : cycle de vie de commande (ton projet a une machine à états en 6 statuts, potentiellement implémentable via Spring Statemachine ou plus simplement un `enum` + méthodes de transition métier + validation), workflow d'approbation, orchestration.
- Pièges : sur-ingénierie pour des machines simples (une enum + transitions explicites suffit souvent) ; persistance/concurrence de l'état ; transactions ; debugging.
- Ton projet : les transitions de `StatutCommande` sont contrôlées dans le service (règles métier) — savoir justifier : lisibilité, pas de dépendance supplémentaire, tests directs ; mentionner Spring Statemachine comme alternative si le workflow devient complexe.

### Q11. Spring GraphQL : principe et différences avec REST.
- Endpoint unique `/graphql`, schéma typé (SDL), requêtes/mutations/subscriptions, résolveurs (`@QueryMapping`, `@MutationMapping`, `@SchemaMapping`, `@BatchMapping` pour DataLoader/N+1), validation, introspection, GraphiQL.
- Avantages : le client demande exactement les champs voulus (pas d'over/under-fetching), agrégation de plusieurs services, typage fort.
- Inconvénients : cache HTTP difficile (souvent POST), complexité de sécurité/cost analysis (requêtes profondes/coûteuses → limite de profondeur/complexité, timeouts), N+1 côté résolveurs (DataLoader), moins standard que REST pour les intégrations publiques.
- Piège : `@SchemaMapping` sans DataLoader sur des listes → N+1 massif (même problème que JPA). REST vs GraphQL : choisir selon le client (mobile/front variés) et la maturité ; souvent REST + BFF suffit.

### Q12. Spring HATEOAS, REST Docs, Spring Web Services, Spring Shell.
- **HATEOAS** (`spring-boot-starter-hateoas`) : ajoute des liens hypermédia (`_links`, `RepresentationModel`, `Link`), `linkTo(...)`, `ControllerLinkBuilder`/`WebMvcLinkBuilder` ; Richardson niveau 3, découverte d'API, évolution. Peu utilisé en pratique, coûteux en maintenance ; à mentionner sans survendre.
- **Spring REST Docs** : génère de la documentation (Asciidoctor/Markdown) à partir de tests `MockMvc`/`WebTestClient` — la doc est testée donc fiable ; alternative/complément à Swagger (springdoc génère depuis le code). Contrat "design-first" vs "code-first".
- **Spring Web Services** : SOAP/WSDL (contract-first, XSD, `@Endpoint`, `@PayloadRoot`, WS-Security, WS-Addressing) ; encore présent en entreprise/banque/administration ; savoir dire que c'est un modèle différent (XML contractuel, WS-*), pas adapté au greenfield mais nécessaire en interop.
- **Spring Shell** (`@ShellComponent`, `@ShellMethod`) : CLI interactif ; commandes d'admin, outils internes. Spring Boot Admin pour superviser.
- **Spring Vault** : accès à HashiCorp Vault (secrets, dynamic credentials DB, rotation, transit) ; `@VaultPropertySource`, `VaultTemplate`, Kubernetes auth. Important pour l'audit/sécurité (pas de secrets en clair).

### Q13. Spring AI (et IA générative) : à quoi ça sert ?
- Abstraction Spring pour intégrer des LLM/embeddings/vector stores : `ChatClient`/`ChatModel`, prompts, templates, tool calling/function calling, `EmbeddingModel`, `VectorStore` (pgvector, Redis, Elasticsearch, etc.), RAG (retrieval augmented generation), advisors (memory, logging), observabilité (Micrometer), MCP (Model Context Protocol) dans les versions récentes.
- Cas d'usage : assistant documentaire, génération assistée, classification, recherche sémantique.
- Enjeux architecte/audit : confidentialité des données envoyées au fournisseur, injection de prompt, hallucinations, coûts/tokens, latence/timeouts, rate limits, traçabilité des réponses, évaluation qualité, fallback, PII ; ne pas exposer de clés API côté client ; journaliser sans données sensibles.
- Ne pas survendre : si pas utilisé dans ton expérience, dire ce que tu comprends du pattern RAG et des risques.

### Q14. Spring Boot Admin, Micrometer, Actuator : quel rôle dans l'observabilité ?
- Voir fichier 09. Actuator expose, Micrometer collecte, Prometheus stocke, Grafana affiche, Spring Boot Admin agrège l'UI.
- Piège audit : endpoints Actuator sensibles (`env`, `heapdump`, `threaddump`, `loggers`, `shutdown`, `gateway/routes`) exposés publiquement = fuite d'informations/déni de service. Restreindre (exposure include, management port séparé, sécurité, network policy).

### Q15. Spring Cloud et Spring Boot : compatibilité et pièges de version.
- Spring Cloud est un **train de versions** (`2025.0.x` pour Boot 4.x, `2024.0.x` pour Boot 3.4, etc. — vérifier la matrice officielle). Une version de Spring Cloud n'est testée qu'avec une plage précise de Boot.
- Le BOM Spring Cloud (`spring-cloud-dependencies`) gère les versions des composants Cloud ; ne pas fixer des versions incompatibles à la main.
- Spring Cloud 2022+ : plus de bootstrap par défaut (`spring.config.import=configserver:...`), Netflix Ribbon/Hystrix/Zuul 1 remplacés par Spring Cloud LoadBalancer / Resilience4j / Spring Cloud Gateway ; Sleuth remplacé par **Micrometer Tracing**.
- Pièges : Jackson 2/3 (Boot 4), Jakarta EE (Boot 3+), compatibility verifier (`spring-cloud.compatibility-verifier.enabled`), libs qui tirent des versions plus anciennes (ex. Guava, Jackson) → `dependency:tree`.

### Q16. Questions « écosystème » fréquentes (réponses courtes).
1. **À quoi sert Spring Retry ?** Réessayer une opération sur exception (annotations `@Retryable`, `@Recover`, `@Backoff`, `@CircuitBreaker` historique) ; aujourd'hui préférer **Resilience4j** (maintenu, intégré à Spring Boot). Retry uniquement pour erreurs transitoires et opérations idempotentes.
2. **Spring Cloud Contract ?** Tests de contrat **consumer-driven** côté producteur (génère des stubs/tests à partir de contrats Groovy/YAML) et côté consommateur (`StubRunner`) → détecte les ruptures d'API entre microservices sans déployer tout le système. Alternative : Pact.
3. **Spring Cloud Bus ?** Bus d'événements (AMQP/Kafka) pour propager des événements de configuration/refresh entre instances (ex. `/actuator/busrefresh`), combiné à Spring Cloud Config.
4. **Spring Cloud Task ?** Applications Spring Boot courtes (batchs/ETL éphémères) avec métadonnées d'exécution en base ; pour jobs ponctuels sur Kubernetes/Cloud.
5. **Spring Cloud Function ?** Fonctions `Supplier`/`Function`/`Consumer` portables (déployables comme microservice, dans un broker via Spring Cloud Stream, ou serverless AWS Lambda/Azure Functions).
6. **Spring Native / AOT ?** Compilation native GraalVM pour démarrage rapide/mémoire réduite (voir fichier 01 Q37).
7. **Spring Data REST est-il adapté à la prod ?** Prototypage/interfaces internes simples oui ; API publique/contrôlée non (manque de règles métier, exposition du modèle, sécurité fine, versioning).
8. **Différence Spring MVC et Spring WebFlux sur la sécurité ?** Même modèle Spring Security adapté aux deux (`SecurityWebFilterChain` en WebFlux, `SecurityFilterChain` en MVC) ; en WebFlux, le contexte réactif (`ReactiveSecurityContextHolder`) remplace le ThreadLocal.
9. **Spring Boot DevTools en prod ?** Non, dangereux (restart, remote dev) ; exclu du JAR packagé si `optional`.
10. **Lombok : faut-il l'utiliser en entretien ?** Oui si justifié : réduit le boilerplate, généré à la compilation ; inconvénients : couplage IDE/annotation processing, code généré invisible, bugs subtils (`@EqualsAndHashCode` sur entités, `@Data` sur JPA), records préférables pour DTO immuables. Dans ton projet, Lombok est limité et les DTO sont des records ; savoir expliquer ce choix.
11. **MapStruct vs mappers manuels ?** MapStruct génère le mapping à la compilation (perf, moins de code pour beaucoup de mappers) ; mappers manuels lisibles et explicites pour peu de champs (ton choix). Les deux se valent selon la taille du projet.
12. **Qu'est-ce que Spring AOP vs AspectJ ?** Spring AOP = proxying à l'exécution autour des méthodes de beans Spring (pas de self-invocation, pas de champs/constructeurs) ; AspectJ = weaving bytecode (compile/load time), plus puissant et plus complexe.
13. **À quoi sert Spring Validation ?** Intègre Jakarta Bean Validation (Hibernate Validator) avec Spring MVC/WebFlux/Services, messages i18n, groupes, validation de paramètres de méthode (`@Validated`).
14. **Qu'est-ce que Spring Security Authorization Server ?** Implémentation Spring d'un serveur OAuth2.1/OIDC (émission de tokens, clients, JWKS, consentement) ; alternative à Keycloak/Auth0/Entra ID.
15. **Quels projets Spring connais-tu pour les tests ?** `spring-boot-starter-test`, `spring-boot-testcontainers`, `spring-security-test` (`@WithMockUser`, `SecurityMockMvcRequestPostProcessors.jwt()`), `spring-cloud-contract`, `spring-restdocs`, `spring-batch-test`, `spring-kafka-test` (`EmbeddedKafka`), `@DataMongoTest`, `@WebFluxTest`.
