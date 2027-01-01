# 01 — Spring Boot : fondamentaux

> Questions très fréquentes en entretien (niveau junior → confirmé).
> Format : **Q** → réponse courte, puis détail / piège / exemple projet.

---

## 1. Concepts généraux

### Q1. Quelle est la différence entre Spring et Spring Boot ?
**Réponse courte :** Spring Framework est le socle Java (IoC, DI, AOP, MVC, transactions…). Spring Boot est une **surcouche d'opinion** au-dessus de Spring qui simplifie la configuration, le démarrage et le déploiement : auto-configuration, starters, serveur embarqué, propriétés externes, Actuator.

Détails :
- Spring Framework = bibliothèque. Il faut déclarer les beans, le `DispatcherServlet`, le `DataSource`, le `EntityManagerFactory`, un serveur (Tomcat externe), etc.
- Spring Boot = **convention plutôt que configuration**. Il devine la configuration selon le classpath (`@EnableAutoConfiguration`), fournit des **starters** (dépendances cohérentes), un **serveur embarqué**, des **profils**, des **propriétés typées**, **Actuator** et un **fat JAR** exécutable.
- Spring Boot **n'est pas un framework séparé** : c'est Spring. On peut d'ailleurs utiliser `@Configuration`/`@Bean` classiques et écarter une auto-configuration.

Piège : « Spring Boot remplace-t-il Spring ? » Non, il l'emballe et l'opinionne. « Spring Boot est-il obligatoire pour faire du microservice ? » Non.

### Q2. Qu'est-ce que l'inversion de contrôle (IoC) et l'injection de dépendances (DI) ?
**Réponse courte :** L'IoC délègue au conteneur Spring la création et la gestion du cycle de vie des objets (beans). La DI est le moyen de fournir les dépendances d'un objet de l'extérieur (constructeur, setter, champ) au lieu que l'objet les instancie lui-même (`new`).

Avantages : couplage faible, testabilité (mocks), configuration centralisée, remplacement d'implémentations, gestion du cycle de vie (transactions, AOP, proxies).

Exemple :
```java
@Service
public class ArticleService {
    private final ArticleRepository repository; // injection par constructeur
    public ArticleService(ArticleRepository repository) { this.repository = repository; }
}
// Avec Lombok : @RequiredArgsConstructor
```

**Types d'injection :**
| Type | Recommandation | Remarque |
|---|---|---|
| Constructeur | ✅ à privilégier | Dépendances `final`, testable sans Spring, échec au démarrage si dépendance manquante, compatible avec l'immutabilité |
| Setter | Pour dépendances optionnelles | `@Autowired(required=false)` implicite avec `Optional` |
| Champ (`@Autowired` sur field) | ❌ à éviter | Cache la complexité, difficile à tester hors Spring, pas de `final`, favorise les cycles |

Depuis Spring 4.3, `@Autowired` est implicite s'il n'y a **qu'un seul constructeur**. Depuis Spring Framework 6 / Boot 3, les paramètres de constructeur peuvent aussi être injectés sans `@Autowired` s'ils sont uniques.

**Bon réflexe entretien :** « injection par constructeur, champs `final`, pas de champ `@Autowired` ».

### Q3. Qu'est-ce qu'un bean Spring ? Quels sont ses scopes ?
**Réponse courte :** Un bean est un objet instancié, assemblé et géré par le conteneur IoC Spring. Par défaut, le scope est **singleton** (une instance par contexte Spring).

Scopes standards :
| Scope | Instances | Usage |
|---|---|---|
| `singleton` (défaut) | 1 par ApplicationContext | Services, repositories, composants sans état |
| `prototype` | 1 nouvelle à chaque demande/itération | Objets à état éphémère ; Spring ne gère pas la destruction |
| `request` | 1 par requête HTTP | Composants liés à une requête (web) |
| `session` | 1 par session HTTP | État utilisateur en session |
| `application` | 1 par ServletContext | Rare |
| `websocket` | 1 par session WebSocket | Rare |

Web : via `@Scope(value = WebApplicationContext.SCOPE_REQUEST, proxyMode = ScopedProxyMode.TARGET_CLASS)` si injection d'un bean request-scoped dans un singleton (proxy).

**Piège :** un bean singleton doit être **sans état mutable partagé** (ou synchronisé) sinon race conditions. Les services Spring sont des singletons par défaut : ne jamais y stocker de données utilisateur dans un champ.

### Q4. Explique le cycle de vie d'un bean Spring.
1. **Définition** : `@Component`/`@Bean`/scan → `BeanDefinition` (`BeanDefinitionRegistryPostProcessor`, `BeanFactoryPostProcessor`).
2. **Instanciation** : constructeur / factory method.
3. **Injection des dépendances** (constructeur, setter, champ).
4. **Callbacks d'initialisation** : `@PostConstruct` (Jakarta), `InitializingBean.afterPropertiesSet()`, méthode `initMethod`.
5. **Post-processeurs** : `BeanPostProcessor.postProcessBeforeInitialization` puis `postProcessAfterInitialization` → c'est là que sont créés les **proxies AOP** (`@Transactional`, `@Async`, `@Cacheable`, sécurité).
6. **Utilisation**.
7. **Destruction** (à la fermeture du contexte) : `@PreDestroy`, `DisposableBean.destroy()`, `destroyMethod` (par défaut `close`/`shutdown` détecté pour `AutoCloseable`).
8. Les beans `prototype` ne passent pas par la destruction gérée.

### Q5. À quoi servent les annotations stéréotypes ? Différences ?
- `@Component` : composant générique détecté par le component scan.
- `@Service` : sémantique métier (aucun comportement technique spécial, mais lisibilité/architecture).
- `@Repository` : accès données ; ajoute la **traduction des exceptions** de persistance en `DataAccessException` (via `PersistenceExceptionTranslationPostProcessor`).
- `@Controller` : contrôleur MVC (retourne des vues / `Model`).
- `@RestController` = `@Controller` + `@ResponseBody` : retour direct dans le corps HTTP (JSON/XML).
- `@Configuration` : classe de configuration ; `@Bean` déclare un bean ; les méthodes `@Bean` sont interceptées (CGLIB) pour garantir le singleton inter-bean.
- `@ConfigurationProperties` : liaison typée d'un préfixe de propriétés.

Meta-annotations : toutes dérivent de `@Component` (sauf `@Configuration` qui est aussi un `@Component`), donc scannées par `@SpringBootApplication` dans le package de l'application et ses sous-packages.

### Q6. `@Autowired`, `@Qualifier`, `@Primary`, `@Resource`, `@Inject` ?
- `@Autowired` (Spring) : injection par type ; si plusieurs candidats → `NoUniqueBeanDefinitionException`.
- `@Qualifier("nomBean")` : désambiguïse par nom/qualifieur.
- `@Primary` : candidat par défaut quand plusieurs beans existent.
- `@Resource` (Jakarta) : injection par nom d'abord puis type.
- `@Inject` (Jakarta/DI) : équivalent standard de `@Autowired`.
- `ObjectProvider<T>` / `List<T>` / `Map<String,T>` : injection de tous les candidats (utile pour Strategy pattern).
- `@Profile` / `@ConditionalOnProperty` : activer un bean selon profil/propriété.

### Q7. Spring Boot : que fait exactement `@SpringBootApplication` ?
C'est une méta-annotation composite de :
1. `@SpringBootConfiguration` (dérive de `@Configuration`),
2. `@EnableAutoConfiguration` (active l'auto-configuration),
3. `@ComponentScan` (scanne le package courant et ses sous-packages, avec filtres d'exclusion).

Elle n'active **pas** `@ConfigurationPropertiesScan` (il faut l'ajouter pour scanner les `@ConfigurationProperties` hors `@Component`, comme dans ton projet). Ni `@EnableScheduling`, `@EnableAsync`, `@EnableCaching`, `@EnableMethodSecurity` : opt-in explicite.

### Q8. Qu'est-ce que l'auto-configuration Spring Boot ? Comment fonctionne-t-elle ?
**Réponse courte :** Au démarrage, Spring Boot lit les auto-configurations candidates (fichiers `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` depuis Boot 2.7/3) et n'applique que celles dont les **conditions** sont satisfaites (`@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty`, `@ConditionalOnBean`, `@ConditionalOnWebApplication`…).

Mécanisme :
- `@EnableAutoConfiguration` importe `AutoConfigurationImportSelector`, qui charge les classes listées.
- Chaque auto-config est conditionnée : ex. `DataSourceAutoConfiguration` s'active si `DataSource` est sur le classpath et qu'aucun bean `DataSource` n'est déjà défini ; `JacksonAutoConfiguration` si Jackson est présent ; `SecurityAutoConfiguration` si Spring Security est présent.
- **Back-off** : si tu déclares ton propre bean (`@Bean DataSource`), l'auto-config par défaut recule (`@ConditionalOnMissingBean`).
- Diagnostic : lancer avec `--debug` → rapport `CONDITIONS EVALUATION REPORT` (positive/negative matches), ou Actuator `/actuator/conditions`.
- Exclure : `@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)` ou `spring.autoconfigure.exclude=...`.
- Auto-config custom : classe annotée `@AutoConfiguration` + conditions + enregistrée dans `AutoConfiguration.imports` (ou `@Import`).

Exemple de condition :
```java
@AutoConfiguration
@ConditionalOnClass(name = "com.example.MailClient")
@ConditionalOnProperty(prefix = "app.mail", name = "enabled", havingValue = "true")
public class MailAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    MailClient mailClient(MailProperties props) { return new MailClient(props); }
}
```

**Piège :** l'ordre des auto-configs est important (`@AutoConfiguration(before = ...)`). Un bean utilisateur (`@Bean`/`@Component`) a priorité sur l'auto-config via `@ConditionalOnMissingBean`.

### Q9. Qu'est-ce qu'un starter Spring Boot ? Cite des starters.
Un starter est un **POM descripteur** qui agrège des dépendances cohérentes et transitives, sans code. Exemples :
- `spring-boot-starter-webmvc` (Spring Boot 4 ; avant : `spring-boot-starter-web`) : MVC + Tomcat + Jackson.
- `spring-boot-starter-webflux` : réactif (Reactor Netty).
- `spring-boot-starter-data-jpa` : Spring Data JPA + Hibernate + HikariCP.
- `spring-boot-starter-security`, `-validation`, `-actuator`, `-test`.
- `spring-boot-starter-data-redis`, `-amqp`, `-kafka` (ou modules Spring Kafka), `-flyway`, `-batch`, `-oauth2-resource-server`, `-graphql`.
- Boot 4 a **modularisé** les starters (`webmvc` vs `webflux`, starters de test séparés `webmvc-test`, `data-jpa-test`, `security-test`) et utilise **Jackson 3** (`tools.jackson`) par défaut.

**Créer son propre starter** : module `autoconfigure` + module `starter` (POM vide qui dépend de l'autoconfigure et des libs), classe `@AutoConfiguration`, fichier `AutoConfiguration.imports`, métadonnées de configuration (`spring-configuration-metadata.json`). Les utilisateurs l'ajoutent et obtiennent les beans automatiquement.

### Q10. Spring Boot 4 / Spring Framework 7 : que retenir ?
- **Java** : socle relevé (17+ ; ton projet cible 25, JDK 26 validé), support de **virtual threads** (Java 21+) via `spring.threads.virtual.enabled=true`.
- **Jakarta EE 11** : namespace `jakarta.*` (plus de `javax.*` depuis Boot 3).
- **Jackson 3** (`tools.jackson.*`) par défaut dans Boot 4 : attention aux bibliothèques qui tirent encore Jackson 2 (`com.fasterxml.jackson`).
- **Starters modulaires** (webmvc, webflux, test slices séparés), **API versioning** intégré, améliorations **observabilité** (Micrometer/OTel), **native image/GraalVM**, **Spring Security 7** (DSL lambda, suppression des API dépréciées).
- Pas de `WebSecurityConfigurerAdapter` depuis Security 5.7/6 : on déclare un bean `SecurityFilterChain`.

### Q11. Décris le démarrage d'une application Spring Boot (`SpringApplication.run`).
1. Création de l'`SpringApplication`, déduction du type d'application (Servlet/Reactive/None).
2. Préparation de l'environnement : chargement des propriétés (fichiers `application*.properties`, profil actif, variables d'env, arguments CLI, config importée).
3. Impression du banner (optionnelle).
4. Création du `ApplicationContext` (AnnotationConfigServletWebServerApplicationContext en MVC).
5. Chargement des définitions de beans : `@SpringBootApplication`, component scan, auto-configurations (import selector + conditions), `@ConfigurationProperties`.
6. Rafraîchissement du contexte (`refresh`) : instanciation des beans singletons, post-processeurs, création du serveur web embarqué, publication des événements.
7. Exécution des `ApplicationRunner`/`CommandLineRunner` (première couche après le démarrage du contexte — dans ton projet, `DataSeeder` s'exécute après Flyway/Hibernate).
8. `ApplicationReadyEvent` → application prête.
9. Échec éventuel → `ApplicationFailedEvent` (`FailureAnalyzers`).

### Q12. Différence entre `ApplicationRunner`, `CommandLineRunner`, `@PostConstruct`, `@EventListener` ?
| Mécanisme | Quand | Remarque |
|---|---|---|
| `@PostConstruct` | Après injection du bean, avant que le contexte ne soit entièrement prêt | Ne pas faire d'appels lourds/dépendants d'autres beans pas encore prêts |
| `ApplicationRunner` / `CommandLineRunner` | Après contexte prêt et serveur démarré | `ApplicationRunner` reçoit `ApplicationArguments` ; ordre via `@Order` |
| `@EventListener(ApplicationReadyEvent.class)` | Après `ApplicationRunner`/`CommandLineRunner` | Idéal pour init différée |
| `@EventListener(ApplicationStartedEvent.class)` | Serveur démarré, avant runners | — |
| `InitializingBean` | Callback programmatique équivalent `@PostConstruct` | Préférer l'annotation |

### Q13. Qu'est-ce que le profil Spring (`spring.profiles.active`) et comment configurer par environnement ?
Un profil active conditionnellement des beans (`@Profile("dev")`) et des fichiers de propriétés (`application-dev.properties`, `application-prod.properties`). Ordre de priorité : propriétés spécifiques au profil > propriétés par défaut ; variables d'environnement > fichiers ; arguments CLI > variables d'environnement > fichiers `application.properties`.

Bonnes pratiques :
- Profils `dev`, `test`, `prod` (éviter `prod` avec `ddl-auto=update`, seed, Swagger, logs SQL).
- Secrets **jamais** dans les fichiers versionnés : `.env` ignoré, variables d'environnement, Vault/K8s Secrets en prod.
- `spring.config.import=optional:file:.env[.properties]` pour le confort local (ton projet), mais en prod l'environnement prend le relais.
- `spring.profiles.default=dev` pour un démarrage local sans variable.

### Q14. `@ConfigurationProperties` vs `@Value` ?
- `@Value("${app.x}")` : injection ponctuelle, SpEL possible, pas de validation groupée, pas de binding typé complexe.
- `@ConfigurationProperties(prefix = "app")` : liaison typée, structurée, **relaxed binding** (`app.jwt.access-token-ttl` ↔ `accessTokenTtl`), validation via `@Validated` + Jakarta, idéal pour des groupes (`app.jwt`, `app.storage`, `app.cors`), métadonnées IDE.
- Dans ton projet : `AppProperties` avec `@Validated` → **fail fast** au démarrage si `JWT_SECRET` manque ou est trop court.
- Activer le scan : `@ConfigurationPropertiesScan` ou `@EnableConfigurationProperties(AppProperties.class)`.

### Q15. Comment ordonner les sources de configuration dans Spring Boot ?
Ordre de priorité croissant (extrait utile) :
1. Valeurs par défaut (`SpringApplication.setDefaultProperties`).
2. `application.properties` dans le classpath.
3. `application-{profil}.properties`.
4. Fichiers externes (`config/`, répertoire courant).
5. Variables d'environnement (relaxed binding : `SPRING_PROFILES_ACTIVE`, `APP_JWT_SECRET`).
6. Propriétés système Java (`-D...`).
7. Arguments de ligne de commande (`--server.port=9090`).
8. `@TestPropertySource`, `@DynamicPropertySource` (tests).

### Q16. Comment fonctionne Actuator ? Quels endpoints exposer en prod ?
Actuator expose des endpoints d'exploitation via HTTP/JMX : `health`, `info`, `metrics`, `prometheus`, `env`, `loggers`, `threaddump`, `heapdump`, `mappings`, `conditions`, `beans`, `scheduledtasks`, `caches`, `httptrace`/`httpexchanges`, `startup`, `shutdown` (désactivé par défaut).
- Exposition : `management.endpoints.web.exposure.include=health,info` (par défaut seul `health` est exposé).
- Sécurité : restreindre/authentifier, ne jamais exposer `env`, `heapdump`, `shutdown` publiquement.
- Santé : `management.endpoint.health.show-details=when-authorized` ; indicateurs DB, disque, ping, etc. ; agrégat UP/DOWN.
- Personnalisation : `HealthIndicator` custom, `InfoContributor`.
- Métriques : Micrometer → Prometheus/Grafana. Dans ton projet, seuls `health,info` sont exposés (et `health` en prod).

---

## 2. AOP, transactions et événements

### Q17. Qu'est-ce que l'AOP dans Spring ? Comment fonctionne-t-elle ?
L'AOP (Programmation Orientée Aspect) permet d'ajouter des comportements transverses (logging, transactions, sécurité, cache, retry, métriques) sans polluer le code métier.
- Concepts : **aspect**, **pointcut** (où), **advice** (`@Before`, `@After`, `@AfterReturning`, `@AfterThrowing`, `@Around`), **join point**, **weaving**.
- Spring AOP utilise des **proxies** (JDK dynamic proxy si interface, CGLIB sinon — CGLIB par défaut depuis Spring Boot 2) créés au `postProcessAfterInitialization`.
- Limites :
  - **Auto-invocation** : un appel `this.methode()` à l'intérieur du même bean ne passe pas par le proxy → `@Transactional`, `@Async`, `@Cacheable` ignorés.
  - Méthodes `private`, `final`, `static` ou classes `final` non interceptées par CGLIB (sauf proxy JDK avec interface).
  - Un bean qui s'appelle lui-même ne s'injecte pas lui-même (cycle) : utiliser `AopContext.currentProxy()` (pas idéal), `TransactionTemplate`, ou déplacer la méthode dans un autre bean.
- `AspectJ` (weaving au chargement/compilation) est plus puissant (champs, constructeurs, self-invocation) mais plus complexe ; Spring AOP suffit dans 95 % des cas.

### Q18. Comment fonctionne `@Transactional` ? Quels pièges ?
**Réponse courte :** un proxy autour du bean ouvre une transaction avant la méthode et la commit (ou rollback) après. Par défaut, rollback sur `RuntimeException`/`Error` uniquement.

Pièges classiques :
1. **Auto-invocation** : `service.methodeA()` appelle `this.methodeB()` → l'annotation sur `B` est ignorée.
2. Méthode `private`/`final` → pas de proxy.
3. `@Transactional` sur une classe **non Spring** (`new`) → aucune transaction.
4. **Rollback** : les exceptions **checked** ne déclenchent pas de rollback par défaut (sauf `rollbackFor = Exception.class`). Inversement `noRollbackFor = X.class` pour commit malgré exception (cas de ton `AuthService.rafraichir` : la révocation doit être persistée même si un 401 est levé ensuite).
5. **`readOnly = true`** : pas un verrou de lecture, mais Hibernate ne flush pas, optimisations ; ne jamais y écrire.
6. **Transaction longue** avec appels HTTP → connexions bloquées, pool saturé. Séparer les appels externes.
7. **`@Transactional` dans un contrôleur** : mauvaise frontière, le HTTP et la sérialisation entrent dans la transaction ; à mettre dans les services.
8. Exception attrapée dans la méthode → pas de rollback (si tu `catch` et ne relances pas).
9. Propagation `REQUIRES_NEW` peut provoquer des deadlocks si deux transactions se disputent les mêmes lignes.
10. `open-in-view=true` (défaut) masque les `LazyInitializationException` mais garde la connexion/le contexte ouvert pendant la vue/JSON → à désactiver en prod (ton projet : `open-in-view=false`).

### Q19. Quelles sont les propagations transactionnelles ?
| Propagation | Comportement | Cas d'usage |
|---|---|---|
| `REQUIRED` (défaut) | Rejoint la transaction existante ou en crée une | Cas général |
| `REQUIRES_NEW` | Suspend l'existante et crée une nouvelle transaction indépendante | Audit/log qui doit persister même si la transaction métier rollback ; attention aux deadlocks |
| `NESTED` | Savepoint dans la transaction existante | Rollback partiel (support JDBC) |
| `SUPPORTS` | Rejoint si existante, sinon sans transaction | Lecture flexible |
| `NOT_SUPPORTED` | Suspend la transaction | Opérations non transactionnelles longues |
| `MANDATORY` | Exige une transaction existante sinon exception | Sous-méthodes obligatoirement dans une tx |
| `NEVER` | Interdit toute transaction existante | Contrôle strict |

### Q20. Quels sont les niveaux d'isolation et les anomalies ?
Anomalies : **dirty read**, **non-repeatable read**, **phantom read**, **lost update**.
| Niveau | Dirty | Non-repeatable | Phantom | Remarque |
|---|---|---|---|---|
| `READ_UNCOMMITTED` | possible | possible | possible | Rare, non supporté par PostgreSQL |
| `READ_COMMITTED` | non | possible | possible | **Défaut PostgreSQL** (et Oracle) |
| `REPEATABLE_READ` | non | non | possible en théorie (pas en PostgreSQL) | MySQL InnoDB par défaut |
| `SERIALIZABLE` | non | non | non | Le plus sûr, le moins concurrent |

PostgreSQL implémente `REPEATABLE_READ` comme un snapshot (pas de phantom) et `SERIALIZABLE` avec SSI (détection des conflits de sérialisation, erreurs à retenter). En pratique : `READ_COMMITTED` + verrous optimistes (`@Version`) + contraintes d'unicité couvrent la majorité des besoins. Ne pas mettre `SERIALIZABLE` partout par réflexe.

### Q21. Comment fonctionnent les événements Spring ?
- Publication : `ApplicationEventPublisher.publishEvent(monEvent)` (les événements n'ont plus besoin d'étendre `ApplicationEvent` depuis Spring 4.2).
- Écoute : `@EventListener` sur une méthode (paramètre = type d'événement) ; `@TransactionalEventListener` pour écouter **après commit** (`phase = AFTER_COMMIT`, `AFTER_ROLLBACK`, `BEFORE_COMMIT`, `AFTER_COMPLETION`).
- `@Order` pour l'ordre, `@Async` pour l'asynchrone (attention : si l'écouteur async échoue, la transaction n'est pas annulée → fiabilité/outbox).
- Événements applicatifs utiles : `ContextRefreshedEvent`, `ApplicationReadyEvent`, `ApplicationFailedEvent`, `ContextClosedEvent`.
- Usage typique : après création d'une commande → notification, indexation, audit, **sans coupler** les modules. Limite : en microservices, un événement in-process ne suffit pas → broker (Kafka/RabbitMQ) + outbox.

---

## 3. Configuration, profil, exploitation

### Q22. Qu'est-ce que le fichier `application.properties` / `application.yml` ? Différences ?
Les deux configurent Spring Boot ; `.properties` est clé=valeur, `.yml` est hiérarchique. YAML est plus lisible pour les structures, mais attention aux indentation et aux valeurs spéciales. Les deux peuvent coexister (properties a priorité sur yml pour une même clé selon l'ordre de chargement — éviter de mélanger). En entreprise, on trouve souvent YAML ; ton projet utilise properties par simplicité.

### Q23. Comment gérer les secrets ?
- Jamais dans Git (`.env` ignoré, `application.properties` sans secrets).
- Variables d'environnement, secrets K8s, Vault (Spring Vault / Spring Cloud Vault), AWS Secrets Manager, Azure Key Vault.
- Rotation de clé JWT / DB.
- Ne pas logger les secrets, ne pas les inclure dans les réponses d'erreur.
- Chiffrement au repos, contrôle d'accès, audit.
- En local : `.env` + `spring.config.import=optional:file:.env[.properties]` (ton projet) ; ne jamais commiter le `.env`, fournir un `.env.example`.

### Q24. Qu'est-ce que le serveur embarqué ? Comment changer le port / le serveur ?
Spring Boot embarque Tomcat par défaut (starter webmvc) ou Reactor Netty/Undertow/Jetty selon les dépendances/configuration. Le serveur est démarré par le contexte ; le JAR est exécutable (`java -jar app.jar`).
- Port : `server.port=8080` ou `--server.port=9090` ou `SERVER_PORT`.
- Changer de serveur : exclure Tomcat et ajouter Undertow/Jetty, ou starter webflux (Netty).
- `server.shutdown=graceful` + `spring.lifecycle.timeout-per-shutdown-phase=20s` pour laisser finir les requêtes en cours (ton projet).
- Dernière version : `server.compression.enabled=true`, `server.forward-headers-strategy=framework` derrière un reverse proxy, `server.error.include-stacktrace=never` pour ne pas fuiter.

### Q25. Comment fonctionne le rechargement à chaud ? DevTools ?
`spring-boot-devtools` (scope runtime, optional) : redémarre automatiquement le contexte quand le classpath change, LiveReload pour le front, propriétés de dev par défaut (cache désactivé, H2 console…). À exclure du JAR de prod (`optional=true`, désactivé en packaged app). Alternative : JRebel, ou redémarrage manuel via IDE.

### Q26. Qu'est-ce que `@Configuration` + `@Bean` ? Différence avec `@Component` ?
- `@Component` sur une classe : Spring crée le bean via le constructeur et fait le scan.
- `@Bean` sur une méthode d'une classe `@Configuration` : permet d'instancier des classes **tierces** (non annotées), de configurer finement, d'utiliser des builders, de choisir une implémentation conditionnelle.
- `proxyBeanMethods=true` (défaut) garantit que les appels entre méthodes `@Bean` renvoient le même singleton ; `proxyBeanMethods=false` (Lite mode) évite les proxies CGLIB (performance) mais les appels inter-méthodes créent de nouvelles instances.
- `@Import` pour importer une config ; `@ConditionalOnMissingBean` dans une auto-config.

### Q27. Qu'est-ce que la validation de configuration au démarrage (fail fast) ?
Avec `@ConfigurationProperties` + `@Validated` + contraintes Jakarta (`@NotBlank`, `@Size`, `@Min`, `@Valid`), Spring refuse de démarrer si une propriété est manquante/invalide. Pour JWT, on peut aussi valider la longueur de clé dans le constructeur/`@PostConstruct` (ton `JwtService` refuse < 256 bits). Avantage : détecter les erreurs de config au déploiement plutôt qu'en production à la première requête.

### Q28. Comment gérer les exceptions au niveau global dans Spring Boot ?
`@RestControllerAdvice` + `@ExceptionHandler` (dans ton projet : `GlobalExceptionHandler` → `ProblemDetail` RFC 9457, codes stables, `requestId`, aucune stacktrace en réponse). Détails et catalogue dans le fichier 02.

### Q29. `@Scheduled`, `@Async`, `@Cacheable` : points communs et pièges ?
Tous reposent sur des **proxies AOP** → mêmes pièges (auto-invocation, private/final). Il faut activer `@EnableScheduling`, `@EnableAsync`, `@EnableCaching`. Pour les tâches planifiées en plusieurs instances : verrou distribué (ShedLock, Quartz en mode cluster, ou leader election). `@Async` doit retourner `void`/`Future`/`CompletableFuture`, utiliser un `TaskExecutor` dédié (pas le simple executor par défaut), gérer les exceptions (`AsyncUncaughtExceptionHandler`). Voir fichiers 05 et 07.

### Q30. Qu'est-ce que Spring Boot Admin et Micrometer ?
- **Micrometer** : façade de métriques (comme SLF4J pour les logs), exporte vers Prometheus, Graphite, Datadog, CloudWatch, etc. Spring Boot l'auto-configure ; `MeterRegistry` fournit compteurs, jauges, timers, distribution summaries. Actuator `metrics` + `prometheus`.
- **Spring Boot Admin** : application (serveur) qui agrège et affiche les endpoints Actuator de plusieurs clients (santé, métriques, logs, env, heap dump). Utile en interne, à sécuriser.

---

## 4. Pièges et questions de compréhension

### Q31. Un bean singleton est-il thread-safe dans Spring ?
**Non par défaut.** Spring garantit une seule instance, pas la sécurité des accès concurrents à ses champs. Si le bean a un état mutable partagé, il faut le synchroniser, utiliser des structures concurrentes, des variables locales, ou changer de scope. Les services/repositories bien conçus sont **sans état** (`final` repositories, pas de champs modifiés par requête) et donc thread-safe. Les contrôleurs aussi : pas de champ d'état par requête. `ThreadLocal` (et `SecurityContextHolder`, `MDC`) est lié au thread et doit être nettoyé (fuites dans les pools de threads).

### Q32. Peut-on injecter un bean prototype dans un singleton ? Que se passe-t-il ?
L'injection se fait **une seule fois** à la création du singleton → le singleton garde toujours la même instance prototype. Pour obtenir une nouvelle instance à chaque appel : `ObjectProvider<T>.getObject()`, `@Lookup`, ou un proxy scoped (`ScopedProxyMode.TARGET_CLASS`). Piège classique.

### Q33. Pourquoi une dépendance circulaire pose-t-elle problème ? Comment Spring la gère-t-il ?
A ↔ B : Spring ne peut pas construire l'un sans l'autre. Depuis Boot 2.6, les cycles sont **interdits par défaut** (`spring.main.allow-circular-references=false`). Solutions : refactoriser (extraire un service, inverser la dépendance via événements), `@Lazy` sur un des points d'injection (contournement), setter/field injection (masque le problème). En entretien : dire que le cycle révèle souvent un défaut de conception, et qu'on préfère refactoriser plutôt que `@Lazy`.

### Q34. Qu'est-ce que le component scanning ? Pourquoi un bean n'est-il pas trouvé ?
`@ComponentScan` scanne le package de la classe `@SpringBootApplication` et ses sous-packages. Si une classe `@Service` est dans un package frère/extérieur, elle n'est pas scannée → `NoSuchBeanDefinitionException`. Solutions : déplacer la classe, `@ComponentScan("com.autre")`, `@Import`, ou déclarer un `@Bean` dans une `@Configuration` scannée. Autres causes : classe non annotée, profil inactif, `@ConditionalOn...` non satisfait, package dans un module non importé, bean exclu.

### Q35. Différence entre `@SpringBootTest`, `@WebMvcTest`, `@DataJpaTest` ?
Voir fichier 09 en détail. En bref : `@SpringBootTest` charge tout le contexte (test d'intégration) ; `@WebMvcTest` charge la couche web (contrôleurs, filtres, `MockMvc`, pas les services/repositories → à mocker) ; `@DataJpaTest` charge JPA + DataSource (repositories, transactions annulées, remplace la datasource par une embedded par défaut — à surcharger pour Testcontainers/PostgreSQL réel). Ton projet privilégie `@SpringBootTest` + `MockMvc` + PostgreSQL réel pour tester toute la chaîne.

### Q36. Qu'est-ce qu'un fat JAR / comment Spring Boot package-t-il l'application ?
`spring-boot-maven-plugin` produit un **JAR exécutable** (fat/uber JAR) contenant les classes de l'application, les dépendances dans `BOOT-INF/lib`, et un launcher (`JarLauncher`) avec un `MANIFEST.MF` (`Main-Class`, `Start-Class`). `java -jar app.jar` démarre l'app. Alternative : WAR classique déployé dans un Tomcat externe (`spring-boot-starter-tomcat` en `provided`, `SpringBootServletInitializer`). Aujourd'hui : conteneur Docker/OCI, image native GraalVM possible (Spring AOT + Native).

### Q37. Qu'est-ce que Spring AOT et les images natives (GraalVM) ? Avantages/inconvénients ?
Spring AOT (Ahead-Of-Time) transforme le contexte au build pour générer du code et des métadonnées (réflexion, proxies, ressources) permettant de compiler une **image native** avec GraalVM.
- Avantages : démarrage très rapide (dizaines de ms), empreinte mémoire faible, idéal serverless/scale-to-zero.
- Inconvénients : build plus long, limites de compatibilité (réflexion dynamique, certaines libs), débogage plus complexe, pas de dynamic classloading, profil d'usage différent. Spring Boot 3/4 supporte bien le native pour les apps courantes, mais ce n'est pas le défaut.

### Q38. Comment déboguer un problème de démarrage Spring Boot ?
1. Lire la **première** cause (souvent en bas de la pile ou dans `Caused by`), pas seulement la dernière ligne.
2. Vérifier profil actif, fichier de config, variables d'env, ports occupés (`Port 8080 was already in use`), base inaccessible (timeout, mauvais mot de passe), migration Flyway (checksum mismatch, table manquante), validation Hibernate (`Schema-validation: missing table/column`).
3. `--debug` pour le rapport des conditions d'auto-configuration ; Actuator `/conditions` si l'app démarre.
4. Erreurs fréquentes : `NoSuchBeanDefinitionException` (scan/condition), `BeanCreationException` (propriété manquante, validation config), `UnsatisfiedDependencyException`, `NoUniqueBeanDefinitionException` (utiliser `@Primary`/`@Qualifier`), `CircularDependsOnException`, `LazyInitializationException` (runtime), `FlywayValidateException`.
5. Vérifier les logs de démarrage et `FailureAnalyzer` (Spring Boot produit un message lisible pour beaucoup d'erreurs).

### Q39. Quelles sont les bonnes pratiques Spring Boot en production ?
- Configuration externalisée et validée au démarrage ; pas de secret dans le repo.
- `ddl-auto=validate` (ou `none`) + Flyway/Liquibase ; jamais `update`/`create` en prod.
- `open-in-view=false` ; requêtes et chargements lazy maîtrisés.
- Actuator limité et sécurisé ; health probes (liveness/readiness) pour Kubernetes.
- Logs structurés avec corrélation (MDC), pas de données sensibles, niveaux adaptés.
- Gestion globale des erreurs sans fuite technique ; codes HTTP corrects.
- Tests automatisés + CI ; analyse de vulnérabilités des dépendances ; images Docker non-root, minimales, multi-stage.
- Graceful shutdown ; timeouts (HTTP client, DB, pool) ; résilience (retry/circuit breaker) si dépendances externes.
- Observabilité : métriques, traces, profiling ; alerting sur les signaux dorés.
- Limiter la surface : Swagger désactivé en prod, endpoints inutiles fermés, CORS restreint.
- Documenter les décisions (ADR) et garder des versions cohérentes via le BOM.

### Q40. Questions « ouvertes » fréquentes
- **Que se passe-t-il si deux beans implémentent la même interface ?** `NoUniqueBeanDefinitionException` à l'injection par type ; résoudre par `@Primary`, `@Qualifier`, ou injecter `List<T>`/`Map<String,T>`.
- **Peut-on avoir plusieurs `ApplicationContext` ?** Oui (parent/enfant), mais rare en Boot ; les tests et contextes hiérarchiques existent.
- **Différence entre `@Component` et `@Bean` ?** Scan vs déclaration explicite (voir Q26).
- **Spring Boot est-il réactif ?** Non par défaut : MVC est bloquant (thread par requête, ou virtual threads). WebFlux est le stack réactif (Netty, Reactor, backpressure), à choisir si I/O concurrentes massives ou streaming ; sinon MVC + virtual threads est plus simple.
- **Comment tester un `@ConfigurationProperties` ?** Test unitaire de binding avec `ApplicationContextRunner` ou test Spring Boot avec `@EnableConfigurationProperties`, plus validation.
- **Comment gérer plusieurs environnements sans multiplier les fichiers ?** Valeurs par défaut dans `application.properties`, surcharges par profil/env, variables d'environnement pour secrets et infra, Config Server/Vault pour centralisation.
- **Qu'est-ce que le « Spring Boot magic » ?** L'auto-configuration + les starters + les propriétés : peu de code, mais il faut savoir le diagnostiquer (`--debug`, conditions, Actuator).
