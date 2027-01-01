# 07 — Spring Cloud, résilience et messagerie (focus pratique)

> Complète le fichier 06 (architecture) avec les **composants Spring** concrets, la configuration et les pièges de version.
> En entretien : citer le composant, son rôle, son remplaçant historique (Hystrix, Ribbon, Zuul, Sleuth) et le piège associé.

---

## 1. Spring Cloud — vue d'ensemble

### Q1. Qu'est-ce que Spring Cloud ? Quels sont ses composants historiques et actuels ?
Spring Cloud est un ensemble de projets qui implémentent les **patterns distribués** (configuration, découverte, routage, résilience, tracing, messaging) au-dessus de Spring Boot. Ce n'est pas un produit unique : chaque composant a son starter et son train de versions.

| Besoin | Composant actuel | Ancien / remplacé |
|---|---|---|
| Configuration centralisée | Spring Cloud Config (+ Vault) | — |
| Découverte de services | Spring Cloud Netflix Eureka, Spring Cloud Consul, Kubernetes DNS | — |
| API Gateway | Spring Cloud Gateway (MVC ou WebFlux/Server) | Netflix Zuul 1 |
| Load balancing client | Spring Cloud LoadBalancer | Netflix Ribbon |
| Appels HTTP déclaratifs | Spring Cloud OpenFeign, Spring HTTP Interfaces | — |
| Résilience | **Resilience4j** (intégré via Spring Cloud Circuit Breaker) | Netflix Hystrix (en maintenance) |
| Tracing distribué | **Micrometer Tracing** (Brave/OTel) | Spring Cloud Sleuth (supprimé) |
| Bus d'événements | Spring Cloud Bus | — |
| Streaming/messaging | Spring Cloud Stream (+ Kafka/Rabbit binders), Spring Cloud Function | — |
| Contrats | Spring Cloud Contract | — |
| Secrets | Spring Cloud Vault | — |
| Jobs éphémères | Spring Cloud Task | — |
| Kubernetes | Spring Cloud Kubernetes (discovery, config, loadbalancer) | — |

⚠️ Piège version : Spring Cloud suit des **release trains** (`2025.0.x`, `2024.0.x`…) compatibles avec des versions précises de Spring Boot. Toujours vérifier la matrice officielle avant de changer Boot. Les vieux tutoriels mélangent Spring Boot 2/3 et Hystrix/Sleuth → ne pas les réciter.

### Q2. Spring Cloud Config : comment ça marche ?
- **Config Server** (`@EnableConfigServer`, `spring-cloud-config-server`) sert des propriétés depuis un backend : Git (le plus courant), Vault, JDBC, système de fichiers, AWS S3. Conventions de noms : `{application}-{profile}.properties/yml`, `application.yml` partagé, `{application}.yml` par défaut.
- **Config Client** : `spring-cloud-starter-config` + `spring.config.import=configserver:http://config-server:8888` (obligatoire depuis Spring Cloud 2020+, plus de `bootstrap.yml` par défaut). Le client récupère la config au démarrage ; échec au démarrage si le serveur est absent, sauf `optional:` ou `fail-fast=false`/retry.
- **Rafraîchissement** : `@RefreshScope` sur les beans dont la config doit être rechargée, `POST /actuator/refresh` (client), ou Spring Cloud Bus (`POST /actuator/busrefresh`) pour toutes les instances via AMQP/Kafka.
- **Sécurité** : Config Server peut être sécurisé (Basic/OAuth2) ; support du chiffrement (`{cipher}...`) avec clé symétrique ou asymétrique (keystore) → le serveur déchiffre pour les clients ; ⚠️ préférer Vault/KMS pour les vrais secrets ; ne jamais exposer `/actuator/env` (fuite de secrets) ; audit/traçabilité Git des changements.
- Pièges : SPOF du Config Server (haute dispo, répliques), ordre de priorité des propriétés (config server vs local vs env), `@RefreshScope` recrée le bean (perte d'état, proxies), pas de refresh automatique sans Bus, dépendance circulaire au démarrage (le client a besoin du serveur pour démarrer), secrets dans Git.

### Q3. Eureka : fonctionnement et pièges.
- Serveur Eureka (`@EnableEurekaServer`) : registre de services ; client (`@EnableDiscoveryClient`, starter `spring-cloud-starter-netflix-eureka-client`) s'enregistre au démarrage (instance host/port/health/metadata), envoie des **heartbeats** (défaut 30 s), récupère le registre localement (cache client 30 s) et renouvelle.
- **Self-preservation** : si Eureka perd trop de heartbeats (partition réseau), il cesse d'expulser les instances pour ne pas vider le registre → en dev/test, on le désactive souvent (`eureka.server.enable-self-preservation=false`) pour voir les arrêts rapidement.
- **AP** (cohérence éventuelle, disponible) plutôt que CP : convient à la découverte de services.
- Intégration LoadBalancer : `@LoadBalanced RestClient.Builder`/`RestTemplate`, appels par `http://NOM-SERVICE/...` ; avec OpenFeign, le nom du service dans `@FeignClient(name = "...")`.
- Pièges : instance unhealthy mais toujours enregistrée (configurer health check Actuator + `eureka.client.healthcheck.enabled=true`), cache de registre qui retarde la bascule, environnement Docker/K8s (préférer DNS K8s), zones/régions, self-preservation en local.

### Q4. Spring Cloud LoadBalancer : comment l'utiliser ? stratégies ?
- Remplace Ribbon. Côté client : un `ServiceInstanceListSupplier` (depuis Eureka/Consul/K8s/statique) + un `ReactorLoadBalancer` (par défaut `RoundRobinLoadBalancer`, aussi `RandomLoadBalancer`).
- Utilisation : `@LoadBalanced` sur `RestClient.Builder`/`RestTemplateBuilder`/`WebClient.Builder`, ou via OpenFeign. Le host de l'URL devient le **serviceId** (`http://commandes/api/...`).
- Configuration custom : `@LoadBalancerClient(name = "commandes", configuration = MaConfig.class)` ; attention : la classe de config ne doit **pas** être dans le component scan global (sinon appliquée à tous les clients) → la placer dans un package séparé non scanné, ou utiliser `@LoadBalancerClients(defaultConfiguration=...)`.
- Pièges : caching des instances, health checks, retry sur une autre instance (configurer `spring.cloud.loadbalancer.retry.*`), appels directs hors load balancer (URL en dur), mélange avec `@LoadBalanced` et `WebClient` réactif.

### Q5. Spring Cloud OpenFeign : fonctionnement, config, pièges.
- Client HTTP **déclaratif** : interface annotée `@FeignClient(name = "service-commandes", url = "${...}")` avec méthodes `@GetMapping`/`@PostMapping` ; Spring génère l'implémentation (proxy) via load balancer + client HTTP (par défaut `HttpURLConnection`/Apache/OkHttp selon config ; ⚠️ configurer timeouts et pooling, sinon mauvaises perfs).
- Config par client : `@FeignClient(configuration = MonFeignConfig.class)` (classe **hors** scan global) ; `feign.client.config.default.connectTimeout/readTimeout/loggerLevel` ; intercepteurs (`RequestInterceptor` pour propager le token/`X-Request-Id`) ; `ErrorDecoder` pour mapper les erreurs distantes ; `Retryer` (désactiver ou utiliser avec prudence, préférer Resilience4j) ; `Request.Options` ; compression ; logger level BASIC/HEADERS/FULL (⚠️ FULL peut logguer des données sensibles).
- Intégration résilience : `feign.circuitbreaker.enabled=true` + Resilience4j en dépendance ; fallback (`fallback = MonFallback.class`, nécessite `@Component`/beans) ou `FallbackFactory` pour accéder à la cause.
- Pièges : ne pas mettre `@RequestMapping` sur l'interface au niveau classe (conflit Spring MVC) ; pas de `@LoadBalanced` nécessaire avec Feign (il le fait) ; propagation de contexte (token, MDC, SecurityContext) à faire manuellement via intercepteur ; encoding multipart complexe ; `@FeignClient` sur une interface scannée comme contrôleur ; timeouts par défaut courts/longs selon client ; retries en double (Feign × Resilience4j × LoadBalancer).
- **Alternative moderne** : Spring HTTP Interface (`@HttpExchange` + `HttpServiceProxyFactory`) avec `RestClient`/`WebClient` — pas de dépendance Spring Cloud, plus léger, recommandé en Spring Boot 3.2+/4 ; OpenFeign reste très utilisé en entreprise.

### Q6. Spring Cloud Gateway : architecture et configuration.
- Basé sur **Spring WebFlux/Reactor Netty** (version Server MVC existe aussi) ; projet séparé de Spring MVC ; ne pas ajouter `spring-boot-starter-webmvc` dans le même service (conflit).
- Concepts : **Route** (id, URI cible `lb://service-commandes` ou `http://...`), **Predicate** (Path, Method, Header, Query, Host, Cookie, After/Before/Between, Weight), **Filter** (GatewayFilter/GlobalFilter) : pré/post traitement (AddRequestHeader, AddResponseHeader, RewritePath, StripPrefix, PrefixPath, RequestSize, Retry, CircuitBreaker, RequestRateLimiter, TokenRelay, RemoveRequestHeader, SetPath, RedirectTo, etc.).
- Exemple YAML :
```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: commandes
          uri: lb://service-commandes
          predicates:
            - Path=/api/v1/commandes/**
          filters:
            - StripPrefix=0
            - CircuitBreaker=commandeCB
            - AddRequestHeader=X-Gateway, api-gateway
```
- Config Java : `RouteLocator` bean avec `route("id").path(...).filters(...).uri(...)`.
- **Rate limiting** : filtre `RequestRateLimiter` avec `RedisRateLimiter` (token bucket, `replenishRate`, `burstCapacity`), clé par utilisateur/IP (`KeyResolver`).
- **Sécurité** : intégration OAuth2 resource server (`spring-boot-starter-oauth2-resource-server`) et `TokenRelay` (relaie le token au service aval) ; attention à ne pas exposer les routes Actuator du gateway (`management.endpoints.web.exposure.include=gateway` = fuite des routes).
- **Résilience** : `spring-cloud-starter-circuitbreaker-reactor-resilience4j` ; fallback sur route/`fallbackUri=forward:/fallback`.
- CORS centralisé dans la gateway ; propagation trace/`X-Request-Id` via `GlobalFilter`.
- Pièges : ordre des routes, `StripPrefix` mal réglé (404), timeouts (`spring.cloud.gateway.httpclient.connect-timeout/response-timeout`), taille max des headers (JWT volumineux → 431), streaming/SSE (timeouts), double CORS (gateway + service), ne pas faire de logique métier dans les filtres.

### Q7. Spring Cloud Circuit Breaker abstraction & Resilience4j : configuration Spring Boot.
- `spring-cloud-starter-circuitbreaker-resilience4j` + `spring-boot-starter-aop` (selon usage) ; annotation `@CircuitBreaker(name = "paiement", fallbackMethod = "fallbackPaiement")`.
- Configuration par instance (`resilience4j.circuitbreaker.instances.paiement.*`) :
  - `slidingWindowType` (COUNT_BASED/TIME_BASED), `slidingWindowSize`, `minimumNumberOfCalls`, `failureRateThreshold`, `slowCallRateThreshold`, `slowCallDurationThreshold`, `waitDurationInOpenState`, `permittedNumberOfCallsInHalfOpenState`, `automaticTransitionFromOpenToHalfOpenEnabled`, `recordExceptions`/`ignoreExceptions`.
  - Retry : `maxAttempts`, `waitDuration`, `enableExponentialBackoff`, `exponentialBackoffMultiplier`, `retryExceptions`/`ignoreExceptions`, `intervalFunction`.
  - RateLimiter : `limitForPeriod`, `limitRefreshPeriod`, `timeoutDuration`.
  - Bulkhead : `maxConcurrentCalls`, `maxWaitDuration` (sémaphore) ou `fixedThreadPoolSize`/`coreThreadPoolSize`/`queueCapacity` (thread pool).
  - TimeLimiter : `timeoutDuration`, `cancelRunningFuture`.
- Ordre des annotations : `@CircuitBreaker` + `@Retry` + `@Bulkhead` sur la même méthode → attention à l'ordre d'application (l'aspect Spring détermine l'ordre via `@Order` ; documenter/test ; souvent `Retry` à l'extérieur ou `CircuitBreaker` autour de `Retry`). Les annotations peuvent ne pas se combiner comme attendu → préférer la programmation ou tester.
- Fallback : méthode `fallbackMethod` dans la **même classe** avec la même signature + exception en dernier paramètre ; ou `FallbackFactory`/bean ; le fallback ne doit pas masquer une erreur métier.
- Observabilité : Actuator `/actuator/circuitbreakers`, `/actuator/circuitbreakerevents`, `/actuator/retries`, métriques Micrometer, journalisation.
- Pièges : auto-invocation (proxies AOP), fallback qui appelle la même dépendance en panne, config par défaut trop permissive (CB ne s'ouvre jamais car `minimumNumberOfCalls=100`), exceptions 4xx comptées comme échecs (utiliser `ignoreExceptions`), retry sur non-idempotent, `@Retryable` de Spring Retry et Resilience4j mélangés.

### Q8. Micrometer Tracing / observabilité distribuée dans Spring Boot 3/4.
- **Sleuth n'existe plus** : remplacé par **Micrometer Tracing** (`io.micrometer:micrometer-tracing-bridge-brave` ou `-otel`), qui produit des traces au format Zipkin/OTLP.
- Spring Boot auto-configure : `management.tracing.sampling.probability=1.0` (dev), `management.zipkin.tracing.endpoint` ou export OTLP (`management.otlp.tracing.endpoint`), `management.tracing.enabled`.
- Propagation : contexte W3C (`traceparent`) ou B3 ; `RestClient`/`WebClient`/`RestTemplate`/OpenFeign/Kafka/JPA instrumentés automatiquement ; MDC contient `traceId`/`spanId` (pattern de log à adapter, ex. `%X{traceId:-}`) ; le `traceId` doit être renvoyé au client (header `X-Request-Id`/`traceparent`).
- Pièges : sampling à 100 % en prod = coût/volume ; spans trop nombreux/attributs sensibles ; contexte perdu dans les threads custom/`@Async` (propager via `TaskDecorator`/`ContextSnapshot`) ; `X-Request-Id` applicatif ≠ `traceId` (choisir une politique : réutiliser l'un ou mapper) ; timestamps/collecteur (Tempo/Jaeger/Zipkin/OTel Collector).
- Ton projet : `RequestIdFilter` génère/propage `X-Request-Id` et MDC `traceId` — c'est l'équivalent applicatif simplifié ; évolution : ajouter Micrometer Tracing + OTLP.

### Q9. Spring Cloud Bus, Stream, Contract, Vault, Kubernetes, Task : pièges par composant.
- **Bus** : nécessite un broker (RabbitMQ/Kafka) ; utilisé pour propager `/actuator/busrefresh`, `/actuator/busenv` (⚠️ endpoints sensibles à sécuriser) ; en K8s, la config dynamique peut se faire via ConfigMap/Reloader ou Spring Cloud Kubernetes.
- **Stream** : voir fichier 06 Q29 ; binders Kafka/Rabbit ; DLQ configurable ; attention à la sérialisation (JSON serde, types headers), groupes durables, `maxAttempts`/DLQ ; tester avec `TestBinder`.
- **Contract** : contrats côté producteur (tests générés vérifient l'implémentation), stubs côté consommateur (`spring-cloud-starter-contract-stub-runner`, `@AutoConfigureStubRunner`) ; intégration au repo (Maven/Gradle publish) ; alternative Pact (broker Pact, compatible polyglotte) ; piège : contrats obsolètes/non versionnés, sur-confiance aux stubs.
- **Vault** : `spring-cloud-starter-vault-config`, `spring.config.import=vault://...` ; auth par token (dev), Kubernetes, AppRole, AWS IAM ; secrets dynamiques DB ; `@VaultPropertySource` ; pièges : token/role à sécuriser, renouvellement de lease, ordre de démarrage, Vault indisponible au boot (`fail-fast` configurable).
- **Kubernetes** : discovery via DNS K8s (souvent préférée à Eureka), ConfigMap/Secret montés, `spring-cloud-kubernetes-config` (refresh), probes Actuator ; pièges RBAC (le pod a-t-il le droit de lire les ConfigMaps ?), namespaces, secrets base64 non chiffrés.
- **Task** : jobs courts avec `TaskRepository` (JDBC), `@EnableTask`, utilisé avec Spring Batch/Spring Cloud Data Flow ; en K8s moderne, souvent remplacé par des `Job`/`CronJob` + Spring Batch.
- **Spring Cloud Data Flow** : orchestrateur de streams/tasks (Kafka, Batch) ; plus rare aujourd'hui face à Kubernetes/Argo/CI.

---

## 2. Messaging avec Spring : code et pièges

### Q10. Spring Kafka : producteur et consommateur fiables.
```java
// Producteur
kafkaTemplate.send("commandes", commande.getId().toString(), evenement)
    .whenComplete((result, ex) -> {
        if (ex != null) log.error("Échec publication", ex);
        else log.info("Publié partition={} offset={}", result.getRecordMetadata().partition(),
                      result.getRecordMetadata().offset());
    });
```
- Config producteur : `spring.kafka.producer.acks=all`, `enable.idempotence=true`, `retries=Integer.MAX_VALUE`, `max.in.flight.requests.per.connection=5` (compatible idempotence), `linger.ms`, `compression.type=lz4/snappy`, `key.serializer`/`value.serializer` ; `KafkaTemplate` thread-safe.
- Consommateur :
```java
@KafkaListener(topics = "commandes", groupId = "facturation", concurrency = "3")
public void consommer(ConsumerRecord<String, CommandeCreeeEvent> record, Acknowledgment ack) {
    // traitement idempotent (messageId/clé)
    ack.acknowledge();
}
```
- `concurrency` = nombre de threads/consommateurs dans l'instance (≤ partitions utiles), `spring.kafka.listener.ack-mode=manual_immediate`/`record` (selon besoin), `max-poll-records`, `max-poll-interval-ms`, `session.timeout.ms`, `auto.offset.reset=earliest` (⚠️ en prod `latest` ou `earliest` selon le besoin de rattrapage).
- **Gestion d'erreurs** : `DefaultErrorHandler` avec `FixedBackOff`/`ExponentialBackOff` + `DeadLetterPublishingRecoverer` (publie dans `topic.DLT`, en-têtes d'exception) ; `@RetryableTopic` (non-blocking retries : topics de retry avec délais, puis DLT, sans bloquer la partition) ; `@DltHandler` ; `CommonErrorHandler`.
- **Transactions** : `KafkaTransactionManager` + `@Transactional` pour producer + DB ? Attention : transaction Kafka et transaction DB séparées (pas atomiques) → pattern outbox ; les transactions Kafka servent au exactly-once interne Kafka (consume-transform-produce).
- **Idempotence** : table de déduplication/`processed_messages` (contrainte unique sur messageId), ou clé métier avec état ; ne jamais supposer « une seule livraison ».
- Pièges : `@KafkaListener` sur méthode `private`/auto-invoquée, désérialisation (types headers, `JsonDeserializer` + trusted packages), messages poison bloquant la partition, rebalance pendant traitement long (`max.poll.interval.ms`), consumer group mal nommé (nouveau groupe = relecture de tout le topic selon `auto.offset.reset`), offset commit avant traitement (perte), monitoring du **lag** (`kafka-consumer-groups --describe`, Micrometer `kafka.consumer.fetch.manager.records.lag`), sécurité TLS/SASL.
- Tests : `@EmbeddedKafka` (spring-kafka-test), Testcontainers Kafka.

### Q11. Spring AMQP (RabbitMQ) : configuration fiable.
```java
@RabbitListener(queues = "commandes.traitees")
public void traiter(CommandeMessage msg, Channel channel,
                    @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
    // traitement idempotent
    channel.basicAck(tag, false);
}
```
- Déclaration : `@Bean Queue`, `Exchange`, `Binding` (ou `RabbitAdmin` auto-déclare les beans `Queue/Exchange/Binding`) ; `directExchange`, `topicExchange`, `fanoutExchange`, `headersExchange` ; `QueueBuilder.durable("q").withArgument("x-dead-letter-exchange", "dlx").withArgument("x-dead-letter-routing-key", "dlq").ttl(...).maxLength(...)`.
- Fiabilité : `publisher-confirm-type=correlated` + `publisher-returns=true` (confirmation broker), `spring.rabbitmq.template.mandatory=true` (message non routé renvoyé), queues/exchanges durables, messages persistants (`MessageDeliveryMode.PERSISTENT` par défaut avec `RabbitTemplate`), **manual ack** après traitement, **prefetch** (`spring.rabbitmq.listener.simple.prefetch=10`), `concurrency`/`max-concurrency`, retry (`spring.rabbitmq.listener.simple.retry.*` avec `stateless=true` pour retry sans blocage), DLQ + `RepublishMessageRecoverer` (Spring Retry/AMQP) pour capturer les échecs.
- Pièges : auto-ack (perte si crash), `defaultRequeueRejected=true` → boucle infinie sur message poison (mettre `false` + DLQ), ordre (un seul consumer/concurrency=1 pour ordre strict), TTL/DLQ, messages volumineux (limites, claim check), pas de monitoring (profondeur, taux de rejet, consumers), idempotence consommateur obligatoire (redelivery après ack perdu), transactions AMQP vs DB (pas atomiques → outbox).

### Q12. Choisir entre Spring Kafka, Spring AMQP et Spring Cloud Stream : réponse d'entretien.
- **Spring Kafka/AMQP** : contrôle total des spécificités du broker, code explicite, largement utilisé en entreprise ; à choisir si l'équipe maîtrise le broker et veut ses fonctionnalités (Kafka transactions, retry topics, Rabbit routing/DLQ).
- **Spring Cloud Stream** : abstraction et portabilité, modèle fonctionnel, utile si l'infrastructure impose un broker ou pour des fonctions déployables en serverless/stream processing ; inconvénient : l'abstraction fuit pour les cas avancés.
- **Kafka Streams** : si traitement de flux avec état (fenêtres, agrégations, jointures de topics) ; ne pas confondre avec un simple consumer.
- **Spring Batch** : pour traitements par lots (pas pour du streaming temps réel).
- **Camunda/Temporal** : pour orchestration de workflows longs avec états, timers, sagas, compensation ; alternative à une saga maison si le workflow est complexe.

---

## 3. Tâches planifiées et verrous distribués

### Q13. Comment planifier des tâches dans une application Spring Boot multi-instances ?
- `@Scheduled` s'exécute sur **chaque instance** → doublons si plusieurs réplicas.
- Solutions :
  - **ShedLock** : `@SchedulerLock(name = "job", lockAtMostFor = "10m", lockAtLeastFor = "1m")` + table `shedlock` (JDBC) ou Redis ; garantit qu'une seule instance exécute la tâche à la fois ; pas de répartition/planification avancée, pas de reprise historique ; simple et éprouvé. Piège : configurer `defaultLockAtMostFor` > durée max du job, et `lockAtLeastFor` pour éviter les exécutions rapprochées.
  - **Quartz** en mode cluster (JobStore JDBC, `JobDetail`, `Trigger`, `@DisallowConcurrentExecution`) : planification persistante, reprise après crash (`misfire`), recharge, plus lourd, tables dédiées ; intégration `spring-boot-starter-quartz`.
  - **Kubernetes CronJob** : tâche hors application (image/commande dédiée), gestion K8s, concurrence (`concurrencyPolicy: Forbid`), observabilité K8s ; adapté aux batchs ; pas de logique dans le pod web.
  - **Leader election** (K8s Lease, Zookeeper/Curator, Redis lock) : une seule instance leader exécute les tâches.
  - **File de jobs** (Kafka/RabbitMQ/SQS + worker) : découplage et distribution, meilleure scalabilité.
- Pièges : horloge/fuseaux (`zone` dans `@Scheduled`), jobs longs qui se chevauchent (`fixedRate` vs `fixedDelay`), exceptions silencieuses (logger), transactions dans les jobs, monitoring (Actuator `scheduledtasks`), idempotence des jobs (relance après crash).

### Q14. Spring Batch vs Quartz vs `@Scheduled` + ShedLock : tableau.
| Besoin | Outil |
|---|---|
| Tâche périodique courte (purge, cache) | `@Scheduled` + ShedLock |
| Job complexe avec étapes, reprise, skip/retry, statistiques, gros volumes | Spring Batch |
| Planification persistante avec triggers complexes, misfire, cluster | Quartz |
| Batch éphémère dans Kubernetes | K8s CronJob + Spring Batch (ou `@Scheduled` désactivé) |
| Traitement événementiel continu | Kafka/RabbitMQ + workers |

---

## 4. Questions pièges Spring Cloud / messaging (réponses courtes)

1. **Feign est-il bloquant ?** Oui, c'est un client HTTP bloquant (thread par appel) ; en WebFlux, utiliser `WebClient` (ou Feign réactif non standard). Avec virtual threads, le bloquant redevient acceptable.
2. **Faut-il `@LoadBalanced` sur `RestClient` avec Feign ?** Non, Feign gère le load balancing via le nom de service ; `@LoadBalanced` sert pour `RestClient`/`RestTemplate`/`WebClient` utilisés directement.
3. **Peut-on utiliser Eureka avec Kubernetes ?** Oui mais souvent redondant : K8s fournit déjà DNS/Service discovery ; préférer le DNS K8s sauf besoin multi-cluster/hybride.
4. **Spring Cloud Gateway est-il basé sur Servlet ?** Historiquement WebFlux (Reactor Netty) ; une variante Servlet existe mais le modèle réactif reste le standard ; ne pas mélanger starter webmvc et gateway réactif.
5. **Comment sécuriser Spring Cloud Gateway ?** OAuth2 resource server (validation JWT), `TokenRelay` pour propager, CORS centralisé, rate limiting Redis, filtres d'en-têtes, masquer les routes Actuator, TLS terminé au gateway/ingress.
6. **Différence entre retry Feign et Resilience4j Retry ?** Les deux retentent ; ne pas les cumuler sans contrôle (amplification) ; préférer Resilience4j pour la politique (backoff/jitter, exceptions) + Feign sans Retryer custom.
7. **Un circuit breaker est-il un retry ?** Non : le CB arrête d'appeler pendant une fenêtre pour protéger le système ; le retry réessaie immédiatement/avec backoff. Ils se combinent.
8. **Comment gérer la propagation du token utilisateur entre microservices ?** Gateway valide et relaie (`TokenRelay`), client Feign/RestClient ajoute un `RequestInterceptor`/`ClientHttpRequestInterceptor` qui copie `Authorization`, ou utiliser client credentials pour les appels système ; ne jamais faire confiance à un header `X-User` non signé.
9. **Comment tracer une requête à travers Kafka ?** Micrometer Tracing/OTel instrumente producteur et consommateur : le contexte de trace est propagé dans les headers du message ; le consumer crée un span lié ; vérifier dans les logs (`traceId` dans MDC) et l'outil de tracing.
10. **Que faire d'un message dans la DLQ ?** Alerter, investiguer (cause : bug, données invalides, dépendance down), corriger, rejouer (outil/script respectant l'idempotence), surveiller le volume ; une DLQ sans alerte est une perte silencieuse.
11. **Comment éviter les doublons lors d'un redéploiement Kafka ?** Consumer groups + commit d'offset après traitement + idempotence ; un redéploiement provoque un rebalance, pas une perte si offsets commités ; désactiver auto-commit avant traitement.
12. **Kafka ou RabbitMQ pour des tâches longues ?** Les deux peuvent, mais RabbitMQ (ou SQS) est souvent plus adapté aux files de tâches avec ack/prefetch/DLQ ; Kafka pour événements/logs à haut débit et replay. Les deux gèrent des jobs longs mais attention aux timeouts (`max.poll.interval.ms` Kafka, ack RabbitMQ) et au découpage en tâches plus petites.
13. **Spring Cloud Config vs Vault ?** Config pour la configuration non sensible/versionnée dans Git (et chiffrement optionnel) ; Vault pour les secrets et credentials dynamiques avec audit/rotation. En pratique : les deux (Config avec backend Vault, ou Vault directement).
14. **Que se passe-t-il si Config Server est down au démarrage ?** Selon la config, le client échoue (fail-fast) ou démarre avec un fallback local ; prévoir haute dispo, retry au démarrage, ou charger la config critique localement/env.
15. **Comment tester un microservice sans ses dépendances ?** Tests unitaires + slices ; WireMock/MockServer pour les HTTP ; Testcontainers pour DB/Kafka/Rabbit ; Spring Cloud Contract/Pact ; `@EmbeddedKafka` ; tests de composant ; ne pas tout tester en e2e.
