# 06 — Microservices, architecture distribuée & system design

> Niveau attendu : junior → savoir définir et donner les avantages/inconvénients ; confirmé → patterns de résilience, messaging, sagas ; senior/architecte → **trade-offs**, gouvernance, coûts, organisation, cohérence des données, migration progressive, décisions documentées (ADR).

---

## 1. Monolithe vs microservices

### Q1. Qu'est-ce qu'un microservice ? Quels sont ses avantages et inconvénients ?
**Définition :** service déployable indépendamment, organisé autour d'une **capacité métier** (bounded context), possédant ses **propres données** (database per service), communiquant via des API/événements bien définis, possédé par une équipe (you build it, you run it), automatisable (CI/CD, observabilité, résilience).

**Avantages :**
- Déploiements indépendants, scalabilité ciblée par service, isolation des pannes (si bien conçue, sinon pire), liberté technologique par service (à doser), équipes autonomes et parallèles (loi de Conway), réutilisation de services, remplacement ciblé.

**Inconvénients / coûts :**
- Complexité distribuée : réseau (latence, perte, partition), cohérence éventuelle, transactions distribuées (sagas), debugging/tracing, tests d'intégration, versioning d'API, sécurité inter-services, duplication de données.
- Coûts opérationnels : orchestration (K8s), observabilité, CI/CD, plateforme, montée en compétences, astreinte.
- Risque de **monolithe distribué** (services couplés, déployés ensemble, base partagée) : le pire des deux mondes.
- Performance : appels réseau vs appel méthode ; surcharge de sérialisation.
- Gouvernance : chaos technologique sans standards (plateforme, conventions, contrats).

**Réponse attendue :** « Les microservices sont une réponse à des problèmes **organisationnels** (nombre d'équipes) et de **scalabilité/déploiement indépendant**, pas une fin en soi. Par défaut, je commence par un monolithe **modulaire** bien structuré (Spring Modulith), et j'extrais des services quand une frontière et un besoin de scalabilité/autonomie le justifient. »

### Q2. Monolithe vs monolithe modulaire vs microservices : tableau.
| Critère | Monolithe classique | Monolithe modulaire | Microservices |
|---|---|---|---|
| Déploiement | 1 artefact | 1 artefact | Plusieurs, indépendants |
| Scalabilité | Globale (répliques) | Globale (+ modules ciblés si extraction) | Par service |
| Transactions | ACID locales faciles | ACID locales | Sagas/outbox/éventuel |
| Latence interne | En mémoire | En mémoire | Réseau (ms) |
| Complexité ops | Faible | Faible | Élevée |
| Frontières | Souvent floues | Explicites (packages vérifiés) | Réseau + contrats |
| Équipes | Couplées au même cycle | Modules/équipes internes | Autonomes |
| Debug/tests | Simple | Simple | Distribué, contrats, e2e |
| Coût initial | Faible | Faible | Élevé |
| Quand | Petite équipe, domaine simple, startup | La plupart des cas, scale-up | Plusieurs équipes, domaines bien découpés, besoins de scaling/deploy indépendants |

### Q3. Quels sont les signes qu'il ne faut PAS passer aux microservices (ou qu'on a un monolithe distribué) ?
- Équipe unique de 3 personnes, domaine mal compris, absence de CI/CD/observabilité/tests automatisés.
- Déploiement coordonné obligatoire de plusieurs services (couplage fort), appels synchrones en chaîne profonde pour une seule requête utilisateur.
- Base de données partagée entre services, transactions distribuées 2PC, jointures cross-service.
- Changement d'un service qui casse les autres sans contrat/versioning.
- Complexité opérationnelle qui dépasse le bénéfice (latence, coûts, incidents).
- Extraction « par couche technique » (service UI, service métier, service DAO) : mauvais découpage (couplage + appels réseau inutiles) ; découper par **capacité métier / bounded context**.

### Q4. Comment décomposer un système en services ? (DDD stratégique)
1. Comprendre le domaine : **Domain-Driven Design** — langage ubiquitaire, experts métier, événements métier (event storming).
2. Identifier les **bounded contexts** (contextes bornés) : chaque contexte a son modèle et son langage ; le même mot peut avoir un sens différent selon le contexte.
3. **Context mapping** : relations entre contextes (partnership, customer/supplier, conformist, anti-corruption layer ACL, shared kernel, published language, open host service).
4. Choisir les frontières de services alignées sur les contextes (1 service ≈ 1 bounded context, parfois plusieurs contextes dans un service, rarement l'inverse).
5. Définir les contrats (API/événements), la propriété des données (une seule source de vérité par agrégat), les transactions locales par agrégat.
6. Découper selon la **cohésion** (ce qui change ensemble), pas selon la technique ; envisager **Strangler Fig** pour migrer progressivement d'un legacy.
7. Valider avec les équipes (loi de Conway : l'architecture reflète la communication ; **Team Topologies** : stream-aligned teams, platform team, enabling, complicated subsystem).

**Pièges :** découpage par entités CRUD (service Client, service Produit) sans comportement → beaucoup d'appels et d'orchestration ; mauvais découpage = couplage distribué ; ignorer les données partagées ; « nano-services » ingérables.

### Q5. Qu'est-ce que le pattern Strangler Fig ? Étapes de migration d'un monolithe.
- Envelopper le monolithe derrière un **proxy/gateway** ; router une fonctionnalité à la fois vers le nouveau système ; extraire progressivement ; le monolithe rétrécit (« étrangleur »).
- Étapes : 1) cartographier le domaine et les dépendances ; 2) mettre en place gateway/observabilité/CI-CD ; 3) extraire un module à faible couplage (ex. notifications, auth, référentiel) ; 4) synchroniser les données (CDC/Debezium, dual write temporaire, vues) ; 5) basculer le trafic (canary/feature flag) ; 6) décommissionner l'ancien code ; répéter.
- Points d'attention : cohérence des données pendant la transition, éviter le big-bang, garder le système livrable à chaque étape, mesurer (métriques de succès), rollback possible, dette de double écriture à traiter (outbox/CDC), équipe dédiée au legacy.

### Q6. Quels styles architecturaux connais-tu ? (niveau architecte)
- **Monolithe (layered / package-by-layer vs package-by-feature)**.
- **Monolithe modulaire** (Spring Modulith), modules avec API/événements.
- **Microservices** ; **SOA** (ESB, services plus gros, gouvernance centralisée).
- **Architecture hexagonale / Ports & Adapters** (cœur métier isolé des IO : adaptateurs entrants/sortants).
- **Clean Architecture / Onion** (dépendances vers l'intérieur, use cases, entités, interfaces).
- **Event-Driven Architecture (EDA)** : événements comme première classe, découplage temporel/spatial, brokers (Kafka, RabbitMQ, Pulsar), patterns pub/sub, event streaming, event sourcing, CQRS.
- **Serverless / FaaS** : fonctions événementielles, scaling à zéro, contraintes (cold start, limites d'exécution, vendor lock-in) ; Spring Cloud Function, AWS Lambda + Java (SnapStart).
- **Service-oriented / Micro-frontends** (côté front), **BFF** (Backend For Frontend), **API Gateway**, **Service Mesh**, **Cell-based architecture** (isolation par cellules pour limiter le blast radius, SaaS multi-tenant).
- **Space-based architecture / grille de données** (rare), **pipe-and-filter**, **microkernel/plugin**.
- **Architecture orientée données / lakehouse / mesh** (data architecture, à distinguer du software).
Choisir selon les **attributs de qualité** (voir Q7) et le contexte (équipe, budget, contraintes réglementaires).

### Q7. Comment documenter et évaluer une architecture ? (senior/architecte)
- **C4 model** : Context → Containers → Components → Code (diagrammes structurés, orientés audience) ; compléter par des vues dynamiques (séquences) et de déploiement.
- **Vues 4+1** (Kruchten) : logique, processus, développement, physique, scénarios.
- **ADR (Architecture Decision Records)** : contexte, décision, alternatives envisagées, conséquences, statut, date ; versionnés dans le repo (`docs/adr/0001-...md`). Montre la traçabilité des choix — très demandé en audit.
- **Attributs de qualité / exigences non fonctionnelles** : disponibilité, performance, scalabilité, sécurité, maintenabilité, observabilité, coût, conformité ; mesurables (SLO) ; méthode **ATAM** (Architecture Tradeoff Analysis Method) pour évaluer les compromis, scénarios de qualité, risques, points de sensibilité/compromis.
- **Threat modeling** (STRIDE) intégré à la conception, **Privacy by Design** (RGPD), **FinOps** (coûts cloud), **green IT** (sobriété).
- **Documentation vivante** : diagrammes générés/vérifiés (Structurizr, PlantUML/Mermaid), Architecture Fitness Functions (tests ArchUnit, règles de dépendances), revues d'architecture périodiques.

---

## 2. Communication entre services

### Q8. Synchrone vs asynchrone : comment choisir ?
| | Synchrone (REST/gRPC) | Asynchrone (événements/messages) |
|---|---|---|
| Couplage | Temporel + contractuel | Temporel faible (découplage), contractuel |
| Latence | Immédiate (attente réponse) | Mise en file, traitement différé |
| Disponibilité | Si le service appelé est down → échec/fallback | Le message attend dans le broker ; producteur/consommateur indépendants |
| Consistance | Forte si transaction coordonnée (difficile) | Éventuelle (outbox, idempotence) |
| Complexité | Plus simple à raisonner | Broker, idempotence, ordre, DLQ, tracing |
| Cas d'usage | Requêtes utilisateur nécessitant une réponse immédiate, lecture/validation | Notifications, intégration de systèmes, traitements longs, diffusion d'événements métier, découplage d'équipes |

**Bonnes pratiques :** sync pour les requêtes interactives, async pour les effets de bord/diffusion/traitements longs ; éviter les chaînes d'appels synchrones profondes (latence cumulée, fragilité) ; timeout + circuit breaker + fallback sur tout appel sync ; ne jamais faire de transaction DB ouverte pendant un appel HTTP distant ; préférer l'événement métier (`CommandeCreee`) à un appel « RPC » pour propager une information.

### Q9. REST vs gRPC vs GraphQL vs messagerie : comparatif.
| | REST/JSON | gRPC | GraphQL | Messaging (Kafka/AMQP) |
|---|---|---|---|---|
| Modèle | Ressource, requête/réponse | RPC, HTTP/2, Protobuf binaire | Requêtes typées, un endpoint | Événements/messages asynchrones |
| Performance | Bonne (JSON verbeux) | Très bonne (binaire, streaming) | Bonne, dépend des résolveurs | Dépend du broker, haut débit |
| Contrat | OpenAPI | `.proto` fort, génération de stubs | Schéma SDL | Schéma d'événements (Avro/JSON Schema/Protobuf + registry) |
| Streaming | SSE/WebSocket | Bi-directionnel natif | Subscriptions | Natif |
| Écosystème web | Excellent (navigateur, cache) | Nécessite proxy/grpc-web | Bon pour front | Backend |
| Cas d'usage | API publiques, CRUD, intégrations | Inter-services internes, faible latence, polyglotte | BFF/front avec besoins variés | Découplage, événements, intégration, forte charge |
| Pièges | Over/under-fetching, versioning | HTTP/2/proxys, debugging binaire, compatibilité Protobuf | Coût/DoS des requêtes, cache, N+1 | Exactly-once, ordre, idempotence, DLQ |

### Q10. Qu'est-ce qu'une API Gateway ? Ses responsabilités ?
- Point d'entrée unique des clients : routage, terminaison TLS, authentification/validation du token, autorisation grossière, **rate limiting**, quotas, CORS, transformation/agrégation légère, cache, journalisation/traçage, gestion du versioning, load balancing, canary/blue-green, gestion des timeouts/circuit breaker.
- **Spring Cloud Gateway** (réactif, Netty) : routes déclaratives/YAML ou Java, prédicats (`Path`, `Method`, `Header`, `Query`), filtres (`AddRequestHeader`, `RewritePath`, `Retry`, `CircuitBreaker`, `RequestRateLimiter` Redis, `TokenRelay`), `GlobalFilter`, intégration OAuth2 resource server / OIDC.
- **BFF (Backend For Frontend)** : gateway par client (web/mobile) qui agrège/compose les réponses et adapte le contrat ; à distinguer de la gateway d'infrastructure.
- Pièges : la gateway ne doit pas devenir un **monolithe** (trop de logique métier) ; ne pas s'y fier comme seule couche d'autorisation ; single point of failure → haute disponibilité, plusieurs instances ; attention à ne pas casser le streaming/SSE/WebSocket (timeouts, buffers) ; éviter les transformations lourdes ; le gateway doit propager `X-Request-Id`/trace.
- Alternatives : Envoy/Istio ingress, Kong, NGINX, AWS API Gateway, Apigee.

### Q11. Service discovery : Eureka, Consul, Kubernetes ?
- Problème : les instances ont des adresses dynamiques (scaling, redéploiement) → les clients ont besoin de les découvrir.
- **Client-side discovery** : le client interroge un registre (Eureka/Consul) et choisit une instance (Spring Cloud LoadBalancer). Avantage : pas de hop supplémentaire ; inconvénient : logique dans chaque client.
- **Server-side discovery** : K8s Service/DNS ou load balancer cloud route vers les pods/services ; le client appelle un nom stable (`http://commande-service` ou `http://commande-service.ns.svc.cluster.local`).
- **Eureka** : registre AP (cohérence éventuelle), heartbeat/lease, self-preservation, cache local côté client, intégration Spring Cloud Netflix Eureka (aujourd'hui surtout utilisé hors Kubernetes ; en K8s, le DNS natif suffit souvent).
- **Consul** : découverte + KV + health checks + service mesh (Consul Connect), multi-datacenter.
- Pièges : santé réelle vs heartbeat (enregistrer une instance unhealthy), timeouts de propagation, DNS caching, namespaces, environnements.

### Q12. Configuration centralisée : Spring Cloud Config, Vault, K8s.
- **Spring Cloud Config Server** : serveur qui sert les propriétés par application/profil depuis Git/Vault/BDD ; client avec `spring.config.import=configserver:...` ; rafraîchissement (`@RefreshScope`, `/actuator/refresh`, Spring Cloud Bus) ; chiffrement symétrique/asymétrique des valeurs (`{cipher}`), mais préférer Vault/KMS pour les secrets.
- **Vault** : secrets dynamiques (credentials DB à durée limitée), rotation, audit, PKI, transit, `spring-cloud-starter-vault-config`.
- **Kubernetes** : ConfigMaps (config non sensible) + Secrets (base64 — pas chiffré par défaut ! activer encryption at rest / external secrets / SealedSecrets / CSI driver Vault), montés en fichiers ou variables d'env.
- **Bonnes pratiques 12-factor** : config dans l'environnement, pas dans le code ; une image par service promue entre environnements ; pas de rebuild par environnement ; validation fail-fast ; audit des changements de config (Git, revue) ; ne pas mettre de secrets dans Git.
- Pièges : config server SPOF (haute dispo), dépendance au démarrage (fail-fast vs retry/fallback local), fuite de secrets dans les logs/Actuator `/env`, `@RefreshScope` sur beans avec état (recréation), ordre de priorité des sources.

### Q13. Load balancing côté client vs serveur.
- **Côté serveur** : L4/L7 load balancer (NGINX, HAProxy, AWS ALB, K8s Service) répartit entre instances ; le client ne connaît qu'une adresse.
- **Côté client** (Spring Cloud LoadBalancer, Ribbon historique) : le client récupère la liste des instances et choisit (round-robin, random, zone-aware, weighted) ; permet d'éviter un hop, retry sur une autre instance.
- K8s : Service ClusterIP + kube-proxy/DNS = équilibrage L4 côté serveur ; Ingress/API Gateway pour L7.
- Pièges : health checks passifs/actifs, retry sur une autre instance (éviter la tempête), sticky sessions (à éviter si stateless), timeouts.

### Q14. Timeouts, retries, backoff : quelles règles ?
- **Timeout obligatoire** partout : connexion + lecture (client HTTP, DB, cache, broker). Sans timeout, un thread est bloqué indéfiniment → cascade de pannes.
- **Retry** : uniquement pour erreurs **transitoires** (timeout, 5xx, 429 avec `Retry-After`, échec réseau) et opérations **idempotentes** ; jamais pour 4xx (sauf 408/429), erreurs métier, ou sans idempotence (risque de double débit).
- **Backoff exponentiel + jitter** : 100ms, 200ms, 400ms… + aléa pour éviter le « thundering herd » (tous les clients retentent en même temps). Limiter le nombre de tentatives (3–5) et le budget total.
- **Retry storms / amplification** : chaque couche qui retente multiplie les appels (client × gateway × service × DB) → centraliser/limiter, utiliser un **retry budget** ou ne retenter qu'à un seul niveau.
- Combiner avec **circuit breaker** (arrêter de retenter quand le service est en panne), **bulkhead** (isoler les pools), **fallback** (réponse dégradée/cache).
- **Spring** : `RestClient`/`WebClient` timeouts, `@Retryable` (Spring Retry) ou Resilience4j (`@Retry`, `RetryRegistry`), config par instance, métriques.

---

## 3. Cohérence des données dans les systèmes distribués

### Q15. Pourquoi les transactions distribuées classiques (2PC/XA) sont-elles évitées ?
- **2PC (two-phase commit)** : coordinateur prépare puis commit ; bloque si un participant ne répond pas, verrous longs, disponibilité réduite, complexité ops, support hétérogène limité ; ne scale pas bien.
- **Sagas** : suite de transactions locales avec **compensations** ; cohérence **éventuelle** ; pas d'isolation ACID globale ; nécessite idempotence, états intermédiaires visibles, et gestion des échecs/compensations.
- **Outbox** + événements : atomique localement (donnée + événement dans la même transaction), publication fiable.
- **CQRS/event sourcing** : modèle d'écriture et de lecture séparés, projections asynchrones.
- **Choix** : conception d'agrégats (DDD) qui tiennent dans une transaction locale ; éviter les invariantsinter-agrégats en temps réel (ou les accepter en cohérence éventuelle). Si un invariant fortinter-services est indispensable, revoir les frontières de services (peut-être un seul service).

### Q16. Explique le pattern Saga (chorégraphie vs orchestration) avec un exemple (commande).
**Contexte :** créer une commande implique : paiement (service Paiement), réservation stock (service Stock), expédition (service Livraison), notification.
- **Chorégraphie** : chaque service écoute les événements et réagit ; pas de coordinateur central. `CommandeCréée` → Stock réserve → `StockRéservé` → Paiement → `PaiementAccepté` → Expédition… En cas d'échec : `PaiementRefusé` → Stock libère → `StockLibéré`. Avantages : découplage, pas de point central ; inconvénients : flux difficiles à visualiser/comprendre, couplage par événements implicite, test/debug difficile.
- **Orchestration** : un **orchestrateur** (service Commande ou moteur de workflow Camunda/Temporal/AWS Step Functions) pilote les étapes et décide des compensations. Avantages : visibilité, logique centralisée, gestion d'erreurs explicite ; inconvénients : couplage à l'orchestrateur, risque de monolithe logique, SPOF à traiter.
- **Compensations** : actions sémantiquement inverses (annuler une réservation stock, rembourser un paiement) ; doivent être **idempotentes**, éventuellement retardées (remboursement asynchrone), et parfois impossibles (effet physique déjà produit → processus manuel/retry).
- **États** : la commande passe par des états intermédiaires (`EN_ATTENTE_PAIEMENT`, `STOCK_RESERVE`, `ANNULEE`, `PAYEE`) ; rendre les transitions idempotentes et visibles.
- **Techniques** : outbox pour la publication fiable, idempotent consumer (clé d'événement/message dédupliquée), DLQ + alerting, retries, timeouts, sagas avec délai (`EN_ATTENTE`), monitoring des sagas bloquées.

### Q17. Explique le pattern Transactional Outbox et l'idempotent consumer.
- **Problème du double write** : écrire en base (commit) puis publier sur Kafka (ou l'inverse) : si le second échoue, incohérence ; si le processus crashe entre les deux, perte/événement fantôme.
- **Outbox** : dans la **même transaction locale** que la modification métier, insérer l'événement dans une table `outbox` (id, aggregate, type, payload, statut, créé_le). Un relais (poller `@Scheduled` ou CDC Debezium) lit les lignes non publiées, publie sur le broker, marque comme publiées (ou supprime) ; au moins une fois (*at-least-once*). Le consommateur doit être idempotent.
- **Variante Debezium (CDC)** : capture des changements du binlog/WAL PostgreSQL et publication vers Kafka → pas de polling applicatif, mais infrastructure en plus (Connect, topics) ; attention au schéma/format des événements et à la rétention.
- **Idempotent consumer** : chaque message porte un `messageId`/clé métier ; le consommateur enregistre les IDs traités (table `processed_messages` avec contrainte unique, ou Redis) dans la même transaction que son traitement ; s'il revoit un message, il ignore (ack sans retraitement). Nécessaire car livraison **at-least-once** (Kafka/RabbitMQ) et retries.
- **Exactly-once** : Kafka fournit des sémantiques exactly-once **dans Kafka** (idempotent producer + transactions) mais le traitement vers une DB externe nécessite idempotence applicative/transaction coordonnée ; dire que « exactly-once de bout en bout » est un mythe dans la plupart des architectures ; on vise **effectively-once** (at-least-once + idempotence).
- **Ordering** : par clé (partition Kafka = même clé → même partition → ordre) ; sinon ordre non garanti ; ne pas dépendre de l'ordre global.

### Q18. Qu'est-ce que l'event sourcing et CQRS ?
- **Event sourcing** : stocker la **suite d'événements** comme source de vérité (append-only) plutôt que l'état courant ; l'état se reconstruit par replay ; snapshots pour perf ; projections pour les lectures ; audit naturel, temporalité, mais complexité (versionning d'événements, migrations d'événements, cohérence éventuelle des projections, RGPD/droit à l'effacement — crypto-shredding).
- **CQRS** : séparer le modèle d'écriture (commandes) du modèle de lecture (requêtes/projections optimisées) ; utile avec event sourcing ou pour des lectures complexes/scalables ; le modèle de lecture est asynchrone (lag), éventuellement dans un autre store (Elasticsearch, Redis, vue SQL).
- **Pièges** : sur-ingénierie pour du CRUD ; ne pas utiliser event sourcing juste pour « faire moderne » ; CQRS sans event sourcing est possible (deux modèles, même base ou non) ; le lag de projection doit être observable ; les événements sont un contrat public (versioning, compatibilité).

### Q19. Cohérence éventuelle (eventual consistency) : comment la gérer côté produit/API ?
- Accepter un délai (ms à secondes) entre écriture et visibilité dans les lectures ; le documenter.
- **Read-your-writes** : pour l'utilisateur qui vient d'écrire, lire depuis le primaire ou attendre un token de cohérence/version ; ou renvoyer l'objet écrit dans la réponse.
- **Idempotence** des API (clé `Idempotency-Key`) et des consommateurs.
- **UI optimiste** + états de chargement + messages clairs ; événements de progression (SSE/WebSocket).
- **Observabilité** : lag des consommateurs/projections, alertes ; retries/DLQ.
- **Réconciliation** : jobs de réconciliation/compensation, audits périodiques, dead-letter reprocessing.

### Q20. CAP, PACELC : que retenir ?
- **CAP** : en présence d'une partition réseau (P), on choisit entre cohérence (C) et disponibilité (A) ; sans partition, on a les deux (en théorie).
- **PACELC** : en plus de CAP, **en l'absence de partition** (E), on arbitre entre **latence (L)** et **cohérence (C)**. Plus utile en pratique : un système distribué a toujours un compromis latence/cohérence même sans panne.
- Classement simplifié : bases relationnelles fortes en cohérence (CP en mode synchrone) ; Cassandra/DynamoDB comme AP réglable (quorum) ; Kafka avec `acks=all` + min ISR (cohérence) vs `acks=1` (latence) ; Redis réplication asynchrone (perte possible au failover) → ne pas en faire une source de vérité critique.
- En entretien : ne pas réciter CAP comme une loi absolue ; l'utiliser pour discuter **quorum, réplication, cohérence de lecture, latence** et impact produit.

---

## 4. Résilience et pannes

### Q21. Quels sont les patterns de résilience ? (et comment les implémenter avec Resilience4j)
| Pattern | Problème | Implémentation Spring |
|---|---|---|
| **Timeout** | Attente infinie | timers client HTTP, Resilience4j `TimeLimiter`, `@Transactional(timeout)`, DB statement timeout |
| **Retry** | Défaillance transitoire | Resilience4j `@Retry`, backoff + jitter, limite |
| **Circuit Breaker** | Éviter de marteler un service en panne | Resilience4j `@CircuitBreaker` (états FERMÉ/OUVERT/HALF_OPEN) |
| **Bulkhead** | Isoler les ressources | Resilience4j `@Bulkhead` (sémaphore/thread pool), pools HTTP/DB séparés |
| **Rate Limiter** | Protéger contre surcharge | Resilience4j `@RateLimiter`, gateway, filtre |
| **Fallback** | Réponse dégradée | `fallbackMethod`/`@Fallback`, cache, réponse par défaut |
| **Hedging** | Réduire la latence p99 | requêtes dupliquées annulées si réponse rapide (rare, coût) |
| **Load shedding** | Surcharge | rejet rapide 503/429, priorisation, files bornées |
| **Backpressure** | Producteur > consommateur | Reactive Streams, files bornées, Kafka consumer lag, `max.poll.records` |

**Circuit breaker** : s'ouvre quand le taux d'échec/lenteur dépasse un seuil sur une fenêtre (count-based ou time-based, sliding window) ; pendant `OPEN`, les appels échouent immédiatement (fallback) ; après `waitDurationInOpenState`, passe en `HALF_OPEN` et laisse passer quelques appels tests ; referme si succès, rouvre sinon. Configurer par dépendance (seuils, slowCallDurationThreshold, minimumNumberOfCalls, permittedNumberOfCallsInHalfOpenState). Exposer l'état (Actuator, métriques), tester (tests de chaos).
- Anti-pattern : circuit breaker sur une erreur métier 4xx ; retry + CB mal configurés qui se neutralisent ; fallback qui renvoie silencieusement des données fausses.

### Q22. Qu'est-ce qu'une **cascade failure** et comment l'empêcher ?
- Un service lent/indisponible (D) sature les threads/pools de ses appelants (C), qui deviennent lents, saturant B puis A → panne systémique.
- Prévention : timeouts courts, circuit breakers, bulkheads/pools isolés par dépendance, retries limités avec jitter, files bornées + load shedding, dégradation gracieuse (cache/fallback), en-têtes de deadline (gRPC/timeout propagé), éviter les chaînes synchrones profondes, autoscaling réactif mais pas trop lent, health checks/readiness corrects (ne pas envoyer de trafic à une instance qui n'est pas prête), protection des bases (pool sizing, rate limiting).
- **Approche architecte** : analyser les dépendances critiques, définir des SLO et des budgets d'erreur, mener des **game days/chaos engineering** (couper une dépendance en test, injecter latence), revues de résilience, plans de capacity.

### Q23. Bulkhead, backpressure, load shedding : exemples concrets.
- **Bulkhead** : pools de threads/connexions séparés par dépendance (ex. un pool HTTP dédié au service Paiement, un autre au service Email) pour qu'une dépendance lente ne consomme pas tous les threads ; Resilience4j semaphore bulkhead borne les appels concurrents.
- **Backpressure** : si le consommateur est plus lent que le producteur, borner les files, ralentir le producteur (Reactive Streams `request(n)`, Kafka `max.poll.records`/pause-resume, RabbitMQ `prefetch`, acks manuels) plutôt que d'accumuler en mémoire (OOM).
- **Load shedding** : quand la charge dépasse la capacité, rejeter tôt les requêtes les moins prioritaires (429/503 + `Retry-After`) plutôt que de s'effondrer ; prioriser (health checks, authentification, lecture vs batch), files bornées, admission control, rate limiting par tenant.

### Q24. Qu'est-ce que le pattern Bulkhead vs Sidecar vs Ambassador vs ACL ?
- **Bulkhead** : isolation des ressources (ci-dessus).
- **Sidecar** : conteneur compagnon déployé avec l'application (proxy réseau Envoy/Istio, collecteur de logs, agent) ; découple les préoccupations infra du code.
- **Ambassador** : proxy sidecar qui gère les appels sortants (TLS, retry, auth) pour le compte de l'app.
- **Adapter / Anti-Corruption Layer (ACL)** : couche de traduction entre ton modèle et un système externe/legacy pour protéger le domaine (DDD).
- **Strangler**, **Branch by Abstraction**, **Feature Toggle**, **Blue-Green/Canary**.

### Q25. Comment tester la résilience et les pannes ?
- Tests unitaires/intégration des fallbacks, timeouts, CB avec des pannes simulées (WireMock/Toxiproxy).
- **Chaos engineering** : injecter latence/erreurs/coupures en environnement de test (Chaos Monkey, LitmusChaos, Chaos Mesh), vérifier comportement dégradé et récupération.
- **Game days** : exercices d'équipe sur incident scénarisé, post-mortems.
- Tests de charge (Gatling/k6/JMeter) pour trouver les points de saturation, tester l'autoscaling, valider les timeouts/queues.
- **Contract tests** pour éviter les ruptures lors des évolutions.

---

## 5. Messaging : Kafka, RabbitMQ et patterns

### Q26. Kafka : concepts clés à maîtriser.
- **Cluster** : brokers, contrôleur (KRaft depuis Kafka 3.3+/4.x, ZooKeeper déprécié/supprimé), topics.
- **Topic** : catégorie de messages, divisé en **partitions** (unité de parallélisme et d'ordre), répliqué (`replication.factor`, leader + followers, ISR).
- **Producteur** : choisit la partition (clé hashée → même clé = même partition = ordre garanti par clé), `acks` (`0`, `1`, `all`), `linger.ms`/`batch.size` (débit vs latence), idempotent producer (`enable.idempotence=true`), compression, retries, `max.in.flight.requests`.
- **Consommateur** : **consumer group** (chaque partition est consommée par un seul consommateur du groupe à la fois), offsets commités (`enable.auto.commit`, commit manuel), `auto.offset.reset` (`earliest`/`latest`), **rebalance** (nouveau consommateur/mort → redistribution des partitions ; cooperative sticky assignor pour réduire les pauses), `max.poll.interval.ms`/`max.poll.records`, lag = retard (messages non consommés) → métrique d'alerte.
- **Rétention** : par temps (`retention.ms`) ou taille, compaction (`cleanup.policy=compact` → garde la dernière valeur par clé, utile pour les snapshots d'état/KTable).
- **Livraison** : at-least-once par défaut (retries/commit après traitement), at-most-once (commit avant traitement), exactly-once (idempotent producer + transactions Kafka).
- **Écosystème** : Kafka Connect (source/sink), Kafka Streams (topologies, KTable/KStream, jointures, fenêtres, state stores), Schema Registry (Avro/Protobuf/JSON Schema, compatibilité), MirrorMaker, ksqlDB, tiered storage.
- **Sécurité** : TLS + SASL (PLAIN, SCRAM, mTLS), ACLs par topic/consumer group, principes de moindre privilège.
- Pièges : rebalance storms, `max.poll.interval.ms` dépassé par un traitement lent (consumer kicked), trop de partitions (coût), undersized key → hot partition, pas de DLQ, ordre global impossible (seulement par partition), gestion des messages poison (retries infinis bloquant la partition).
- **Spring Kafka** : `KafkaTemplate` (`send`, callbacks/`CompletableFuture`), `@KafkaListener` (topics, groupId, concurrency, ack mode, error handler), `@KafkaHandler` + `@KafkaListener` class-level, `ConcurrentKafkaListenerContainerFactory`, `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` (DLT), `@RetryableTopic` (non-blocking retries), `KafkaAdmin` (NewTopic), `@EmbeddedKafka` en tests, transactions (`KafkaTransactionManager`), observabilité.

### Q27. RabbitMQ / AMQP : concepts clés.
- **Broker** RabbitMQ, protocole AMQP 0-9-1 (et MQTT/STOMP via plugins) ; **exchanges** (`direct` clé exacte, `topic` motifs `*`/`#`, `fanout` diffusion, `headers`), **queues**, **bindings**, **routing keys**, **virtual hosts** (isolation).
- **Producteur** publie vers un exchange ; le message est routé vers une ou plusieurs queues ; consumer récupère depuis la queue.
- **Ack/Nack** manuel (fiabilité), **prefetch** (limite de messages non acquittés par consumer), **persistance** (durable queues/exchanges, `delivery_mode=2` persistent), **DLQ** (dead-letter exchange avec `x-dead-letter-exchange`, TTL, `x-max-length`, rejet), **TTL**, **priority queues**, **quorum queues** (Raft, remplace les mirrored classic queues pour la haute disponibilité), **streams** (log répliqué, autre modèle).
- **Spring AMQP** : `RabbitTemplate` (`convertAndSend`), `@RabbitListener`, `SimpleRabbitListenerContainerFactory` (concurrency, prefetch, ack mode, retry interceptor, error handler, DLQ), `RabbitAdmin` (déclaration exchanges/queues/bindings), `MessageConverter` (JSON Jackson), retry (`spring.rabbitmq.listener.simple.retry.enabled`), gestion des messages poison, idempotence côté consommateur.
- Pièges : message non persistant perdu au crash, ack automatique avant traitement (perte), boucle de redelivery sans DLQ, ordre non garanti (plusieurs consumers), files non bornées, pas de monitoring (profondeur de file, consumers, taux).

### Q28. Kafka vs RabbitMQ : comment choisir ?
| Critère | Kafka | RabbitMQ |
|---|---|---|
| Modèle | Log distribué persistant, consommé par pull | Broker de files, push/pull, routage riche |
| Débit | Très élevé (millions/s), batch | Élevé, mais moins sur les très gros volumes |
| Rétention / replay | Oui (rétention, replay, plusieurs consumers indépendants) | Message supprimé après ack (pas de replay ; streams RabbitMQ récents) |
| Ordre | Par partition/clé | Par queue (un seul consumer actif pour l'ordre strict) |
| Routage | Simple (topic + clé/partitions) ; headers | Très riche (direct/topic/fanout/headers, priorities, TTL) |
| Cas d'usage | Event streaming, logs, pipeline de données, event sourcing, découplage haute charge, replay | Task queues, RPC asynchrone, routage complexe, jobs, notifications, intégration legacy |
| Complexité ops | Plus élevée (KRaft/ZK, partitions, rééquilibrage, monitoring lag) | Plus simple à appréhender |
| Livraison | At-least-once / exactly-once (transactions) | At-least-once (ack) ; at-most-once si auto-ack |

Réponse attendue : « Selon le besoin : Kafka si événements persistants, replay, très fort débit, plusieurs consommateurs indépendants ; RabbitMQ si files de tâches, routage fin, simplicité d'exploitation. Les deux sont des compromis, pas une religion. »

### Q29. Spring Cloud Stream : abstraction des brokers.
- Modèle fonctionnel : `Supplier<T>` (source), `Function<T,R>` (processor), `Consumer<T>` (sink) → bindings automatiques vers Kafka/RabbitMQ ; ou annotations `@StreamListener` (legacy) / `StreamBridge` pour envoyer dynamiquement.
- Configuration par binding : `spring.cloud.stream.bindings.<name>.destination`, `.group` (consumer group, durable queue), `.content-type`, `spring.cloud.stream.kafka.binder.*`, `rabbit.binder.*` ; DLQ, retry, partitioning, `maxAttempts`, `backOff`.
- Avantages : portabilité entre brokers, découplage du code métier du broker ; inconvénients : abstraction qui fuit pour les fonctionnalités spécifiques, debugging moins direct, versions/compatibilités ; en entreprise, beaucoup utilisent directement Spring Kafka/AMQP pour garder le contrôle.
- **Spring Cloud Function** : mêmes fonctions déployables en serverless (AWS Lambda, etc.) ou en web (exposition HTTP).

### Q30. Patterns de messaging à connaître.
- **Point-to-point** (queue, un consumer par message) vs **publish/subscribe** (chaque subscriber reçoit une copie, consumer groups en Kafka = load balancing).
- **Request/Reply asynchrone** (corrélation ID, reply queue/topic) ; **RPC asynchrone**.
- **Dead Letter Queue / Channel** + retries exponentiels + traitement manuel/replay.
- **Idempotent consumer**, **transactional outbox**, **inbox**, **deduplication**.
- **Claim Check** : mettre le gros payload dans un store (S3) et passer une référence dans le message.
- **Competing Consumers**, **Priority Queue**, **Message Filter/Router/Translator/Aggregator/Splitter** (EIP, Spring Integration).
- **Event-carried state transfer** : l'événement contient les données nécessaires pour éviter un rappel synchrone (attention taille/PII).
- **Choreography vs Orchestration** (sagas).
- **DLQ monitoring** : une DLQ silencieuse = incidents non traités ; alerter sur la profondeur, dashboard, procédure de replay.

---

## 6. Architecture cloud, Kubernetes et exploitation

### Q31. 12-factor app : les principes et pourquoi ils comptent.
1. Codebase unique versionné (un dépôt par app).
2. Dépendances déclarées explicitement (`pom.xml`/lockfile).
3. Configuration dans l'environnement.
4. Services de support comme ressources attachables (DB, cache, broker par URL).
5. Build, release, run séparés (image immuable promue).
6. Processus **stateless** (session en Redis, pas en mémoire).
7. Port binding (le service expose un port, auto-suffisant).
8. Concurrency (scale par processus/instances, pas de daemon monolithique).
9. Disposability (démarrage rapide, arrêt gracieux, tolérance aux SIGTERM).
10. Dev/prod parity (mêmes types de services, pas de H2 en dev/Postgres en prod idéalement).
11. Logs comme **flux d'événements** (stdout/stderr, pas de fichiers locaux à gérer).
12. Admin processes ponctuels (migrations, console) comme processus séparés.
Lien direct avec Spring Boot : externalisation de config, Actuator health, graceful shutdown, logs stdout/SLF4J, stateless JWT, images Docker.

### Q32. Docker & Kubernetes : les objets et bonnes pratiques pour une app Spring Boot.
- **Docker** : image (layers, immuable), conteneur (processus isolé), volume (données persistantes), réseau, registry. Dockerfile multi-stage : build Maven avec cache des dépendances (`dependency:go-offline`/layers), runtime JRE minimal (Eclipse Temurin JRE, distroless), utilisateur **non-root**, `-XX:MaxRAMPercentage=75`, `-XX:+UseContainerSupport` (défaut), `EXPOSE`, healthcheck ou probes K8s, pas de secrets dans l'image, `.dockerignore`.
- **Kubernetes** : **Pod** (unité de déploiement, conteneurs partageant réseau/volumes), **Deployment** (réplicas, rolling update, ReplicaSet), **Service** (ClusterIP/NodePort/LoadBalancer, DNS stable), **Ingress/Gateway API** (routage L7, TLS), **ConfigMap/Secret**, **Namespace**, **HPA** (autoscaling CPU/métriques custom), **PDB** (disruption budget), **NetworkPolicy**, **ServiceAccount/RBAC**, **CronJob/Job**, **StatefulSet** (bases), **probes** :
  - *liveness* : l'app doit-elle être redémarrée ? (ne pas inclure de dépendances externes → sinon redémarrages en cascade)
  - *readiness* : l'app peut-elle recevoir du trafic ? (inclure la disponibilité des dépendances critiques ou non selon politique)
  - *startup* : pour les démarrages lents (Spring Boot + migrations), évite les faux échecs de liveness.
  - Actuator : `management.endpoint.health.probes.enabled=true` → `/actuator/health/liveness`, `/actuator/health/readiness` (groupes).
- **Ressources** : `requests` (planification) et `limits` (plafond) CPU/mémoire ; mémoire Java = heap + metaspace + threads + direct buffers → définir `-Xmx`/`MaxRAMPercentage` cohérent avec la limite pour éviter l'`OOMKilled` (limite cgroup) ; CPU limits trop bas → throttling.
- **Sécurité K8s** : RBAC minimal, pas de `privileged`, `runAsNonRoot`, `readOnlyRootFilesystem`, secrets externes, network policies, admission controllers (Kyverno/OPA Gatekeeper), images scannées et signées, namespaces par équipe/env.
- **Déploiements** : rolling update (défaut), blue-green (deux environnements, bascule), canary (pourcentage de trafic, analyse métriques), feature flags, rollback (`kubectl rollout undo`), migrations DB compatibles (expand/contract) pour éviter les ruptures entre versions.
- **Alternative conteneurs** : Docker Compose (dev/local), ECS/Fargate, Cloud Run, Azure Container Apps, OpenShift.

### Q33. Comment monitorer et observer un système distribué ?
- **Trois piliers** : **logs** (événements horodatés, structurés JSON, corrélés par `traceId`), **métriques** (agrégats numériques dans le temps : compteurs, jauges, histogrammes), **traces distribuées** (chemin d'une requête à travers les services, spans, contexte propagé W3C `traceparent`).
- **Stack** : OpenTelemetry (SDK/collector, standard), Micrometer + Micrometer Tracing (bridge Spring), Prometheus + Grafana (métriques/dashboards/alertes), Loki/ELK/OpenSearch (logs), Tempo/Jaeger/Zipkin (traces), Sentry (erreurs front/back), Spring Boot Admin.
- **Golden signals** : latence, trafic, erreurs, saturation ; **RED** (Rate, Errors, Duration) pour services ; **USE** (Utilization, Saturation, Errors) pour ressources ; **Four Golden Signals** Google SRE ; métriques JVM (heap, GC, threads), HTTP (p50/p95/p99), DB pool, Kafka lag, cache hit ratio, circuit breaker state, taille des files/DLQ.
- **Logs** : SLF4J + Logback, JSON structuré en prod (MDC : traceId, userId, requestId), niveaux corrects, pas de PII/secrets, rétention, coût, agrégation centralisée, corrélation via `X-Request-Id`.
- **Traces** : instrumenter entrées/sorties (HTTP server/client, DB, Kafka), propager le contexte (Baggage/MDC), échantillonnage (têtes/queues, 100 % en erreur ou échantillonnage adaptatif), span attributes utiles mais sans secrets.
- **Alerting** : basé sur les symptômes (SLO/burn rate, latence p99, taux d'erreur, saturation) plutôt que sur les causes ; éviter l'alert fatigue ; runbooks ; post-mortems sans blâme.
- **SLO/SLI/error budget** : SLI = mesure (ex. % requêtes < 300ms), SLO = objectif (99,9 % sur 30 jours), error budget = 100 % − SLO → arbitre entre fiabilité et vélocité ; alertes multi-fenêtres sur consommation du budget.
- Ton projet : Actuator health/info, `X-Request-Id` + MDC traceId → base d'observabilité ; évolutions : Micrometer/Prometheus, traces OpenTelemetry, logs JSON.

### Q34. Sécurité cloud & DevSecOps : que doit savoir un architecte/auditeur ?
- **Modèle de responsabilité partagée** : le fournisseur cloud sécurise le cloud (infra), le client sécurise ce qui est dans le cloud (IAM, config, données, apps).
- **IAM** : moindre privilège, rôles vs utilisateurs, fédération/SSO, MFA, rotation des clés, pas de clés longue durée (préférer rôles/IRSA/Workload Identity), revue des accès.
- **Réseau** : segmentation (VPC, sous-réseaux privés, security groups, network policies), pas de base exposée publiquement, bastion/SSM, TLS partout (y compris interne), WAF, DDoS.
- **Données** : chiffrement au repos (KMS) et en transit (TLS 1.2+), classification, sauvegardes chiffrées et **testées**, rétention, DLP, masquage/tokenisation, souveraineté.
- **Chaîne d'approvisionnement** : dépendances scannées (SCA, Dependabot/Renovate, OWASP DC, Trivy/Grype), images scannées + signées (cosign/Sigstore), SBOM (CycloneDX/SPDX), builds reproductibles, secrets scanning (Gitleaks/TruffleHog), SLSA.
- **Pipeline** : séparation des environnements, approbations pour la prod, traçabilité des déploiements, artefacts signés, accès CI/CD restreint, pas de secrets dans les logs.
- **Détection** : audit logs cloud (CloudTrail/Activity Logs), SIEM, GuardDuty/Defender, alertes sur configurations critiques, CSPM, scan continu.
- **Conformité** : ISO 27001, SOC 2, RGPD, PCI DSS, HIPAA, NIS2/DORA selon secteur ; politiques, preuves, audits.
- **Résilience** : multi-AZ par défaut, RTO/RPO définis, PRA/DRP testé (restauration de sauvegardes), plan de continuité, gestion des secrets/incidents.

### Q35. Comment estimer la capacité et dimensionner un système ? (system design)
1. **Exigences fonctionnelles** puis **non fonctionnelles** : utilisateurs actifs, requêtes/s (moyenne/pointe), taille des données, latence cible (p95/p99), disponibilité (SLO), cohérence, rétention, sécurité/conformité.
2. **Estimations dos à l'envers** (back-of-the-envelope) : QPS = utilisateurs actifs × actions/jour / 86400 × facteur de pointe ; stockage = volume × rétention × réplication ; bande passante ; nombre de serveurs approximatif ; ordres de grandeur (1 M req/j ≈ 12 req/s moyen, pointe ×3–10).
3. **Architecture de haut niveau** : client → CDN/WAF → API Gateway/LB → services stateless → cache → DB primaire/réplicas → stockage objet → broker/workers ; file d'attente pour absorber les pointes.
4. **Choix de données** : schéma, index, partitionnement, réplication, cohérence ; cache (quoi, TTL, invalidation).
5. **Points chauds** : lecture vs écriture, clés chaudes (hot partition), contention DB, sérialisation, taille des réponses, N+1, amplification.
6. **Scalabilité** : horizontal (stateless), partitionnement par clé/tenant, sharding si nécessaire, async pour lisser, cache multi-niveaux, read replicas, CQRS.
7. **Fiabilité** : réplication, multi-AZ, sauvegardes/PRA, timeouts/CB/retry, dégradation gracieuse, rate limiting, files bornées.
8. **Sécurité/observabilité/coût** : menaces, chiffrement, secrets, logs/métriques/traces, SLO, FinOps (dimensionnement, réservations, stockage, egress).
9. **Trade-offs explicites** : ce qu'on sacrifie (simplicité vs scalabilité, cohérence vs latence, coût vs résilience) ; alternatives écartées et pourquoi.
10. **Évolution** : ce qui casse à 10×, 100× ; plan de migration.

### Q36. Questions d'architecture pièges (réponses attendues).
1. **« Faut-il des microservices pour un nouveau projet ? »** Non par défaut : monolithe modulaire d'abord ; extraire quand le besoin d'autonomie/scalabilité est démontré ; sinon coût et complexité injustifiés.
2. **« Comment faire une transaction entre deux services ? »** Éviter : redécouper les agrégats/frontières ; sinon saga + compensations + idempotence + outbox ; 2PC en dernier recours (rare, coûteux).
3. **« Comment garantir qu'un événement n'est pas perdu ? »** Outbox transactionnel + broker durable (`acks=all`, réplication, min ISR ≥ 2) + consumer idempotent + DLQ + monitoring ; accepter au moins une fois.
4. **« Comment éviter les doubles paiements ? »** Clé d'idempotence côté API + contrainte unique + machine à états + idempotence côté consommateur/provider de paiement.
5. **« Faut-il une base par service ? »** Oui en principe (autonomie, pas de couplage par le schéma) ; en pratique, partager une base peut être un compromis de transition, mais c'est un couplage fort à documenter et sortir ; interdit pour les lecturesinter-domaines → API/événements/projections.
6. **« Comment gérer un service legacy sans le réécrire ? »** Strangler Fig + ACL + événements/CDC, extraire par capacité, jamais big-bang.
7. **« Faut-il mettre un cache partout ? »** Non : seulement après mesure, avec TTL/invalidation/cohérence acceptée ; le cache ajoute de la complexité et des bugs de fraîcheur.
8. **« Kafka garantit-il l'ordre ? »** Seulement par partition ; même clé → même partition ; pas d'ordre global ; si ordre strict par entité, utiliser l'ID d'entité comme clé.
9. **« Microservice = conteneur ? »** Non : un microservice est un découpage logique/déployable ; il peut tourner en conteneur, VM, serverless. Inversement, un conteneur n'est pas forcément un microservice.
10. **« API Gateway = sécurité complète ? »** Non : authentification grossière et routage ; chaque service applique l'autorisation fine (défense en profondeur), surtout si joignable dans le réseau interne.
11. **« Event-driven = temps réel ? »** Non : asynchrone, cohérence éventuelle ; latence variable (ms à secondes/minutes selon batch/retry) ; ne pas promettre du temps réel si le pipeline est asynchrone.
12. **« Quelle différence entre orchestration et chorégraphie ? »** Orchestrateur central qui pilote (visibilité, couplage) vs services réactifs aux événements (découplage, complexité de compréhension) ; souvent hybride.
13. **« Comment migrer une base de données sans downtime ? »** Expand-contract : double écriture/CDC, backfill, double lecture/vérification, bascule progressive par feature flag, puis suppression de l'ancien ; répétition en préprod, rollback préparé.
14. **« Comment gérer le multi-tenant ? »** Modèles : base par tenant (isolation forte, coût), schéma par tenant, colonne `tenant_id` + Row Level Security (PostgreSQL RLS) ou filtrage applicatif systématique + tests ; attention aux fuites cross-tenant (cache, logs, index, événements), bruit voisin, quotas, suppression de tenant (RGPD).
15. **« Quel est ton plus grand échec technique ? »** Choisir un exemple réel, expliquer la cause racine, la correction, ce que tu as changé dans ta façon de travailler (post-mortem, tests, monitoring). Voir fichier 15.
