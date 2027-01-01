# 09 — Tests, qualité, DevOps & observabilité

> Un développeur senior est jugé sur sa capacité à **livrer en confiance** : tests, CI/CD, déploiement, exploitation, diagnostic d'incident.
> Les recruteurs aiment les questions concrètes : « Comment testez-vous ? », « Comment déployez-vous sans downtime ? », « Comment debuggez-vous en prod ? ».

---

## 1. Tests Java / Spring

### Q1. Explique la pyramide des tests (et ses variantes).
- **Pyramide classique** : beaucoup de **tests unitaires** (rapides, isolés, sans Spring), moins de **tests d'intégration** (couche + DB/HTTP), encore moins de **tests end-to-end** (parcours complet, UI/API réelle). Avantages : rapidité, feedback précis, coût faible.
- **Trophée** : accent sur l'intégration (slices) et les tests de composants, peu de e2e ; **Ruche (honeycomb)** pour les systèmes à beaucoup de logique d'intégration.
- **Testing diamond** : intégration > unitaire pour les systèmes événementiels.
- En microservices : tests unitaires, tests de **composants** (service + DB/broker via Testcontainers), **tests de contrat** (Pact/Spring Cloud Contract), peu d'e2e cross-services (fragiles, lents), tests de bout en bout réservés aux parcours critiques, tests exploratoires/chaos/performance.
- Ton projet : 68 tests dont majoritairement des tests d'intégration `@SpringBootTest` + `MockMvc` sur PostgreSQL réel (dédié `demo_rest_api_test`) + tests unitaires ciblés `PageUtils` ; pas de mock des services. Assumer ce choix : la valeur est dans les scénarios réels (filtres, sécurité, transactions, contraintes DB) ; discuter du temps d'exécution et de l'alternative Testcontainers.

### Q2. Quelles annotations de test Spring Boot connaître ? (et leurs pièges)
| Annotation | Contexte chargé | Usage |
|---|---|---|
| `@SpringBootTest` | Contexte complet (tous les beans) | Tests d'intégration ; options `webEnvironment = MOCK` (défaut, `MockMvc`), `RANDOM_PORT`/`DEFINED_PORT` (vrai serveur, `TestRestTemplate`/`WebTestClient`), `NONE` |
| `@WebMvcTest(MonController.class)` | Couche MVC + filtres + advice + sécurité si configurée ; **pas** les services/repos | Tests contrôleur avec `MockMvc` ; mocker les dépendances (`@MockitoBean`) |
| `@DataJpaTest` | JPA, repositories, DataSource ; transactions annulées ; remplace la DataSource par une DB embarquée (H2) par défaut | Tests repositories/requêtes ; ⚠️ surcharger avec `@AutoConfigureTestDatabase(replace = NONE)` + Testcontainers/PostgreSQL réel sinon comportements différents |
| `@WebFluxTest` | Couche WebFlux, `WebTestClient` | Contrôleurs réactifs |
| `@RestClientTest` | Client REST + `MockRestServiceServer` | Tester un client HTTP sans serveur |
| `@JsonTest` | Jackson/JSON | Sérialisation/désérialisation |
| `@JdbcTest`, `@DataMongoTest`, `@DataRedisTest`, `@DataElasticsearchTest` | Slice data spécifique | — |
| `@SpringBootTest` + `@AutoConfigureMockMvc` | Complet + MockMvc | Ton `AbstractIntegrationTest` |
| `@Testcontainers` + `@Container` | Docker | Dépendances réelles (PostgreSQL, Kafka, Redis) |
| `@ActiveProfiles("test")` | Profil | Config de test |
| `@TestPropertySource`, `@DynamicPropertySource` | Propriétés | Surcharger URL/port dynamique (Testcontainers) |
| `@DirtiesContext` | Recrée le contexte | À éviter (lent) ; préférer isoler les tests |
| `@Transactional` (test) | Transaction annulée après chaque test | ⚠️ voir Q5 pièges |
| `@Sql` | Scripts SQL avant/après | Jeux de données |
| `@WithMockUser`, `@WithUserDetails` | Sécurité simulée | Tests protégés (spring-security-test) |
| `@MockitoBean`, `@MockitoSpyBean` | Remplace des beans dans le contexte | Remplace `@MockBean`/`@SpyBean` (dépréciés depuis Boot 3.4) |
| `@Nested`, `@ParameterizedTest`, `@DisplayName` | JUnit 5 | Organisation/lisibilité |

Pièges :
- `@WebMvcTest` ne charge pas les services → `@MockitoBean` sinon échec au démarrage ; il ne charge pas `@Configuration` complète (sécurité custom à importer via `@Import(SecurityConfig.class)` et dépendances mockées) ; les filtres `@Component` peuvent être chargés ou non selon les filtres de slice.
- `@DataJpaTest` remplace ta DB par H2 si aucune config → attention aux spécificités PostgreSQL (JSONB, `TIMESTAMPTZ`, index, `Specification`, `ON CONFLICT`, types) → appliquer `@AutoConfigureTestDatabase(replace = NONE)` + Testcontainers/PostgreSQL local (ton projet utilise PostgreSQL réel en profil test).
- `@SpringBootTest` avec `RANDOM_PORT` : requêtes HTTP réelles dans un **autre thread** → `@Transactional` de test ne voit pas les données insérées par le test (non commitées) ; `MockMvc` reste dans le même thread → voit les données non commitées.
- Plus de contexte distinct = plus de temps ; réutiliser les configurations de contexte (`@DirtiesContext` rare) ; `@TestConfiguration` pour des beans de test.

### Q3. JUnit 5 : annotations et fonctionnalités essentielles.
- `@Test`, `@BeforeEach`/`@AfterEach`, `@BeforeAll`/`@AfterAll` (static), `@Disabled`, `@DisplayName`, `@Tag` (filtrage slow/integration), `@Nested`, `@ParameterizedTest` (`@ValueSource`, `@CsvSource`, `@MethodSource`, `@EnumSource`, `@NullSource`, `@NullAndEmptySource`), `@RepeatedTest`, `@TestFactory` (tests dynamiques), `@Timeout`, `@TempDir`.
- Assertions : JUnit (`assertEquals`, `assertThrows`, `assertAll`, `assertThat` via Hamcrest) ; **AssertJ** (`assertThat(article).isNotNull().extracting(ArticleResponse::libelle).isEqualTo("...")`, `assertThatThrownBy`, `assertThatThrownBy(...).isInstanceOf(...).hasMessageContaining(...)`, `assertThat(statut).isEqualTo(HttpStatus.CREATED)` — plus lisible).
- Extensions : `@ExtendWith`, `TestInstance.Lifecycle.PER_CLASS`, `@RegisterExtension` (ex. `MockitoExtension`, `SpringExtension` implicite via Boot).
- Bonnes pratiques : un test = un comportement, nom explicite (`creer_article_retourne_201_et_location`), pas de logique conditionnelle dans les tests, pas de dépendance à l'ordre, pas de temps réel (`Clock`, Awaitility pour l'asynchrone), pas de `Thread.sleep`, données de test explicites (builders/fixtures), nettoyage.

### Q4. Mockito : bonnes pratiques, pièges.
- Création : `@ExtendWith(MockitoExtension.class)` + `@Mock`, `@Spy`, `@InjectMocks` ; `Mockito.mock(...)`, `mock(Class, withSettings())`.
- Stubs : `when(mock.method(args)).thenReturn(...)`, `thenThrow`, `thenAnswer`, `doThrow(...).when(spy).method()`, `lenient()`, `given` (BDD), `any()`, `eq()`, `argThat`, `ArgumentMatchers` (⚠️ mélanger matchers et valeurs brutes = erreur).
- Vérifications : `verify(mock).method(...)`, `never()`, `times(2)`, `atLeastOnce()`, `verifyNoInteractions`, `verifyNoMoreInteractions`, `InOrder`.
- ArgumentCaptor : `verify(mock).save(captor.capture()); assertEquals(..., captor.getValue())`.
- Pièges : mocker une classe finale/record/static (nécessite inline mock maker / Mockito core supporte final récemment ; préférer injection de dépendances) ; mocker des types qu'on ne possède pas (préférer une interface/adaptateur) ; sur-mocker (test fragile qui vérifie l'implémentation, pas le comportement) ; mocker les entités/DTO (utiliser de vraies valeurs) ; `@InjectMocks` avec constructor injection ; ne pas mocker les services dans un test d'intégration (ton projet ne le fait pas) ; stubs inutilisés (`UnnecessaryStubbingException`).
- Tester du code avec `Clock`/`UUID`/`Random` : injecter des fournisseurs pour rendre déterministe.

### Q5. Pièges des tests `@Transactional` et des tests d'intégration.
1. **Rollback systématique** : chaque test est annulé à la fin (par défaut) → pas de pollution entre tests, mais :
   - Les données ne sont **pas visibles** d'un autre thread (serveur `RANDOM_PORT`, appels HTTP réels, `@Async`) → le test peut échouer de façon incompréhensible (404 au lieu de 200) ou ne pas tester ce qu'il croit.
   - Les contraintes différées / flush ne se produisent pas comme en prod : un test peut passer alors qu'en prod le flush/commit échoue (ex. `DataIntegrityViolationException` à la fin de transaction non déclenchée sans `flush()`/`entityManager.flush()` ou `saveAndFlush`).
   - Le cache de 1er niveau partage les entités entre les étapes → comportement parfois différent.
   - `@Modifying`/bulk updates + contexte de persistance → incohérences (clear).
2. **Données de seed** : si le seed tourne une fois au démarrage, les tests voient ces données ; écrire des tests indépendants des données existantes (créer leurs propres données, utiliser des identifiants uniques, ne pas compter « tous les articles » sans filtrer) ; ton projet a une base dédiée + seed test et transactions annulées.
3. **Parallélisation** : JUnit peut exécuter des tests en parallèle → conflits sur la base partagée (transactions séparées), sur les fichiers (`target/test-uploads`), sur les ports ; désactiver ou isoler (schémas/tenants par test, Testcontainers par classe) ; ton projet reste séquentiel.
4. **Fichiers/IO** : nettoyer `target/test-uploads`, utiliser `@TempDir`, ne pas dépendre du répertoire courant.
5. **Contexte Spring** : `@DirtiesContext` ralentit ; préférer des beans reset ou des transactions ; attention aux singletons avec état modifié par un test.
6. **MockMvc + sécurité** : appliquer les filtres de sécurité (`@AutoConfigureMockMvc` + `springSecurityFilterChain`), utiliser `@WithMockUser`/JWT réel ; `MockMvc` ne teste pas le serveur Tomcat réel (threads, timeouts, filtres de conteneur) → quelques tests `RANDOM_PORT`/RestAssured en complément.
7. **Tests de repositories** : `@DataJpaTest` + H2 ≠ PostgreSQL → utiliser Testcontainers PostgreSQL ou la base de test réelle ; attention aux requêtes natives/spécificités.
8. **Flaky tests** : causes = temps (`sleep`, timezone, dates), aléatoire, ordre, concurrence, réseau, données partagées, horloge → corriger la cause, jamais `@Ignore`/retry silencieux.

### Q6. Testcontainers : principe, configuration, bonnes pratiques.
- Lance de vrais services dans des conteneurs Docker pendant les tests (PostgreSQL, MySQL, Kafka, RabbitMQ, Redis, Keycloak, WireMock) via `@Testcontainers` + `@Container`, ou `@ServiceConnection` (Spring Boot 3.1+) pour auto-configurer la connexion (remplace `@DynamicPropertySource` pour les cas supportés).
- Exemple :
```java
@SpringBootTest
@Testcontainers
class ArticleIntegrationTest {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");
    // datasource auto-configurée vers le conteneur
}
```
- Avantages : vrais SGBD/brokers (fidélité), pas d'installation locale, parité dev/CI, images épinglées.
- Bonnes pratiques : conteneurs `static` (réutilisés entre tests de la classe, cycle de vie JVM ou `@Container` avec `reuse`), `WITH_REUSE` (ryuk/cleanup), attendre les ports/health (`Wait.for...`), limiter le nombre de conteneurs (lenteur), épingler les versions d'image, compatibilité CI (Docker-in-Docker, Testcontainers Cloud), `@DynamicPropertySource` (si pas `@ServiceConnection`), nettoyage des données entre tests (scripts) ; en local sans Docker, prévoir une base de test locale (ton projet actuel) ou désactiver ces tests par tag.
- Pièges : Docker non disponible en CI (circulaire), temps de démarrage, images volumineuses, conflits de ports, mémoire, conteneurs non arrêtés (orphelins), `@DataJpaTest` qui remplace la datasource (replace=NONE nécessaire).

### Q7. TDD, BDD, coverage, mutation testing : que dire en entretien ?
- **TDD** : Red → Green → Refactor : écrire d'abord un test qui échoue, coder le minimum pour le faire passer, refactoriser. Bénéfices : conception émergente, tests comme spécification, confiance, régression. Difficultés : apprentissage, tests d'intégration/legacy, rythme ; en pratique on fait du TDD sur la logique métier critique et du test-after raisonné ailleurs.
- **BDD** : spécification par le comportement (Given/When/Then), outils Cucumber/JBehave, langage métier ; utile pour collaborer avec le métier mais peut devenir coûteux (step definitions, tests fragiles) si mal utilisé ; en Java, les noms de tests + AssertJ suffisent souvent.
- **Couverture** : JaCoCo (`mvn test jacoco:report`), mesurer lignes/branches ; **piège** : 100 % de couverture ≠ pas de bugs ; la couverture est un indicateur, pas un objectif ; définir des seuils ciblés sur le code critique ; ne pas écrire des tests sans assertions pour gonfler le score.
- **Mutation testing** (PIT/Pitest) : modifie le code (mutants) et vérifie que les tests échouent → mesure la qualité réelle des assertions (lente, à cibler sur le domaine critique).
- **Tests de propriétés** (jqwik) pour les invariants ; **approval/golden tests** pour les sorties complexes ; **fuzzing** pour les parseurs.

### Q8. Comment tester la sécurité et les performances ?
- Sécurité : tests d'accès par rôle (403/401), `@WithMockUser`/JWT mocké, tests de validation (mass assignment, injection), tests d'IDOR (accès à la ressource d'un autre), tests CORS, CSRF si cookies ; **SAST** (SonarQube, Semgrep, CodeQL), **DAST** (OWASP ZAP), **SCA** (dépendances), secrets scanning (Gitleaks) ; pentest externe pour les apps critiques ; **threat modeling** en amont.
- Performance : **tests de charge** (Gatling, k6, JMeter) : scénarios réalistes, montée en charge, paliers, mesure p95/p99, taux d'erreur, saturation CPU/mémoire/DB/pool ; **tests de soak** (longue durée, fuites), **spike** (pic soudain), **stress** (au-delà de la capacité) ; profiler pendant les tests (JFR, async-profiler) ; budget de performance en CI ; ne pas optimiser sans mesurer.
- Outils de profiling : JFR (Flight Recorder), async-profiler, VisualVM, JProfiler, YourKit ; flame graphs ; `EXPLAIN ANALYZE` pour SQL.

---

## 2. Build, qualité et CI/CD

### Q9. Maven : cycle de vie, phases, scopes, plugins, multi-modules.
- Cycle de vie par défaut : `validate` → `compile` → `test` → `package` → `verify` → `install` → `deploy` ; autres cycles `clean`, `site` ; une phase exécute les précédentes ; `mvn clean package` = nettoyer + compiler + tester + packager.
- **Scopes** : `compile` (défaut, transitif), `provided` (compil seulement, fourni par le conteneur — ex. servlet API, Lombok), `runtime` (pas compil, présent à l'exécution — pilote JDBC), `test` (tests uniquement, non transitif), `system` (à éviter), `import` (BOM dans `<dependencyManagement>`).
- **BOM** : `<dependencyManagement>` importe un ensemble de versions cohérentes (Spring Boot parent/BOM) ; ne pas fixer les versions gérées ; `dependency:tree` pour diagnostiquer conflits ; `dependency:analyze` ; exclusions ; `optional=true` (non transitif).
- Plugins : `spring-boot-maven-plugin` (repackage fat JAR, `spring-boot:run`), `maven-compiler-plugin` (release Java, annotation processors Lombok), `maven-surefire-plugin` (tests unitaires), `failsafe` (tests d'intégration `*IT`), `jacoco-maven-plugin`, `maven-enforcer-plugin` (versions Java/Maven, convergence des dépendances), `versions-maven-plugin`, `owasp dependency-check`.
- **Wrapper** (`mvnw`, `.mvn/wrapper`) : version Maven figée dans le dépôt → builds reproductibles (ton projet : 3.10.3).
- Multi-modules : parent POM (versions/plugins/dependencyManagement) + modules (lib, app, api) → réacteur Maven ; éviter les cycles entre modules ; `-pl module -am` pour cibler.
- Gradle : DSL Groovy/Kotlin, builds incrémentaux, cache, configuration cache, plus rapide sur gros builds, plus flexible ; Maven plus standardisé/verbeux ; les deux se valent, suivre le standard de l'équipe.
- Bonnes pratiques : builds reproductibles (versions verrouillées, wrapper), pas de SNAPSHOT en prod/dépendances, scans CVE, publication dans un repo d'artefacts (Nexus/Artifactory), profils Maven pour env (ou plutôt config à l'exécution via env vars).

### Q10. Qu'est-ce qu'un pipeline CI/CD ? Quelles étapes ? Quels outils ?
- **CI (intégration continue)** : à chaque push/PR → build + tests + analyse qualité/sécurité → feedback rapide, branche protégée, revue de code obligatoire. Outils : GitHub Actions, GitLab CI, Jenkins, Azure DevOps, CircleCI, Bitbucket Pipelines.
- **CD** : livraison continue (artefact prêt à déployer à chaque build vert) / déploiement continu (automatique jusqu'en prod) ; environnements dev → staging → prod, approbations, feature flags, déploiement progressif, rollback.
- Étapes typiques :
  1. Checkout + cache dépendances ;
  2. Compilation + tests unitaires (rapides, échec précoce) ;
  3. Analyse statique (SonarQube : bugs, code smells, vulnérabilités, couverture, quality gate) ;
  4. Scan dépendances (SCA) + secrets + licences ;
  5. Build de l'artefact (JAR/image Docker) + scan image (Trivy/Grype) + signature (cosign) + SBOM ;
  6. Tests d'intégration (Testcontainers) ;
  7. Publication (registry/Nexus) avec tag immuable (semver + commit SHA) ;
  8. Déploiement staging (Helm/ArgoCD/K8s), smoke tests, tests de contrat/e2e ;
  9. Promotion en prod (manuel ou automatique), canary/blue-green, surveillance, rollback automatique sur SLO.
- **Sécurité pipeline (DevSecOps)** : secrets dans le gestionnaire du CI (jamais en clair), permissions minimales des runners, dépendances épinglées (actions par SHA), approbations, séparation des rôles, audit des déploiements, artefacts signés et vérifiés, environnement de build isolé (SLSA).
- **GitOps** (ArgoCD/Flux) : l'état désiré de l'infrastructure dans Git, le cluster se synchronise ; audit/traçabilité ; rollback par revert Git ; à distinguer du pipeline qui construit l'image.
- **DORA metrics** : deployment frequency, lead time for changes, change failure rate, mean time to restore (MTTR) → indicateurs de performance DevOps.

### Q11. Git : workflow, commandes, pièges.
- Modèles : **GitFlow** (main/develop/feature/release/hotfix — lourd, adapté aux releases planifiées), **GitHub Flow** (main + branches courtes + PR + déploiement continu), **trunk-based development** (branches courtes/feature flags, commits fréquents sur main, le plus recommandé en CI/CD). Choisir selon le contexte ; les branches de feature doivent vivre peu.
- Commandes essentielles : `status`, `add`, `commit`, `log --oneline --graph`, `diff`, `branch`, `checkout`/`switch`, `merge`, `rebase` (réécrit l'historique, ne pas rebaser une branche partagée), `cherry-pick`, `stash`, `tag`, `fetch` vs `pull` (fetch + merge/rebase), `reset --soft/--mixed/--hard` (local, destructif), `revert` (annule par un nouveau commit, sûr sur branche partagée), `reflog` (récupération), `bisect` (trouver un commit fautif), `blame`, `clean`.
- PR/MR : petite, ciblée, description (quoi/pourquoi/comment tester), tests, revue, CI verte, pas de secrets, pas de fichiers générés, commits propres (squash ou pas selon convention).
- Pièges : commit de `.env`/secrets (rotation immédiate, purge avec `filter-repo`/BFG), `force push` sur main, gros fichiers dans Git (Git LFS), conflits mal résolus, merge commits inutiles, ne pas mettre de secrets dans les messages de commit non plus.

### Q12. Comment déployer sans interruption de service (zero-downtime) ?
- Application **stateless** (sessions externalisées/JWT), plusieurs instances derrière un load balancer, **readiness/liveness** correctes, **graceful shutdown** (`server.shutdown=graceful`, attendre la fin des requêtes, SIGTERM), `preStop` hook K8s pour laisser le temps au load balancer de retirer le pod.
- **Rolling update** (K8s Deployment `maxSurge`/`maxUnavailable`, `minReadySeconds`, readiness) : remplacement progressif des pods.
- **Blue-green** : deux environnements complets, bascule du trafic après validation, rollback instantané par bascule inverse ; coût doublé.
- **Canary** : routage d'un petit pourcentage du trafic vers la nouvelle version, analyse métriques/erreurs, augmentation progressive, rollback automatique (Argo Rollouts/Flagger).
- **Feature flags** : découpler déploiement et activation fonctionnelle (LaunchDarkly, Unleash, propriétés), A/B, kill switch ; piège : dette des flags à nettoyer.
- **Migrations de base sans downtime** : expand/contract (ajouter colonne nullable → backfill par lots → double écriture/lecture → bascule → suppression ancienne colonne) ; éviter les verrous longs (index `CONCURRENTLY`, `NOT NULL` via `CHECK` `NOT VALID` puis validation) ; compatibilité N et N+1 de l'app avec le schéma ; migrations séparées du code (Flyway au démarrage ou job dédié — attention aux déploiements multi-instances où plusieurs pods lancent Flyway simultanément → verrou Flyway gère, mais mieux vaut un job de migration unique ou `flyway.lock-retry-count` configuré).
- Pièges : nouveaux champs obligatoires sans défaut qui cassent les anciennes instances, sérialisation JSON rétrocompatible, caches invalidés, sessions perdues, rollback applicatif impossible si migration destructive déjà appliquée (d'où expand/contract).

---

## 3. Docker & Kubernetes (questions fréquentes)

### Q13. Docker : image vs conteneur, comment écrire un bon Dockerfile Spring Boot ?
- **Image** : modèle immuable en couches (lecture seule) ; **conteneur** : instance exécutable avec couche d'écriture éphémère, processus isolé (namespaces/cgroups) partageant le noyau (≠ VM qui a son propre OS invité). Registry (Docker Hub, GHCR, ECR, Harbor), volumes (persistance), réseaux (bridge, host, overlay), Compose (orchestration locale).
- Dockerfile Spring Boot :
```dockerfile
# étape build : cache des dépendances Maven
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
RUN ./mvnw -B dependency:go-offline
COPY src src
RUN ./mvnw -B -DskipTests package

# étape runtime minimale
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/target/app.jar app.jar
USER app
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport"
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
```
- Bonnes pratiques : multi-stage (pas de Maven/JDK dans l'image finale), image de base épinglée par digest, JRE minimale (distroless/alpine) ou layered JAR (`spring-boot-maven-plugin` layers + `-Djarmode=tools/layered` pour exploiter le cache Docker), utilisateur non root, pas de secrets dans l'image (ni en `ARG`/`ENV`), `.dockerignore` (target, .git, .env, uploads), labels OCI, healthcheck/probes, gestion mémoire JVM via `MaxRAMPercentage`, scan CVE, signature.
- Pièges : `COPY . .` avant `dependency:go-offline` (invalide le cache à chaque changement de code), image lourde (JDK, docs), root par défaut, `latest`, fuseau horaire, `localhost` dans le conteneur ≠ hôte (utiliser le nom du service Compose), volumes pour `uploads/`.

### Q14. Kubernetes : objets essentiels et pièges pour Spring Boot.
- Objets : Pod (plus petite unité), Deployment (gère les ReplicaSets, rolling update/rollback), Service (ClusterIP/NodePort/LoadBalancer, DNS interne), Ingress / Gateway API (L7, TLS), ConfigMap, Secret, Namespace, ServiceAccount, Role/RoleBinding, NetworkPolicy, HPA (autoscaling), PDB, Job/CronJob, StatefulSet (bases), PV/PVC.
- Pour Spring Boot : `Actuator` probes (`management.endpoint.health.probes.enabled=true`, `liveness` sans dépendances externes, `readiness` avec DB/broker si nécessaire), `terminationGracePeriodSeconds` + `server.shutdown=graceful`, resources `requests`/`limits` cohérentes avec `MaxRAMPercentage` (OOMKilled sinon), `replicas` ≥ 2 + PDB, ConfigMap/Secret montés en variables/fichiers, logs sur stdout, pas de stockage local (ou PVC/S3), migrations Flyway (job ou init) attention au multi-pods.
- Pièges : liveness qui appelle `/actuator/health` complet (DB down → tous les pods redémarrent en boucle = panne totale !), readiness qui ne vérifie pas les dépendances → trafic envoyé trop tôt, `limits` mémoire trop basses → OOMKilled, CPU limit trop bas → throttling, secrets base64 (pas chiffrés) dans Git, absence de NetworkPolicy, pods non stateless (sessions locales, fichiers), `latest` tags, absence de `preStop`/graceful.
- **Helm** : gestionnaire de packages K8s (charts, templates Go, values par env, releases, rollback) ; alternatives Kustomize (overlays sans templating), ArgoCD/Flux (GitOps).
- **Service mesh** (Istio, Linkerd) : sidecar proxy (Envoy) pour mTLS, retry/timeout/circuit breaking, observabilité, traffic shifting (canary) sans code ; coût : complexité, latence, ressources ; à réserver aux organisations matures.

---

## 4. Observabilité et debug en production

### Q15. Comment débugger un incident en production ? (méthode structurée)
1. **Qualifier l'impact** : utilisateurs/services touchés, début, gravité, erreurs visibles (logs/alertes/dashboards), corrélation avec un déploiement/config/dépendance.
2. **Stabiliser d'abord** (mitiger) : rollback, feature flag off, scale up, failover, désactivation d'une fonctionnalité, communiquer (status page).
3. **Collecter les faits** : logs corrélés (traceId/requestId), métriques (latence, erreurs, saturation, JVM GC, pool DB, Kafka lag), traces distribuées (span en erreur), état des dépendances (DB, broker, downstream), changements récents (deploy, config, certificats, secrets).
4. **Hypothèses** : classer par probabilité ; vérifier une à la fois sans casser l'état (thread dump, heap dump, requêtes `pg_stat_activity`, `EXPLAIN`).
5. **Corriger** et vérifier le rétablissement (métriques, logs).
6. **Post-mortem sans blâme** : chronologie, cause racine (5 pourquoi/ishikawa), ce qui a bien marché, actions correctives avec responsables/échéances, tests/alertes ajoutés, runbook mis à jour, partage.

Outils/commandes utiles :
- **Threads bloqués / CPU 100 %** : `jstack <pid>` / `jcmd <pid> Thread.print` (ou `kill -3`), `top -H -p <pid>` + conversion hex pour identifier le thread ; plusieurs prises si nécessaire ; Actuator `threaddump` (sécurisé).
- **Mémoire / fuite** : `jcmd GC.heap_info`, `jmap -histo`, heap dump (`jcmd GC.heap_dump`), analyse Eclipse MAT (dominateur, fuites), GC logs (`-Xlog:gc*`), métriques JVM.
- **DB lente** : `pg_stat_activity` (requêtes actives, attentes de verrous), `pg_stat_statements`, `EXPLAIN (ANALYZE, BUFFERS)`, logs slow query (`log_min_duration_statement`), pool Hikari métriques.
- **Erreur 401/403 aléatoire** : horloge/skew JWT, expiration, clé tournée, token tronqué, cache d'utilisateur, multi-instances avec secrets différents, headers perdus par un proxy.
- **CORS** : erreur navigateur seulement, préflight OPTIONS bloqué, origine non listée, headers non exposés, credentials/`*` incompatible.
- **Flyway** : checksum mismatch (fichier modifié après application), migration verrouillée/échouée (`flyway_schema_history`), `baseline` mal configuré ; ne jamais éditer une migration appliquée → nouvelle migration ou `repair` en dernier recours.
- **LazyInitializationException** : voir fichier 03 Q9.
- **StackOverflowError JSON** : relation bidirectionnelle sans `@JsonIgnore`/DTO (ton projet expose des DTO, donc pas de cycle).
- **Transaction non annulée** : auto-invocation, exception checked, catch sans rethrow, `noRollbackFor`.
- **Kafka lag** : consumer lent/planté, `max.poll.interval.ms`, rebalance, partitions insuffisantes, pic de trafic, augmentation de `concurrency`.

### Q16. SLI, SLO, SLA : définitions et exemples.
- **SLI (Service Level Indicator)** : mesure réelle de qualité (ex. % de requêtes HTTP 2xx/3xx, latence p95 < 300 ms, fraîcheur des données < 5 s).
- **SLO (Service Level Objective)** : cible interne (ex. 99,9 % de disponibilité sur 30 jours glissants) ; le **budget d'erreur** = 1 − SLO (43,2 min/mois pour 99,9 %) permet d'arbitrer fiabilité vs nouvelles fonctionnalités ; alertes sur la vitesse de consommation du budget (burn rate multi-fenêtre).
- **SLA (Service Level Agreement)** : contrat avec le client (pénalités) ; l'équipe doit viser un SLO **plus strict** que le SLA.
- **Error budget policy** : si épuisé, geler les déploiements risqués et prioriser la fiabilité.
- Bonnes pratiques : SLO par parcours utilisateur (pas par composant), peu d'indicateurs, mesurés côté utilisateur (edge/synthetic), revus régulièrement.

### Q17. Observabilité : logs, métriques, traces — bonnes pratiques et pièges.
- **Logs** : structurés JSON en prod (champs ts, level, logger, message, traceId, requestId, userId, event), pas de concaténation, pas de PII/secrets/tokens, levels cohérents (ERROR = actionnable, WARN = anormal gérable, INFO = événements clés, DEBUG = diagnostic local), corrélation MDC, rétention/coût, agrégation (Loki/ELK/OpenSearch), logs applicatifs vs logs d'audit (séparés, immuables, traçables).
- **Métriques** : nommage et labels maîtrisés (⚠️ cardinalité explose avec userId/URI brute → utiliser des templates `/{id}`), types corrects (compteur monotone, jauge, histogramme pour latence avec buckets adaptés), RED/USE, dashboards par service et par dépendance, alertes sur symptômes/SLO, métriques métier (commandes/min, taux d'échec paiement, inscriptions) en plus des métriques techniques.
- **Traces** : échantillonnage (100 % en dev, 1–10 % en prod + tail-based sur erreurs/lenteurs), attributs typés et bornés (pas de payloads sensibles), propagation de contexte (W3C `traceparent`), lien logs↔traces via traceId/spanId, coût du stockage.
- **Pièges** : instrumentation manquante (threads custom, batchs), Timezones, horloges non synchronisées (NTP), métriques trompeuses (moyenne au lieu de p95/p99), alertes sur causes (CPU) plutôt que symptômes (latence/erreurs), dashboards inutilisés, logs de trop (volumétrie/coût) ou trop peu (pas de contexte), fuite de secrets dans les logs/traces.

### Q18. Sécurité de la chaîne CI/CD et de la prod : que vérifier en tant qu'auditeur technique ?
- Accès : MFA, moindre privilège, revue périodique des accès, séparation des environnements/comptes, pas de secrets dans le code/CI logs, rotation.
- Code : revue obligatoire, analyse statique/dépendances/secrets, politique de branches, commits signés (optionnel).
- Artefacts : images signées, registres privés, scan CVE bloquant selon critère, SBOM, provenance (SLSA).
- Déploiement : pipelines versionnés (code review), environnements protégés (approbations), pas de déploiement manuel non tracé, rollback testé, migrations revues.
- Runtime : K8s hardened (RBAC, network policies, Pod Security Standards, admission control), secrets externalisés, chiffrement, sauvegardes chiffrées et restaurables (test de restauration), logs d'audit centralisés, détection d'intrusion, patching.
- Réponse à incident : plan, contacts, astreinte, runbooks, communication, post-mortems, exercices (tabletop/chaos), RTO/RPO testés.

### Q19. Questions courtes DevOps/qualité (réponses attendues).
1. **Différence CI / CD / CD (delivery vs deployment) ?** Intégration continue = merge fréquent + vérifications auto ; livraison continue = toujours déployable (décision humaine possible) ; déploiement continu = automatique en prod.
2. **Pourquoi un build doit être reproductible ?** Même code + mêmes dépendances = même artefact ; versions verrouillées, wrapper, pas de SNAPSHOT, dépôts immuables, timestamps/ordering stables → confiance, audit, débogage.
3. **Que sont les DORA metrics ?** Fréquence de déploiement, délai de mise en production, taux d'échec des changements, temps de rétablissement.
4. **Blue-green vs canary ?** Bascule complète entre deux environnements vs exposition progressive d'un pourcentage avec analyse continue et rollback automatique.
5. **Qu'est-ce qu'un feature flag et ses risques ?** Activation/désactivation d'une fonctionnalité sans redéploiement ; risques : flags oubliés (dette), complexité de test (matrice), dépendance externe, sécurité (flags qui ouvrent des accès).
6. **Comment gérer les secrets en CI/CD ?** Gestionnaire de secrets du CI/plateforme (Vault, GitHub Secrets, AWS Secrets Manager), variables masquées, OIDC fédération (pas de clés cloud longue durée), rotation, accès minimal, audit.
7. **Test manuel vs automatisé : quand tester manuellement ?** Exploratoire, UX, accessibilité, cas visuels, validation produit ; les régressions doivent être automatisées.
8. **Que faire d'un test flaky ?** Le diagnostiquer et le corriger (cause : temps, ordre, données, concurrence) ; ne pas le relancer en boucle ni le supprimer sans raison ; le quarantiner temporairement avec ticket.
9. **Comment réduire le temps de la suite de tests ?** Paralléliser (isolation), slices plutôt que `@SpringBootTest` partout, réutiliser les contextes, Testcontainers réutilisés, tests unitaires pour la logique, CI avec cache Maven, sharding, supprimer tests redondants/lents.
10. **Pourquoi `show-sql=true` est-il dangereux en prod ?** Volume de logs, bruit, perf (formatage), fuite de données dans les logs, surtout avec `format_sql=true` et binders ; utiliser le logging ciblé en dev.
11. **Qu'est-ce qu'un smoke test ?** Vérification rapide après déploiement que les fonctions critiques répondent (health, login, endpoint clé) ; automatiser en post-déploiement.
12. **Comment gérer les dépendances vulnérables ?** Inventaire (SBOM, `dependency:tree`), scan continu (Dependabot/Renovate/Snyk/Trivy/OWASP DC), priorisation par exploitabilité/impact (CVSS + contexte), patch/mitigation, délai SLA de remédiation par criticité, suivi.
