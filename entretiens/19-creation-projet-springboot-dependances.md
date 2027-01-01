# 19 — Créer un projet Spring Boot & choisir ses dépendances

> Ce module est un **guide opérationnel, étape par étape**, pour créer un projet Spring Boot propre et choisir ses dépendances avec discernement.
> Il répond à deux questions d'entretien très fréquentes : **« Comment démarrez-vous un nouveau projet Spring Boot ? »** et **« À quoi sert chacune de vos dépendances ? »**.
> Réflexe attendu : **besoin → Initializr → BOM → starters officiels → dépendances justifiées par un usage → tests → sécurisation → CI/CD → documentation**.
> Toutes les dépendances citées sont présentées avec **rôle, mission, objectif/but, quand l'utiliser et pièges**.

---

## 1. La méthode en une page

| Principe | Ce que ça veut dire | Anti-pattern |
|---|---|---|
| **Partir du besoin** | Type d'application (API REST, réactive, batch, messagerie, SSR), base, auth, volumes, déploiement, équipe | Générer un projet « au cas où » avec 40 dépendances |
| **Initializr d'abord** | `start.spring.io` ou l'assistant IDE génère un socle cohérent (wrapper, parent Boot, structure, test de contexte) | Créer un `pom.xml` à la main avec des versions incompatibles |
| **Le BOM d'abord** | Le parent `spring-boot-starter-parent` fixe les versions testées ensemble ; on n'écrit **aucune version** pour une dépendance gérée | Surcharger une version gérée sans raison ou mélanger Boot 2/3/4 |
| **Starter officiel > accumulation de libs** | Un starter agrège des dépendances cohérentes (ex. `spring-boot-starter-webmvc`) | Empiler 15 dépendances unitaires redondantes |
| **Une dépendance = un besoin prouvé** | On sait expliquer son rôle, sa mission et son objectif ; on sait quel code l'utilise | Ajouter une lib « pour plus tard » ou pour le CV |
| **Sécurité, qualité, observabilité par défaut** | Validation, gestion d'erreurs, secrets hors dépôt, tests, Actuator limité, CI | Ajouter la sécurité et les tests à la fin |
| **Vérifier les transitives** | `dependency:tree`, `dependency:analyze`, `help:effective-pom`, exclusions | Découvrir un conflit Jackson 2/3 ou une CVE en production |

**Le flux de décision d'un nouveau projet :**
```text
Besoin métier + contraintes
  → type d'app et style (MVC vs WebFlux, monolithe modulaire vs microservices)
  → Spring Initializr (Maven/Gradle, Java, Boot stable, starters de base)
  → configuration externalisée + profils
  → structure par domaine + conventions
  → base + migrations (Flyway) + ddl-auto=validate + open-in-view=false
  → API (DTO, validation, erreurs RFC 9457, pagination/tri bornés)
  → sécurité (SecurityFilterChain, stateless, BCrypt, rôles/permissions)
  → tests (unitaires, slices, intégration sur vraie base/Testcontainers)
  → observabilité (Actuator minimal, logs corrélés, métriques/traces)
  → Docker + CI/CD + scans + Dependabot
  → README, docs, ADR
```

---

## 2. Créer un projet Spring Boot — étape par étape

### Étape 0 — Cadrer avant de générer

Avant de cliquer, réponds par écrit (même en 5 lignes) à :

1. **Quel type d'application ?** API REST classique (MVC), API réactive (WebFlux), application web rendue côté serveur, batch, traitement d'événements/messagerie, microservice ?
2. **Quelle persistance ?** Relationnelle (PostgreSQL/MySQL/Oracle), document (MongoDB), clé-valeur/cache (Redis), recherche (Elasticsearch), aucune ?
3. **Quelle sécurité ?** Session serveur, JWT maison, OAuth2/OIDC (Keycloak/Auth0/Entra ID), API interne, mTLS ?
4. **Quel déploiement ?** JAR sur VM, conteneur Docker, Kubernetes, serverless ? Monolithe modulaire ou plusieurs services ?
5. **Quelles contraintes ?** Version Java imposée, build Maven ou Gradle, équipe, maturité ops, budget, conformité (RGPD, etc.).

> **Choix par défaut raisonnable en 2026 pour une API REST métier :** Spring Boot 4.x stable, Java 25 (ou la LTS supportée par l'entreprise), **Maven**, `spring-boot-starter-webmvc`, `data-jpa`, `validation`, `security`, `actuator`, `flyway`, `postgresql`, `springdoc`, starters de test modulaires. C'est exactement le socle de `demo-rest-api`.

> **Piège d'entretien :** répondre « je prends Spring Boot 4, WebFlux et Kafka » sans savoir pourquoi. Dis plutôt : « Je prends MVC par défaut ; je passerais en WebFlux si le besoin est une forte concurrence I/O avec peu de threads, une API streaming/SSE, ou une gateway réactive — après mesure. »

### Étape 1 — Générer le projet avec Spring Initializr

#### Option A — Le site web (recommandé pour débuter)

1. Ouvre **https://start.spring.io**.
2. Renseigne :

| Champ | Valeur conseillée | Remarque |
|---|---|---|
| **Project** | Maven (ou Gradle selon la convention de l'équipe) | Maven = socle le plus répandu en entreprise |
| **Language** | Java | |
| **Spring Boot** | Dernière version **stable** (ex. 4.2.x) | Jamais `SNAPSHOT`/milestone en production |
| **Group** | `com.entreprise` (ex. `com.degrace`) | Convention inversée du domaine |
| **Artifact / Name** | nom du projet (`demo-rest-api`) | En kebab-case |
| **Description** | une phrase utile | Sert de base au README |
| **Package name** | `com.entreprise.projet` | Sans tiret |
| **Packaging** | **Jar** | Jar exécutable embarqué ; War seulement si contrainte de conteneur externe |
| **Java** | 25 (ou version imposée par l'entreprise) | Alignée avec le JDK d'exécution |
| **Dependencies** | voir ci-dessous | Minimum utile, on complète ensuite |

3. Clique **Generate** : tu obtiens un zip.
4. Décompresse-le dans un dossier propre, ouvre-le dans IntelliJ/VSCode.

**Dépendances à cocher au démarrage pour une API REST relationnelle :**

- `Spring Web` → **Spring MVC** (dans Boot 4 : `spring-boot-starter-webmvc`)
- `Spring Data JPA`
- `Validation`
- `Spring Security`
- `Actuator`
- `Flyway Migration` + `PostgreSQL Driver`
- `Springdoc OpenAPI` (souvent à ajouter à la main car hors BOM)
- `Lombok` (optionnel)
- Starters de test (générés d'office ou à ajouter : `webmvc-test`, `data-jpa-test`, `security-test`)

> **Ne coche pas** RabbitMQ, Kafka, Redis, WebFlux, Cloud Gateway, Batch, Quartz, etc. « au cas où » : chaque dépendance a un coût de configuration, de surface d'attaque, de maintenance et de compréhension.

#### Option B — En ligne de commande (reproductible, CI-friendly)

```powershell
# PowerShell — exemple API REST Spring Boot 4.2.0 / Java 25 / Maven
curl.exe -G https://start.spring.io/starter.zip `
  -d type=maven-project `
  -d language=java `
  -d bootVersion=4.2.0 `
  -d groupId=com.exemple `
  -d artifactId=mon-api `
  -d name=mon-api `
  -d description="API REST de demonstration" `
  -d packageName=com.exemple.monapi `
  -d packaging=jar `
  -d javaVersion=25 `
  -d dependencies=webmvc,data-jpa,validation,security,actuator,flyway,postgresql,lombok `
  -o mon-api.zip
Expand-Archive mon-api.zip -DestinationPath mon-api
```

> Les identifiants de dépendances (`webmvc`, `data-jpa`…) sont ceux du catalogue Initializr et peuvent évoluer avec les versions. Vérifie sur `start.spring.io` ou dans les release notes ; l'interface web reste la source la plus fiable.

#### Option C — Assistant de l'IDE

IntelliJ IDEA : *New Project → Spring Initializr* ; Eclipse STS : *New → Spring Starter Project* ; VS Code : extension *Spring Initializr Java Support*. Mêmes paramètres que ci-dessus.

### Étape 2 — Vérifier la structure générée

| Élément | Rôle | À vérifier |
|---|---|---|
| `pom.xml` | Parent `spring-boot-starter-parent`, dépendances, plugins | Version Boot stable, `java.version`, pas de versions sur les dépendances gérées |
| `.mvn/`, `mvnw`, `mvnw.cmd` | **Maven Wrapper** : version de Maven figée | Toujours commiter le wrapper ; l'utiliser (`./mvnw`, `.\mvnw.cmd`) |
| `src/main/java/.../Application.java` | Point d'entrée (`@SpringBootApplication`) + `main` | Package racine au-dessus de tous les composants |
| `src/main/resources/application.properties` (ou `.yml`) | Configuration par défaut | Externaliser tôt les valeurs sensibles |
| `src/test/java/.../ApplicationTests.java` | Test de chargement du contexte | Le garder vert ; le compléter par de vrais tests |
| `.gitignore` | Exclut `target/`, `.env`, `.idea/`, `*.iml`, fichiers locaux | Ajouter `uploads/`, `.env`, secrets, logs |
| `HELP.md` (souvent généré) | Aide Initializr | Le remplacer par un vrai `README.md` |

**Vérifie le nom de l'artifact du starter Web.** Avec Spring Boot 4, les starters ont été **modularisés** : le projet utilise `spring-boot-starter-webmvc` (et non l'ancien `spring-boot-starter-web`), et les starters de test sont découpés par technologie (`spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`, `spring-boot-starter-security-test`). En entretien, savoir que **Boot 4 a modularisé les starters** est un vrai plus : dépendances plus ciblées, moins de transitives inutiles.

### Étape 3 — Premier lancement et test de fumée

```powershell
# Construire et tester
.\mvnw.cmd clean verify

# Lancer (profil dev par défaut)
.\mvnw.cmd spring-boot:run

# Ou avec le JAR
java -jar target\mon-api-0.0.1-SNAPSHOT.jar
```

Critère de sortie : l'application démarre, le test de contexte passe, et un premier endpoint répond (ou le serveur écoute sur le port configuré). **Ne code pas de fonctionnalité tant que le socle ne démarre pas proprement.**

### Étape 4 — Git, README, `.env.example`, conventions

```powershell
git init
git add .
git commit -m "chore: initialisation du projet Spring Boot"
```

- **`.gitignore`** doit couvrir : `target/`, `.idea/`, `*.iml`, `.vscode/`, `.env`, `*.log`, `uploads/`, `node_modules/` (si front), `.DS_Store`.
- **`.env.example`** : liste des variables attendues **sans valeurs réelles** (ex. `APP_JWT_SECRET=change-me-...`).
- **`README.md`** dès le début : présentation, prérequis, démarrage, variables d'environnement, endpoints, tests, licence, lien vers `docs/`.
- **Ne commite jamais** : `.env`, mots de passe, clés privées, secrets JWT, dumps de base, pièces jointes utilisateurs.
- Vérifie avant chaque commit : `git status`, `git diff --cached`. Ajoute un hook ou un scan de secrets (gitleaks, détecteur d'IDE) dès que possible.

### Étape 5 — Configuration externalisée et profils

**Principes :**
1. **Aucun secret dans le dépôt** : variables d'environnement, coffre (Vault, KMS, Secrets Manager), jamais `application.yml` avec un mot de passe réel.
2. **Profils** : `dev` (valeurs locales, Swagger/seed éventuels), `test` (base dédiée), `prod` (valeurs sûres par défaut, fonctionnalités de debug désactivées).
3. **Configuration typée et validée au démarrage** : `@ConfigurationProperties` + `@Validated` → l'application échoue vite si une variable critique manque.
4. **Valeurs par défaut sûres** : en prod, pas de Swagger, pas de seed, Actuator limité, logs WARN/INFO, secrets obligatoires.

```yaml
# src/main/resources/application.yml
spring:
  application:
    name: mon-api
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/mon_api}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
  jackson:
    serialization:
      write-dates-as-timestamps: false

app:
  jwt:
    secret: ${APP_JWT_SECRET}
    issuer: mon-api
    access-token-ttl: PT15M
  cors:
    allowed-origins: ${APP_CORS_ORIGINS:http://localhost:4200}

server:
  shutdown: graceful
  error:
    include-message: never
    include-stacktrace: never
```

```java
@ConfigurationProperties(prefix = "app.jwt")
@Validated
public record JwtProperties(
        @NotBlank @Size(min = 64) String secret,   // HS512 : clé >= 512 bits
        @NotBlank String issuer,
        @NotNull @Positive Duration accessTokenTtl) {
}
```

**Ordre de priorité (du plus fort au plus faible)** : arguments de ligne de commande → variables d'environnement → `application-{profil}.yml` → `application.yml` → valeurs par défaut. C'est une question classique d'entretien.

### Étape 6 — Organiser les packages et les couches

**Deux écoles :**

| Approche | Exemple | Avantages | Inconvénients |
|---|---|---|---|
| **Par domaine / fonctionnalité (recommandé)** | `articles/`, `clients/`, `commandes/`, `fichiers/`, `auth/`, `utilisateurs/`, `common/` | Cohésion, frontières visibles, facilite l'extraction ou le découpage en modules, navigation rapide | Demande de la discipline sur les dépendances entre domaines |
| **Par couche technique** | `controller/`, `service/`, `repository/`, `entity/`, `dto/` | Familier, simple pour un petit CRUD | Melting-pot dès que le domaine grossit, couplage entre domaines |

**Règle :** pour une petite API de démonstration, les deux se défendent ; pour un projet durable, **par domaine** (éventuellement avec sous-packages `dto`, `mapper`, `exception` dans chaque domaine), et **Spring Modulith / ArchUnit** pour vérifier que les frontières ne fuient pas.

Exemple de structure (alignée sur `demo-rest-api`) :

```text
com.degrace.demorestapi
├── DemoRestApiApplication.java
├── config/            # @ConfigurationProperties, SecurityConfig, OpenApiConfig, Jackson…
├── common/            # ProblemDetail/GlobalExceptionHandler, PageUtils, filtres (RequestId)
├── security/          # JwtService, JwtAuthenticationFilter, UserDetails, autorités
├── auth/              # AuthController, AuthService, RefreshToken, DTO
├── utilisateurs/      # Utilisateur, Role, Permission, controller/service/repo
├── articles/          # Article, controller, service, repository, mapper, DTO
├── clients/
├── commandes/         # Commande, StatutCommande, stock, lignes
└── fichiers/          # MetadonneesFichier, stockage disque, controller/service
```

**Règles de couche :**
- **Contrôleur** : fin — validation (`@Valid`), autorisation (`@PreAuthorize`), traduction HTTP ; **aucune logique métier**.
- **Service** : règles métier, frontière transactionnelle (`@Transactional`), orchestration, mappers ; **ne connaît pas la requête HTTP**.
- **Repository** : accès aux données via Spring Data JPA, Specifications, requêtes ciblées ; **pas de logique métier**.
- **DTO** : `record` immuables en entrée/sortie ; **jamais d'entité JPA exposée** (fuite de champs, chargement lazy, couplage).
- **Mapper** : explicite et testable (retourner un DTO depuis une entité, jamais l'inverse sans contrôle).

### Étape 7 — Base de données, schéma et migrations

1. Crée la base et un utilisateur dédié avec **droits minimaux** (pas le superuser).
2. Ajoute **Flyway** et place les scripts dans `src/main/resources/db/migration/` : `V1__schema_initial.sql`, `V2__ajout_colonne.sql`, etc.
3. Configure `spring.jpa.hibernate.ddl-auto=validate` : Hibernate **vérifie** le schéma, il ne le modifie jamais.
4. `spring.jpa.open-in-view=false` : pas de session ouverte pendant la sérialisation (évite les N+1 masqués et les connexions retenues).
5. Choisis les types avec soin : `BigDecimal` + `NUMERIC(12,2)` pour l'argent, `TIMESTAMPTZ`/UTC pour les dates, contraintes `CHECK`, index sur les colonnes filtrées/triées, clés étrangères.
6. Nomme les contraintes et index de façon lisible ; ajoute un **index** pour chaque requête fréquente ; vérifie avec `EXPLAIN ANALYZE`.
7. Toute modification de schéma passe par une **nouvelle migration**, relue et testée ; jamais de `ddl-auto=update` en prod.
8. Pour les évolutions sans coupure : **expand-contract** (ajouter → migrer/double-écrire → basculer → nettoyer).

### Étape 8 — API REST : contrôleurs, validation, erreurs

- **Conventions REST** : noms au pluriel (`/api/v1/articles`), verbes HTTP corrects (GET/POST/PUT/PATCH/DELETE), codes cohérents (201 + `Location` à la création, 204 sans corps, 409 conflit, 400 validation, 401/403 distincts, 429/503 avec `Retry-After`).
- **DTO + validation** : `@NotBlank`, `@Size`, `@Email`, `@Positive`, `@Pattern`… sur les records de requête, `@Valid` dans le contrôleur, gestion centralisée en `400` structuré.
- **Erreurs normalisées (RFC 9457)** : `ProblemDetail` via `@RestControllerAdvice` ; champs stables (`type`, `title`, `status`, `detail`, `instance`, `code`, `requestId`, `erreurs` pour la validation) ; **pas de stacktrace ni de message interne** en réponse.
- **Pagination et tri** : taille bornée (ex. 1–100), page ≥ 0, **tri sur liste blanche** (jamais un champ libre passé à `Sort.by` sans validation), réponse dédiée (`PageResponse`) plutôt que la sérialisation brute de `Page`.
- **Recherche/filtres** : Specifications JPA, échappement des jokers `LIKE`/`%`/`_`, pas de concaténation SQL.
- **Documentation** : springdoc génère OpenAPI + Swagger UI ; désactivés en production ; documente les codes et exemples.

### Étape 9 — Sécurité

1. **`SecurityFilterChain`** : `csrf` désactivé si API stateless sans cookie d'auth (le documenter), `sessionManagement(STATELESS)`, CORS explicite, `anyRequest().authenticated()` + `@PreAuthorize` par permission.
2. **Mots de passe** : `PasswordEncoder` BCrypt (ou Argon2), jamais de hash maison ; politique de longueur minimale.
3. **Authentification** : JWT courts si tu dois être stateless, avec **refresh token opaque haché** (SHA-256), rotation et détection de réutilisation ; recharger l'utilisateur à chaque requête si la révocation immédiate est nécessaire.
4. **Autorisation** : rôles + permissions fines, `@EnableMethodSecurity`, **deny by default**, tests par rôle, attention aux **IDOR** (accès à la ressource d'autrui).
5. **Inscription publique** : forcer le rôle le moins privilégié (`LECTEUR`), ignorer tout rôle envoyé par le client.
6. **Garde-fous** : ne pas supprimer/désactiver le dernier admin, pas d'auto-suppression désastreuse, révocation de sessions au changement de mot de passe/désactivation.
7. **Secrets** : hors du code, hors Git, dans un coffre ; validation de la taille de clé au démarrage (`fail-fast`) ; prévoir la rotation (`kid`).
8. **Upload** : taille max, `multipart` borné, whitelist de types, **vérification des magic bytes** (pas le `Content-Type` client), nom généré, stockage hors webroot, `nosniff`/`Content-Disposition`.
9. **Rate limiting** sur login/inscription et endpoints coûteux (Bucket4j/Redis ou gateway), verrouillage progressif.
10. **En-têtes** : HSTS, `X-Content-Type-Options`, `X-Frame-Options`/CSP, `Referrer-Policy` (Spring Security en pose une partie ; compléter au proxy/gateway).

### Étape 10 — Tests

- **Pyramide** : beaucoup d'unitaires (domaine, mappers, utilitaires), des slices ciblés (`@WebMvcTest` + MockMvc, `@DataJpaTest`), et des **tests d'intégration** de bout en bout (`@SpringBootTest` + MockMvc + vraie base).
- **Base de test** : PostgreSQL réel (Testcontainers de préférence, ou base de test dédiée) plutôt que H2 dès que tu utilises des types, index, `Specification` ou des migrations — H2 ne reproduit pas tout PostgreSQL.
- **Ce qu'il faut tester en priorité** : authentification/refresh, **autorisations par rôle et par ressource**, validation et erreurs (ProblemDetail), cas limites (null, doublons, concurrence de stock), upload piégé, tri/pagination invalides, migrations.
- **Nommage** : `doit_retourner_401_quand_token_expire`, `ArticleIntegrationTest`, etc. ; assertions lisibles (AssertJ), un scénario par test.
- **Isolation** : transaction annulée par test ou nettoyage, seed idempotent, données dédiées à la base de test.
- **Objectifs mesurables** : couverture ciblée (pas un chiffre global), tests de mutation sur le code critique, temps de suite maîtrisé.
- **Pièges** : `@Transactional` sur un test d'intégration peut masquer des flush/commit ; tester les vrais codes HTTP ; `@WithMockUser` ne teste pas ta vraie chaîne JWT ; tests dépendant de l'ordre.

### Étape 11 — Observabilité et exploitation

- **Actuator** : exposer le minimum (`health`, `info`), masquer les détails, désactiver `env`, `beans`, `heapdump`, `loggers` en prod ; séparer le port de management si besoin.
- **Probes Kubernetes** : `management.endpoint.health.probes.enabled=true`, liveness/readiness distinctes, readiness qui reflète les dépendances critiques sans faire redémarrer en boucle.
- **Logs** : SLF4J + Logback, pattern avec **`X-Request-Id`/MDC `traceId`**, niveau par package, JSON structuré en prod, **jamais** de mot de passe/token/PII.
- **Métriques** : Micrometer + Prometheus (latence p95/p99, taux d'erreur, saturation pool/DB, GC, métriques métier).
- **Traces** : OpenTelemetry + Micrometer Tracing, propagation W3C, échantillonnage adapté.
- **SLO/alertes** : latence, disponibilité, taux d'erreur, burn rate ; chaque alerte a un runbook et un propriétaire.
- **Arrêt propre** : `server.shutdown=graceful`, timeouts DB/HTTP, pools bornés.

### Étape 12 — Packaging, Docker, CI/CD

- **JAR exécutable** via `spring-boot-maven-plugin` (`java -jar`).
- **Dockerfile multi-stage** : build Maven avec cache, image d'exécution JRE minimale, **utilisateur non-root**, `HEALTHCHECK`, pas de secrets dans l'image.
- **docker-compose** pour la base locale (PostgreSQL) et éventuellement le broker — jamais pour remplacer la prod.
- **CI (GitHub Actions/GitLab CI)** :
  1. checkout + cache Maven,
  2. `./mvnw verify` (tests + Testcontainers),
  3. SAST (CodeQL/Sonar), SCA (Trivy/Grype/Dependency-Check), scan de secrets,
  4. build image + scan image, SBOM (CycloneDX), signature (cosign/Sigstore) si livraison,
  5. publication de l'artefact / déploiement staging, approbation pour la prod.
- **Protection de branche** : PR obligatoire, revue, CI verte, pas de push direct sur `main`.
- **Dépendances** : Dependabot/Renovate, politique de patch (critique < 7 j, haute < 30 j…), `pom.xml` relu, versions verrouillées.
- **Git** : commits petits et explicites (Conventional Commits), branches courtes, tags/releases, changelog.

### Étape 13 — Documentation et gouvernance

- **README** : pitch, stack, prérequis, démarrage, variables, endpoints, tests, structure, licence.
- **`docs/`** : architecture, sécurité, erreurs, dépendances, tests, guide de lecture.
- **ADR** (`docs/adr/`) pour les décisions structurantes (JWT/refresh, Flyway, ProblemDetail, OSIV off, stockage fichiers, monolithe modulaire…).
- **OpenAPI** généré + exemples ; **runbook** d'incident et de restauration ; **registre de dette** ; **changelog**.

### Checklist de démarrage (à cocher avant la première feature)

- [ ] Besoin et type d'application écrits (MVC vs WebFlux, base, sécurité, déploiement).
- [ ] Projet généré par Initializr, version Boot **stable**, Java aligné.
- [ ] Wrapper Maven/Gradle commité et utilisé partout.
- [ ] `.gitignore` complet ; `.env.example` sans secrets ; README initial.
- [ ] `application.yml` + profils `dev`/`prod`/`test` ; configuration typée validée.
- [ ] Structure de packages choisie (par domaine recommandé) et règles de couche écrites.
- [ ] Flyway + `ddl-auto=validate` + `open-in-view=false` ; base locale et base de test créées.
- [ ] DTO `record`, validation, `ProblemDetail` RFC 9457, pagination/tri bornés.
- [ ] `SecurityFilterChain` stateless, BCrypt, `@PreAuthorize` par permission, secrets hors dépôt.
- [ ] Tests : contexte, premier test d'intégration sur vraie base (ou Testcontainers).
- [ ] Actuator minimal, logs avec identifiant de corrélation, pas de secret/PII.
- [ ] Dockerfile multi-stage non-root ; CI qui exécute les tests ; Dependabot activé.
- [ ] ADR initiaux + doc d'architecture.
- [ ] Aucune dépendance non justifiée dans le `pom.xml` (relire `dependency:tree`).

---

## 3. Bonnes pratiques transverses : à faire / à éviter

| Sujet | ✅ À faire | ❌ À éviter | Pourquoi |
|---|---|---|---|
| **Dépendances** | BOM d'abord, starters officiels, version explicite seulement hors BOM | Versions au hasard, SNAPSHOT, doublons de transitives | Cohérence, sécurité, reproductibilité |
| **Configuration** | Variables d'env + `@ConfigurationProperties` validé | `@Value` partout, secrets dans le YAML | Fail-fast, testabilité, pas de fuite |
| **Profils** | `dev` confortable, `prod` durci par défaut | Debug/Swagger/seed actifs en prod | Surface d'attaque et bruit |
| **Packages** | Par domaine, dépendances orientées vers le domaine | Tout dans `controller/`/`service/` pour un gros projet | Maintenabilité, frontières |
| **Contrôleurs** | Fins, validés, autorisés, renvoient des DTO | Logique métier, entités exposées | Testabilité, sécurité, couplage |
| **Transactions** | `@Transactional` sur les services, `readOnly` pour les lectures | Transaction sur le contrôleur ou auto-invocation | Cohérence et performance |
| **JPA** | LAZY par défaut, `@EntityGraph`/projections, `open-in-view=false` | EAGER partout, N+1 caché, `ddl-auto=update` | Performance et contrôle du schéma |
| **Migrations** | Flyway versionné, revu, testé | Modification du schéma à la main en prod | Traçabilité, rollback, audit |
| **Erreurs** | `ProblemDetail` + code stable + `requestId`, pas de stacktrace | 500 avec message interne, exceptions non gérées | Contrat d'API, sécurité |
| **Validation** | DTO + Bean Validation + bornes | Faire confiance au client | Intégrité des données |
| **Sécurité** | Deny by default, moindre privilège, BCrypt/Argon2, rate limiting | Rôles dans le token comme seule source, secrets en dur | Réduction de la surface d'attaque |
| **Secrets** | Env/coffre, `.env.example`, scan de secrets | `.env` commité, clé dans `application.yml` | Fuite = compromission |
| **Logs** | Structurés, corrélés, sans PII | Tokens/mots de passe loggés, niveau DEBUG en prod | Conformité + exploitation |
| **Tests** | Intégration sur vraie base, cas limites/sécurité | Uniquement des mocks, H2 quand Postgres | Confiance réelle |
| **Build** | Wrapper, CI reproductible, cache | « Ça marche sur ma machine » | Livraison fiable |
| **Docs** | README + docs + ADR + OpenAPI | Documentation absente ou périmée | Transmission, audit |
| **Dette** | Registre, arbitrage explicite | « On verra plus tard » non tracé | Pilotage |

---

## 4. Comprendre les dépendances Maven

### 4.1 Vocabulaire indispensable

| Terme | Définition | Exemple |
|---|---|---|
| **groupId / artifactId / version** | Coordonnées d'une dépendance | `org.springframework.boot:spring-boot-starter-webmvc` |
| **Dépendance directe** | Déclarée dans ton `pom.xml` | `spring-boot-starter-security` |
| **Dépendance transitive** | Tirée indirectement par une dépendance directe | `tomcat-embed-core` tiré par `webmvc` |
| **Starter** | POM agrégateur qui apporte un ensemble cohérent de dépendances + auto-configuration | `spring-boot-starter-data-jpa` |
| **BOM (Bill of Materials)** | Liste de versions alignées, importée ou héritée | `spring-boot-dependencies` |
| **Parent** | Héritage Maven : BOM + plugins + propriétés | `spring-boot-starter-parent` |
| **Scope** | Moment où la dépendance est disponible (compile/runtime/test/provided) | `postgresql` en `runtime`, `junit` en `test` |
| **optional** | Dépendance non propagée aux consommateurs du JAR | `lombok` (`optional=true`) |
| **Exclusion** | Retirer une transitive non désirée | exclure `spring-boot-starter-logging` pour Log4j2 |
| **dependencyManagement** | Fixe une version sans ajouter la dépendance | surcharger une version du BOM |
| **Plugin** | Outil de build (compile, package, tests, vérifications) | `spring-boot-maven-plugin` |
| **Médiation Maven** | En cas de versions différentes, Maven choisit la plus proche dans l'arbre | comprendre `dependency:tree` |

### 4.2 Les scopes Maven

| Scope | Disponible à la compilation ? | Disponible à l'exécution ? | Empaqueté ? | Transmis ? | Exemples |
|---|---|---|---|---|---|
| **compile** (défaut) | Oui | Oui | Oui | Oui | Starters, Spring, Jackson, Flyway |
| **runtime** | Non | Oui | Oui | Oui | `postgresql`, `jjwt-impl`, `jjwt-jackson` |
| **test** | Tests uniquement | Tests uniquement | Non | Non | JUnit, Mockito, AssertJ, Testcontainers, starters `-test` |
| **provided** | Oui | Non (fourni par le conteneur) | Non | Non | Servlet API en WAR, `lombok` selon config |
| **optional=true** | Oui | Oui | Oui | **Non** | Lombok, dépendances de dev |

> **Règle d'entretien :** un pilote JDBC est en `runtime` (les types du driver ne sont pas utilisés dans le code) ; une lib dont tu importes les classes (`jjwt-api`) est en `compile` ; son implémentation (`jjwt-impl`) est en `runtime` ; tout ce qui ne sert qu'aux tests est en `test`.

### 4.3 Le BOM Spring Boot : comment ça marche

```xml
<parent>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-parent</artifactId>
  <version>4.2.0</version>
  <relativePath/>
</parent>
```

- Le parent importe `spring-boot-dependencies` (le **BOM**) : toutes les versions Spring, Hibernate, Jackson, Tomcat, Flyway, PostgreSQL, JUnit, Mockito, Testcontainers, Caffeine, HikariCP, etc. sont **alignées et testées ensemble**.
- **Règle d'or : ne jamais écrire de `<version>` pour une dépendance gérée par le BOM.** Si tu dois surcharger, fais-le de manière exceptionnelle et documentée :
  ```xml
  <properties>
    <jjwt.version>0.13.0</jjwt.version>     <!-- hors BOM -->
    <springdoc.version>3.2.1</springdoc.version>
  </properties>
  ```
- **Hors BOM** : `jjwt`, `springdoc`, MapStruct, ShedLock, Bucket4j, ArchUnit (à vérifier dans le BOM selon la version) → propriété dédiée + justification en commentaire.
- **Spring Cloud** a son propre BOM (`spring-cloud-dependencies`) avec une **matrice de compatibilité** avec Spring Boot : ne jamais mélanger les versions au hasard.

**Commandes utiles :**

```powershell
.\mvnw.cmd dependency:tree                                  # arbre complet
.\mvnw.cmd dependency:tree "-Dincludes=org.postgresql:*"     # filtrer
.\mvnw.cmd dependency:tree -Dscope=test                     # dépendances de test
.\mvnw.cmd dependency:analyze                               # déclarées vs utilisées
.\mvnw.cmd help:effective-pom                               # pom effectif (versions réelles)
.\mvnw.cmd versions:display-dependency-updates              # mises à jour dispo
.\mvnw.cmd versions:display-property-updates
```

### 4.4 Ajouter une dépendance proprement — la procédure en 8 étapes

1. **Exprimer le besoin** : « je dois valider les DTO », « je dois hacher les mots de passe », « je dois consommer Kafka ».
2. **Chercher le starter officiel** (Spring Boot/Spring Cloud/Spring AI/Spring Modulith) avant une lib isolée.
3. **Vérifier si la version est gérée par le BOM** (`help:effective-pom` ou `dependency:tree`) ; sinon définir une propriété.
4. **Déclarer la dépendance** avec le bon scope (`runtime`, `test`, `optional`), pas de version si gérée.
5. **Lancer `dependency:tree`** : vérifier l'absence de doublons/versions divergentes, surtout **Jackson 2 vs 3**.
6. **Configurer le minimum** dans `application.yml` / une classe `@Configuration` et **vérifier au démarrage**.
7. **Écrire au moins un test** qui prouve l'usage réel de la dépendance.
8. **Documenter** dans `docs/dependances.md` (rôle, version, BOM ou propriété, alternatives) et mettre à jour le README si cela change la pile technique.

### 4.5 Pièges classiques des dépendances

| Piège | Symptôme | Solution |
|---|---|---|
| **Version sur une dépendance gérée** | Incompatibilités subtiles (ex. Hibernate/Spring Data) | Supprimer la version, monter le parent Boot |
| **Mélange Jackson 2 / Jackson 3** | `ClassNotFoundException`/convertisseurs qui ne marchent pas ; deux modèles JSON | Rester en `tools.jackson.*` (Boot 4) ; vérifier `dependency:tree`, exclusions |
| **Starters Boot 4 anciens noms** | Dépendances réactives/graphql inutiles tirées par `spring-boot-starter-web` | Utiliser `spring-boot-starter-webmvc` et les starters modulaires |
| **H2 en test alors que prod = PostgreSQL** | Comportements/types/requêtes différents | PostgreSQL réel (Testcontainers ou base de test dédiée) |
| **Devtools en prod** | Redémarrages, propriétés de dev actives | Scope `runtime` + `optional=true`, désactivé en prod (`spring.devtools.restart.enabled=false`) |
| **Actuator trop exposé** | `/actuator/env`, `/heapdump`, `/beans` accessibles | `management.endpoints.web.exposure.include=health,info` + sécurité |
| **Lombok sans processeur de test** | « cannot find symbol » dans `test-compile` | Déclarer `annotationProcessorPaths` pour `compile` et `test-compile` |
| **Lombok sur entités JPA** | `@EqualsAndHashCode`/`@Data` cassent equals/hashCode, `toString` boucle sur les relations | Utiliser `@Getter/@Setter`, écrire equals/hashCode sur l'identité métier |
| **Dépendance `SNAPSHOT` / milestone** | Builds non reproductibles | Versions stables uniquement |
| **Dépendances inutilisées** | Surface d'attaque, CVE, poids | `dependency:analyze`, retirer |
| **Exclusions oubliées** | Conflit SLF4J/Logback vs Log4j2, servlet API | Exclure proprement, vérifier l'arbre |
| **Version de Spring Cloud incompatible** | Échec au démarrage, beans introuvables | Matrice de compatibilité officielle Spring Cloud ↔ Spring Boot |
| **Lib externe vulnérée** | CVE non détectée | SCA, Dependabot/Renovate, SLA de patch, SBOM |

---

## 5. Catalogue des dépendances : rôle, mission, objectif/but

> **Grille de lecture :**
> - **Rôle** = nature de la dépendance (starter, pilote, bibliothèque, BOM, plugin).
> - **Mission** = ce qu'elle fait concrètement.
> - **Objectif / but** = pourquoi on l'ajoute dans un projet.
> - **Quand / pièges** = conditions d'usage et points d'attention.
> - Les noms de starters suivent Spring Boot 4 (modularisé) quand le projet les utilise ; pour les autres, vérifie l'artifactId exact dans Spring Initializr / la documentation de ta version.

### 5.1 Socle, web et API

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-parent` | Parent Maven + BOM | Hérite des versions alignées, plugins et propriétés par défaut | Cohérence des versions et build standardisé | Toujours en parent (ou importer le BOM via `dependencyManagement`) |
| `spring-boot-starter` | Starter core | Auto-configuration de base, logging Logback, support YAML, validation de config | Fournir le socle commun | Généralement transitif via les autres starters |
| `spring-boot-starter-webmvc` | Starter web MVC (Boot 4) | Spring MVC, DispatcherServlet, Tomcat embarqué, Jackson 3, conversion JSON | Construire des API REST classiques / applications MVC | **Choix par défaut** ; pas de WebFlux ni de dépendances réactives |
| `spring-boot-starter-webflux` | Starter réactif | Programmation non bloquante (Reactor), Netty, WebClient, RouterFunctions | API réactives, streaming/SSE, gateways, forte concurrence I/O | Seulement si le besoin réactif est réel ; attention au mélange MVC+WebFlux et aux blocs JDBC |
| `spring-boot-starter-validation` | Starter validation | Intègre Jakarta Bean Validation (Hibernate Validator) et `@Valid` | Valider les DTO d'entrée et produire des 400 structurés | Indispensable dès qu'il y a des entrées utilisateur ; préférer les annotations sur `record` |
| `spring-boot-starter-websocket` | Starter WebSocket | Support WebSocket/STOMP, messages bidirectionnels | Notifications/temps réel, chat, dashboards live | Nécessite une stratégie de sécurité et de scalabilité (session partagée/broker) |
| `spring-boot-starter-graphql` | Starter GraphQL | Serveur GraphQL (Spring GraphQL) sur Spring MVC/WebFlux | Exposer une API GraphQL (requêtes flexibles) | Complexité (N+1, sécurité des requêtes, coût) ; REST suffit souvent |
| `spring-boot-starter-hateoas` | Starter HATEOAS | Liens hypermédia (HAL) dans les réponses | API REST découvrable, maturité Richardson niveau 3 | Rarement nécessaire ; alourdit les payloads |
| `spring-boot-starter-thymeleaf` | Starter Thymeleaf | Moteur de templates HTML côté serveur | Applications web rendues serveur (formulaires, back-office) | Protège contre XSS par échappement par défaut ; ne pas mélanger avec une SPA sans raison |
| `spring-boot-starter-web-services` | Starter SOAP | Support des services SOAP/XML | Interopérabilité avec des systèmes legacy SOAP | Niche ; préférer REST/JSON sauf contrainte |
| `spring-boot-starter-restclient` *(nom Boot 4 à vérifier)* | Starter client REST | Auto-configure `RestClient` (client HTTP synchrone moderne) | Appeler des API tierces de façon synchrone et lisible | Alternative à `RestTemplate` (legacy) ; configure timeouts et observabilité |
| `spring-boot-starter-webclient` *(nom Boot 4 à vérifier)* | Starter client réactif | Auto-configure `WebClient` | Appels HTTP non bloquants / streaming | Nécessite Reactor ; ne pas bloquer un event loop |
| `spring-boot-starter-test` | Starter tests | JUnit 5, AssertJ, Mockito, Hamcrest, JSONPath, Spring Test | Socle des tests Java/Spring | En scope `test` ; Boot 4 ajoute des starters de test modulaires par technologie |

### 5.2 Persistance, bases de données et migrations

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-data-jpa` | Starter JPA | Spring Data JPA, Hibernate ORM, HikariCP, transactions | Persister des entités relationnelles avec repositories, Specifications, pagination | Défaut pour une base relationnelle ; surveiller N+1, LAZY, OSIV, `ddl-auto` |
| `spring-boot-starter-jdbc` | Starter JDBC | JdbcTemplate, gestion des transactions, HikariCP | Requêtes SQL directes et performantes sans ORM | Batchs, requêtes analytiques, SQL maîtrisé |
| `spring-boot-starter-data-jdbc` | Starter Spring Data JDBC | Repositories orientés agrégats sans JPA/Hibernate | Persistance simple et prévisible sans magie ORM | Bon pour des modèles simples ; moins riche que JPA |
| `org.postgresql:postgresql` | Pilote JDBC | Communication avec PostgreSQL | Se connecter à PostgreSQL | Scope `runtime` ; version gérée par le BOM ; jamais en compile si tu n'utilises pas ses types |
| `com.mysql:mysql-connector-j` | Pilote JDBC | Connexion MySQL/MariaDB | Alternative à PostgreSQL | Idem pilote ; vérifier la licence (GPL avec exception) |
| `com.h2database:h2` | Base en mémoire | Base légère pour tests/démo | Prototypes rapides uniquement | **À éviter** en test si la prod est PostgreSQL (types, index, SQL, Flyway différents) |
| `spring-boot-starter-flyway` | Starter migrations | Auto-configure Flyway au démarrage | Versionner le schéma SQL, reproductible et revu | Source de vérité du schéma avec `ddl-auto=validate` ; une migration par changement |
| `org.flywaydb:flyway-database-postgresql` | Module Flyway | Support PostgreSQL pour Flyway 10+ | Permettre à Flyway de reconnaître PostgreSQL | **Indispensable** avec PostgreSQL depuis Flyway 10 |
| `spring-boot-starter-liquibase` | Starter migrations | Migrations XML/YAML/SQL via Liquibase | Alternative à Flyway (changesets, rollback intégré) | Choisir l'un des deux, pas les deux |
| `spring-boot-starter-data-mongodb` | Starter MongoDB | Spring Data MongoDB, pilote Mongo | Persister des documents JSON | Modèle flexible ; attention à la cohérence et aux transactions |
| `spring-boot-starter-data-redis` | Starter Redis | Spring Data Redis (Lettuce), accès clé-valeur | Cache, sessions, rate limiting, structures éphémères | Ne pas en faire une base de vérité sans stratégie de persistance |
| `spring-boot-starter-data-elasticsearch` | Starter Elasticsearch | Accès à Elasticsearch (recherche/agrégations) | Recherche plein texte, facettes, logs | Indexation à maintenir ; ne remplace pas la base transactionnelle |
| `spring-boot-starter-data-cassandra` | Starter Cassandra | Accès distribuée NoSQL large colonne | Très gros volumes en écriture, multi-région | Modélisation par requête ; exploitation lourde |
| `spring-boot-starter-data-r2dbc` | Starter R2DBC | Accès base réactif non bloquant | Chaîne réactive complète avec WebFlux | Pas de JPA ; écosystème d'outils différent (Flyway/R2DBC) |
| `spring-boot-starter-data-rest` | Starter Spring Data REST | Expose automatiquement les repositories en REST/HAL | Prototypage rapide, back-office CRUD | **À éviter en production** : expose la structure interne, peu de contrôle sécurité/métier |
| `spring-boot-starter-data-ldap` | Starter LDAP | Accès aux annuaires LDAP | Authentification/annuaire d'entreprise | Contexte entreprise spécifique |
| `HikariCP` (transitif) | Pool de connexions JDBC | Gère et recycle les connexions à la base | Éviter d'ouvrir une connexion par requête | Configurer `maximum-pool-size`, timeouts ; dimensionner avec le nombre d'instances |
| `spring-boot-starter-cache` | Starter cache | Abstraction `@Cacheable`, `@CacheEvict` + auto-config | Accélérer les lectures répétées | Combiner avec Caffeine (local) ou Redis (distribué) ; penser à l'invalidation |
| `com.github.ben-manes.caffeine:caffeine` | Bibliothèque de cache | Cache local en mémoire, TTL, taille max | Cache simple et rapide par instance | Non partagé entre instances ; version gérée par le BOM |
| `spring-boot-starter-session-data-redis` (Spring Session) | Starter session | Stocke les sessions HTTP dans Redis | Sessions partagées entre instances (applications avec login par session) | Inutile pour une API stateless à base de JWT |

### 5.3 Sécurité

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-security` | Starter sécurité | Chaîne de filtres, authentification, autorisation, BCrypt/Argon2, en-têtes | Sécuriser l'application par défaut (deny by default) | Toujours l'ajouter avant d'exposer une API ; configurer explicitement `SecurityFilterChain` |
| `spring-security-crypto` (transitif) | Bibliothèque crypto | `PasswordEncoder` (BCrypt, Argon2, PBKDF2), hachage | Hacher les mots de passe sans réinventer la crypto | Utiliser `BCryptPasswordEncoder` ou `Argon2PasswordEncoder` avec paramètres revus |
| `spring-boot-starter-oauth2-resource-server` | Starter OAuth2 RS | Validation des JWT/OAuth2 émis par un IdP (JWKS, audiences, scopes) | API protégée par un fournisseur d'identité (Keycloak, Auth0, Entra ID) | Recommandé dès qu'un IdP existe ; ne pas valider un JWT à la main |
| `spring-boot-starter-oauth2-client` | Starter OAuth2 client | Login OIDC/OAuth2, gestion des tokens côté client | Applications qui délèguent l'authentification à un IdP | Attention au stockage des tokens, PKCE, redirect URI |
| `spring-boot-starter-oauth2-authorization-server` | Starter Authorization Server | Serveur d'autorisation OAuth2/OIDC | IdP interne (émission de tokens) | Sur-engineering si un IdP managé existe ; sécurité exigeante |
| `io.jsonwebtoken:jjwt-api` | API JWT | Types et API de création/vérification de JWT | Émettre et valider des JWT maison (HS512/RS256) | **Hors BOM** : version explicite ; valider `alg`, `iss`, `exp`, la taille de clé |
| `io.jsonwebtoken:jjwt-impl` | Implémentation JWT | Implémentation runtime de JJWT | Faire fonctionner JJWT | Scope `runtime` ; ne pas importer ses classes |
| `io.jsonwebtoken:jjwt-jackson` | Sérialiseur JWT | Sérialisation/désérialisation JSON des claims | Compatibilité Jackson de JJWT | Scope `runtime` ; vérifier la compatibilité Jackson 2/3 |
| `com.nimbusds:nimbus-jose-jwt` | Bibliothèque JOSE/JWT | JWK, JWKS, JWS/JWE, vérification | Alternative à JJWT, souvent utilisée via Spring Security OAuth2 | Souvent transitif avec oauth2-resource-server ; pas besoin de l'ajouter en double |
| `spring-boot-starter-security-test` | Starter test sécurité | `@WithMockUser`, `SecurityMockMvcRequestPostProcessors`, assertions | Tester authentification/autorisation dans les tests MVC | Scope `test` ; compléter par des tests avec vrais JWT (pas seulement mock user) |

### 5.4 Documentation d'API

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` | Bibliothèque OpenAPI | Génère le contrat OpenAPI 3 depuis le code + Swagger UI | Documenter et tester l'API facilement | **Hors BOM** ; **désactiver en prod** (`api-docs.enabled=false`, `swagger-ui.enabled=false`) ; décrire les codes/erreurs |
| `org.springdoc:springdoc-openapi-starter-webflux-ui` | Bibliothèque OpenAPI (réactif) | Variante WebFlux de springdoc | Documentation d'une API réactive | Même remarque ; ne pas mélanger avec la version MVC |
| `org.springframework.restdocs:spring-restdocs-mockmvc` | Bibliothèque REST Docs | Génère de la documentation depuis les tests MockMvc | Documentation garantie à jour par les tests | Alternative à springdoc ; plus de travail d'écriture, mais doc testée |
| `io.swagger.core.v3:swagger-annotations` (transitif) | Annotations | `@Operation`, `@ApiResponse`, `@Schema` | Enrichir le contrat OpenAPI | Transitif de springdoc ; éviter d'en dépendre directement sans raison |

### 5.5 Observabilité et exploitation

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-actuator` | Starter exploitation | Endpoints de santé, info, métriques, loggers | Rendre l'application observable et pilotable | **Exposer le minimum** (`health`, `info`) et sécuriser ; jamais `env`/`heapdump` en prod |
| `io.micrometer:micrometer-registry-prometheus` | Registre métriques | Expose les métriques au format Prometheus | Superviser latence, erreurs, saturation avec Prometheus/Grafana | Ajouter Micrometer Tracing pour les traces ; limiter la cardinalité des tags |
| `io.micrometer:micrometer-tracing-bridge-otel` | Pont tracing | Relie Micrometer Tracing à OpenTelemetry | Traces distribuées corrélées aux logs | Nécessite un exporteur (OTLP) et un collecteur |
| `io.opentelemetry:opentelemetry-exporter-otlp` | Exporteur OTLP | Envoie traces/métriques/logs vers un collecteur OTel | Observabilité standardisée multi-services | Configurer endpoint, échantillonnage, timeouts |
| `net.logstash.logback:logstash-logback-encoder` | Encodeur de logs | Produit des logs JSON structurés | Centralisation et requêtage (ELK/Loki) | Vérifier la version (souvent hors BOM) ; **jamais de PII/secrets** ; MDC `traceId` |
| `spring-boot-starter-actuator-test` *(si disponible)* | Starter test Actuator | Utilitaires de test des endpoints Actuator | Tester health/info | Optionnel selon la version |

### 5.6 Messagerie, intégration, batch, temps réel

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-kafka` / `spring-kafka` *(nom selon version)* | Client Kafka | Producteurs/consommateurs, `@KafkaListener`, transactions, retry | Événements à haut débit, streaming, découplage | Gérer idempotence, DLQ, lag, schémas, clés de partition ; version gérée par le BOM |
| `spring-boot-starter-amqp` | Client RabbitMQ | AMQP, `RabbitTemplate`, `@RabbitListener` | Files de travail, routage complexe, RPC asynchrone | Accusés manuels, DLQ, idempotence, durabilité |
| `spring-boot-starter-jms` / `spring-boot-starter-activemq` | Client JMS | Messagerie JMS (ActiveMQ, broker entreprise) | Intégration avec des brokers JMS existants | Contexte entreprise souvent legacy ; bien comprendre les files/topics |
| `spring-boot-starter-integration` | Framework d'intégration | Canaux, endpoints, routage, transformations (EIP) | Orchestrer des flux d'intégration complexes | Puissant mais courbe d'apprentissage ; ne pas l'utiliser pour un simple appel REST |
| `spring-boot-starter-batch` | Batch | Jobs, steps, readers/processors/writers, redémarrage, métadonnées | Traitements planifiés volumineux et robustes | Transactions, idempotence, replay, monitoring ; ne pas confondre avec `@Scheduled` |
| `spring-boot-starter-quartz` | Ordonnanceur | Planification persistée (cron), clusters, jobs concurrents | Jobs planifiés fiables en cluster | Nécessite une base pour la persistance ; alternative ShedLock pour des tâches simples |
| `spring-boot-starter-mail` | Envoi d'e-mails | `JavaMailSender`, templates | Notifications, réinitialisation de mot de passe | Échapper le HTML, limiter la fréquence, ne pas bloquer la requête (async/queue), SPF/DKIM |
| `spring-cloud-stream-binder-kafka` / `-rabbit` | Binder Spring Cloud Stream | Abstraction de streaming sur Kafka/RabbitMQ | Écrire du code indépendant du broker | Utile si tu veux changer de broker ; pour des besoins Kafka spécifiques, `spring-kafka` donne plus de contrôle |
| `org.springframework.modulith:spring-modulith-starter-core` (+ `-jpa`, `-docs`) | Starter modularité | Vérifie frontières entre modules, génère de la documentation, événements internes | Garder un monolithe modulaire propre, prêt à être extrait | Version gérée par le BOM Boot ; discipline de packages requise |
| `spring-ai-starter-model-openai` *(nom selon version)* | Starter Spring AI | Intégration de modèles IA (chat, embeddings, RAG) | Fonctionnalités IA génératives | Version/artefact à vérifier selon Spring AI ; gouvernance, coûts, confidentialité, prompt injection |
| `spring-boot-starter-shell` *(si disponible)* | CLI Spring Shell | Commandes interactives pour l'application | Outils d'admin/dev | Rare dans une API REST |

### 5.7 Résilience et microservices (Spring Cloud)

> **Attention :** Spring Cloud a son propre train de versions et une **matrice de compatibilité** avec Spring Boot. On importe le BOM `spring-cloud-dependencies` dans `dependencyManagement` et on n'écrit pas de versions sur les starters Spring Cloud.

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-cloud-dependencies` (BOM) | BOM Spring Cloud | Aligne toutes les versions Spring Cloud | Éviter les incompatibilités entre composants Cloud | Version alignée sur la ligne Spring Boot |
| `spring-cloud-starter-circuitbreaker-resilience4j` | Starter résilience | Circuit breaker, retry, bulkhead, rate limiter, time limiter via Resilience4j | Éviter les pannes en cascade vers des dépendances instables | Configurer timeouts, seuils, fallback ; ne pas masquer les erreurs |
| `spring-cloud-starter-openfeign` | Client HTTP déclaratif | Interfaces Java → appels HTTP, intégration LoadBalancer/CB | Clients entre microservices lisibles | Pièges de sérialisation, timeouts par défaut, pas de retry aveugle sur POST non idempotent |
| `spring-cloud-starter-loadbalancer` | Répartition de charge | Résolution client-side des instances (avec discovery ou liste statique) | Répartir les appels entre instances | Nécessite Discovery ou configuration de liste ; comparer avec le LB sidecar/k8s |
| `spring-cloud-starter-config` | Config centralisée | Récupère la configuration depuis Spring Cloud Config Server | Externaliser la config entre services | Ajouter un bus/refresh, gérer la haute dispo du config server ; alternative : ConfigMaps/Vault |
| `spring-cloud-config-server` | Serveur de config | Sert la configuration Git/Vault aux clients | Centraliser la configuration | Composant à sécuriser et superviser |
| `spring-cloud-starter-netflix-eureka-client` | Découverte (client) | Enregistre et découvre les instances via Eureka | Discovery en environnement non-Kubernetes | En Kubernetes, préférer le Service DNS natif |
| `spring-cloud-starter-netflix-eureka-server` | Découverte (serveur) | Registre Eureka | Infrastructure de discovery | Point critique à rendre HA ; alternative Consul |
| `spring-cloud-starter-gateway` | Passerelle réactive | Routage, filtres, CORS, rate limiting, auth côté edge | Point d'entrée unique des microservices | Réactif (WebFlux) : ne pas y mettre de MVC ; alternative gateway MVC selon version ; sécurité à déléguer/centraliser |
| `spring-cloud-starter-bus-amqp` / `-kafka` | Bus d'événements | Diffusion des événements (refresh config) entre instances | Propager `@RefreshScope`/config à chaud | Nécessite broker ; complexité ; alternative redéploiement/Kubernetes |
| `spring-cloud-starter-contract-verifier` | Tests de contrat (producteur) | Vérifie que le producteur respecte les contrats Groovy/YAML | Garantir la compatibilité des API entre services | À coupler avec le stub-runner côté consommateur |
| `spring-cloud-starter-contract-stub-runner` | Tests de contrat (consommateur) | Stubs WireMock générés depuis les contrats | Tester un service sans démarrer ses dépendances | Éviter les contrats obsolètes ; versionner les contrats |
| `spring-cloud-starter-vault-config` | Intégration Vault | Récupère les secrets depuis HashiCorp Vault | Gestion centralisée et auditée des secrets | Auth (token/K8s/AppRole), renouvellement, ne pas mettre le token dans le repo |
| `spring-cloud-starter-kubernetes-client-config` | Config Kubernetes | Lit ConfigMaps/Secrets comme propriétés | Configuration native Kubernetes | Secrets K8s encodés en base64 → chiffrement etcd/KMS requis |
| `spring-cloud-starter-task` | Spring Cloud Task | Exécution de tâches éphémères (batchs one-shot) | Jobs courts orchestrés dans le cloud | Vérifier le statut du projet selon ta version ; alternative CronJob/K8s |

### 5.8 Outillage de développement

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `org.projectlombok:lombok` | Générateur de code (annotation processor) | Génère getters/setters/constructeurs/`@Slf4j` à la compilation | Réduire le boilerplate sans réflexion à l'exécution | `optional=true` ; configurer `annotationProcessorPaths` pour compile **et** test-compile ; **pas** `@Data` sur les entités JPA |
| `org.mapstruct:mapstruct` + `mapstruct-processor` | Générateur de mappers | Génère le code de conversion entité ↔ DTO | Supprimer les mappers manuels répétitifs | **Hors BOM** ; configurer le processeur d'annotations avec Lombok (ordre des processors) ; pour un petit projet, des mappers manuels explicites sont très bien |
| `org.springframework.boot:spring-boot-devtools` | Outil de développement | Redémarrage automatique, LiveReload, propriétés de dev | Accélérer le développement local | `optional=true`, **désactivé en prod** ; ne jamais le laisser actif en package de production |
| `org.springframework.boot:spring-boot-configuration-processor` | Processeur d'annotations | Génère les métadonnées des `@ConfigurationProperties` | Autocomplétion et documentation de la config dans l'IDE | `optional=true` ; zéro impact à l'exécution |
| `org.springframework.boot:spring-boot-docker-compose` | Intégration Docker Compose | Démarre/arrête les services Compose au lancement dev | Base PostgreSQL/Kafka locale sans friction | `optional=true` ; dev uniquement |
| `org.graalvm.buildtools:native-maven-plugin` | Plugin GraalVM Native | Compile en image native | Démarrage rapide et empreinte réduite (serverless/CLI) | Build plus long, réflexion/proxies à configurer, écosystème parfois capricieux ; le JIT reste excellent par défaut |

### 5.9 Tests et qualité

| Dépendance | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-starter-test` | Starter tests | JUnit 5, AssertJ, Mockito, Hamcrest, JSONPath, `SpringExtension` | Écrire unitaires et tests Spring | Scope `test` ; ne pas se limiter aux mocks |
| `spring-boot-starter-webmvc-test` | Starter test MVC (Boot 4) | `MockMvc`, `@WebMvcTest`, `@AutoConfigureMockMvc`, JSONPath | Tester la couche web sans serveur réel | Scope `test` ; `@WebMvcTest` ne charge pas JPA (mocker les services) |
| `spring-boot-starter-data-jpa-test` | Starter test JPA (Boot 4) | `@DataJpaTest`, transactions de test, support JPA | Tester repositories, requêtes, mappings | Scope `test` ; pour migrations/contraintes PostgreSQL réelles, préférer l'intégration sur vraie base |
| `spring-boot-starter-security-test` | Starter test sécurité | `@WithMockUser`, post-processors, `SecurityMockMvcRequestPostProcessors` | Tester les règles d'autorisation | Compléter avec des tests sur la vraie chaîne JWT |
| `spring-boot-starter-webflux-test` *(si WebFlux)* | Starter test réactif | `WebTestClient`, `@WebFluxTest` | Tester les contrôleurs réactifs | Scope `test` |
| `org.springframework.boot:spring-boot-testcontainers` + `org.testcontainers:junit-jupiter` + `org.testcontainers:postgresql` | Tests avec conteneurs | Démarre une vraie base PostgreSQL/Kafka dans Docker pendant les tests | Reproductibilité totale, tests proches de la prod, CI sans base locale | Version gérée par le BOM ; nécessite Docker ; `@ServiceConnection` (Boot 3.1+) ; prévoir un cache d'images |
| Testcontainers Kafka / RabbitMQ / MySQL… | Modules Testcontainers | Conteneurs dédiés par technologie | Tester les intégrations réelles | Ajouter uniquement les modules nécessaires |
| `org.awaitility:awaitility` | Bibliothèque d'attente | Attend des conditions asynchrones (polling) | Tester les traitements async/éventuels sans `Thread.sleep` | Géré par le BOM ; timeout explicite |
| `io.rest-assured:rest-assured` | Client HTTP de test | DSL fluide pour tester des endpoints sur serveur démarré | Tests d'intégration HTTP de bout en bout | Géré par le BOM ; alternative : MockMvc |
| `com.tngtech.archunit:archunit-junit5` | Tests d'architecture | Vérifie les règles de dépendance entre packages/modules | Empêcher la dérive architecturale | Souvent hors BOM ; à intégrer en CI |
| `org.wiremock:wiremock-standalone` (ou `spring-cloud-contract-wiremock`) | Simulation HTTP | Stubs d'API externes | Tester les clients HTTP sans dépendre d'un tiers | Éviter les stubs qui divergent du réel ; privilégier les tests de contrat |
| `com.github.tomakehurst:wiremock` / Pact / Spring Cloud Contract | Contrats | Vérification producteur/consommateur | Garantir la compatibilité inter-services | Choisir un seul outil de contrat par équipe |
| `org.junit.jupiter:junit-jupiter` (transitif) | Framework de test | Exécution des tests, assertions, paramétrés | Socle de tous les tests Java | Inclus dans `spring-boot-starter-test` ; JUnit 5 (Jupiter) |
| `org.assertj:assertj-core` (transitif) | Assertions fluides | Assertions lisibles et expressives | Meilleure lecture des tests | Inclus ; préférer à `assertEquals` brut |
| `org.mockito:mockito-core` (transitif) | Framework de mock | Simule des dépendances | Isoler une unité | Ne pas mocker ce que tu veux réellement tester (sécurité, JPA) |

### 5.10 Plugins Maven / Gradle (le build, ce n'est pas une dépendance)

| Plugin | Rôle | Mission | Objectif / but | Quand / pièges |
|---|---|---|---|---|
| `spring-boot-maven-plugin` | Plugin de packaging | Crée le JAR exécutable (fat JAR), `run`, repackage | Livrer une application autonome | Utiliser `repackage` ; ne pas mettre la logique métier dans les plugins |
| `maven-compiler-plugin` | Compilateur | Compile `src/main/java` et `src/test/java`, `annotationProcessorPaths` | Version Java, processeurs d'annotations (Lombok/MapStruct) | Déclarer explicitement les `annotationProcessorPaths` pour les tests |
| `maven-surefire-plugin` | Exécuteur de tests | Lance les tests unitaires/slices (`*Test`) | Blocage CI si tests rouges | Convention de nommage ; pas de test d'intégration lourd ici si Failsafe est utilisé |
| `maven-failsafe-plugin` | Exécuteur de tests d'intégration | Lance `*IT` pendant `verify` | Séparer tests rapides et tests d'intégration | Nécessite `verify` (pas seulement `test`) |
| `jacoco-maven-plugin` | Couverture de code | Instrumente et produit des rapports de couverture | Suivre la couverture ciblée, gates qualité | Ne pas viser 100 % ; la couverture ne dit rien de la pertinence des assertions |
| `maven-enforcer-plugin` | Règles de build | Vérifie version Java/Maven, convergence des dépendances, dépendances interdites | Empêcher les conflits et les dérives | Ex. `dependencyConvergence`, `requireJavaVersion`, `bannedDependencies` |
| `spotless-maven-plugin` / `maven-checkstyle-plugin` | Qualité de code | Formatage et règles de style automatiques | Code homogène et revues utiles | Le formatage doit être automatique (pre-commit/CI), pas un débat humain |
| `maven-dependency-plugin` | Outils de dépendances | `dependency:tree`, `dependency:analyze`, `copy-dependencies` | Auditer et comprendre les dépendances | À lancer à chaque ajout significatif |
| `versions-maven-plugin` | Mises à jour | `display-dependency-updates`, `display-property-updates` | Suivre les mises à jour disponibles | Lire les release notes avant de monter |
| `org.owasp:dependency-check-maven` | SCA | Analyse des dépendances contre les CVE | Bloquer les vulnérabilités critiques | Peut être lent ; définir le seuil (`failBuildOnCVSS`) et le fournir en CI |
| `cyclonedx-maven-plugin` | SBOM | Génère un SBOM CycloneDX (inventaire des composants) | Exigence de sécurité de la chaîne d'approvisionnement | À publier avec l'artefact |
| `git-commit-id-maven-plugin` | Traçabilité | Injecte commit/branche dans les métadonnées (`/actuator/info`) | Corréler version déployée et code | Utile en exploitation ; ne pas exposer d'informations sensibles |
| `spring-boot-gradle-plugin` | Équivalent Gradle | Repackage, run, buildpacks | Build Spring Boot avec Gradle | Mêmes concepts que Maven |

---

## 6. Packs de dépendances recommandés par type de projet

### Pack A — API REST relationnelle (référence : `demo-rest-api`)

**Socle minimal :**
`spring-boot-starter-webmvc`, `spring-boot-starter-validation`, `spring-boot-starter-data-jpa`, `postgresql` (runtime), `spring-boot-starter-flyway` + `flyway-database-postgresql`, `spring-boot-starter-security`, `spring-boot-starter-actuator`, `spring-boot-starter-test` + `spring-boot-starter-webmvc-test` + `spring-boot-starter-data-jpa-test` + `spring-boot-starter-security-test`.

**Production-ready :**
+ `springdoc-openapi-starter-webmvc-ui` (désactivé en prod), `micrometer-registry-prometheus`, `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`, `logstash-logback-encoder`, `spring-boot-testcontainers` + `testcontainers-postgresql` + `testcontainers-junit-jupiter`, `jacoco-maven-plugin`, `maven-enforcer-plugin`, `cyclonedx-maven-plugin`.

**Ce qu'on n'ajoute pas par défaut :** WebFlux, Kafka, Redis, Spring Cloud, H2, Lombok obligatoire, MapStruct obligatoire.

### Pack B — Microservice Spring Cloud

`spring-boot-starter-webmvc`, `validation`, `data-jpa`/`data-redis` selon le besoin, `security` + `oauth2-resource-server` (si IdP), `actuator`, `micrometer-registry-prometheus`, `micrometer-tracing-bridge-otel`, `spring-cloud-starter-circuitbreaker-resilience4j`, `spring-cloud-starter-openfeign` (ou clients HTTP explicites), `spring-cloud-starter-loadbalancer`, discovery (`eureka-client` ou Kubernetes natif), `spring-cloud-starter-config` (ou ConfigMaps/Vault), `spring-cloud-stream-binder-kafka` ou `spring-kafka` si événementiel, `spring-cloud-starter-contract-verifier` + `stub-runner` si contrats, tests + Testcontainers.

> **Piège :** ne pas empiler tous les composants Spring Cloud « pour faire microservice » : chaque brique ajoute de la complexité opérationnelle. En Kubernetes, discovery/config/load-balancing natifs remplacent souvent Eureka/Config/LoadBalancer applicatifs.

### Pack C — API réactive

`spring-boot-starter-webflux`, `validation`, `spring-boot-starter-data-r2dbc` + pilote R2DBC PostgreSQL, `security`, `actuator`, `micrometer-registry-prometheus`, `springdoc-openapi-starter-webflux-ui`, tests (`webflux-test`, Testcontainers).
**Piège :** ne jamais bloquer un event loop (JDBC, appels bloquants) ; si la base est relationnelle et l'équipe non familière avec Reactor, MVC + virtual threads peut être un meilleur choix.

### Pack D — Traitement batch

`spring-boot-starter-batch`, `spring-boot-starter-jdbc` ou `data-jpa`, pilote DB, `spring-boot-starter-quartz` ou `@Scheduled` (+ ShedLock si multi-instances), `actuator`, `micrometer-registry-prometheus`, tests + Testcontainers. **Pas besoin de `starter-web`** sauf API d'administration.

### Pack E — Messagerie / événementiel

`spring-kafka` ou `spring-boot-starter-amqp` (ou `spring-cloud-stream-binder-*`), `spring-boot-starter-validation`, `actuator`, `micrometer-registry-prometheus`, `micrometer-tracing-bridge-otel`, tests + Testcontainers Kafka/RabbitMQ, éventuellement `spring-boot-starter-data-jpa` pour l'outbox. **Pas besoin de web MVC** si aucun endpoint HTTP.

### Pack F — Application web rendue côté serveur

`spring-boot-starter-webmvc`, `spring-boot-starter-thymeleaf`, `validation`, `security` (form login + CSRF actif), `data-jpa`, `flyway`, `actuator`. **Piège :** ne pas désactiver CSRF dans ce cas (cookies de session) ; CSP et en-têtes de sécurité.

### Pack G — API protégée par un IdP OAuth2/OIDC

`spring-boot-starter-webmvc`, `spring-boot-starter-oauth2-resource-server`, `validation`, `actuator`, tests + Testcontainers (mock OAuth2 ou Keycloak testcontainer si besoin). **On n'écrit pas soi-même** la validation JWT : Spring Security le fait (JWKS, issuer, audience, scopes).

### Pack H — Tests et qualité (transverse)

`spring-boot-starter-test`, starters `-test` par technologie, `spring-boot-testcontainers` + modules, `awaitility` (async), `rest-assured` (HTTP), `archunit-junit5` (architecture), `spring-cloud-contract`/Pact (contrats), `jacoco-maven-plugin`, `maven-enforcer-plugin`, `spotless`/`checkstyle`, `dependency-check-maven` + `cyclonedx-maven-plugin`.

---

## 7. Cycle de vie d'une dépendance : ajouter, vérifier, mettre à jour, sécuriser

1. **Ajouter** : besoin écrit → starter officiel → BOM → scope correct → `dependency:tree` → configuration minimale → test.
2. **Documenter** : une ligne dans `docs/dependances.md` (rôle, version, origine BOM/propriété, transitivity notables, alternatives écartées).
3. **Surveiller** : Dependabot/Renovate + `versions:display-dependency-updates` ; lire les release notes (surtout Jackson, Spring Security, Hibernate, Flyway).
4. **Mettre à jour** :
   - dépendance gérée par le BOM → monter **uniquement** la version du parent Boot ;
   - dépendance hors BOM → changer la propriété dédiée et vérifier la compatibilité ;
   - puis `clean verify`, test de fumée, `dependency:tree` (pas de doublon Jackson 2/3), mise à jour de la doc.
5. **Sécuriser** : SCA (Dependency-Check/Trivy/Snyk), SBOM, seuils bloquants, SLA de remédiation par criticité (critique < 7 j, haute < 30 j, moyenne < 90 j), gestion des exceptions documentée.
6. **Licences** : vérifier la compatibilité (Apache 2.0, MIT, BSD, EPL, GPL) selon la politique de l'entreprise ; générer un rapport de licences.
7. **Nettoyer** : `dependency:analyze`, supprimer les dépendances inutilisées, mettre à jour les exclusions.

---

## 8. Application au projet `demo-rest-api`

| Dépendance du `pom.xml` | Rôle dans le projet | Mission concrète | Objectif / but |
|---|---|---|---|
| `spring-boot-starter-parent` 4.2.0 | Parent/BOM | Aligne Spring, Hibernate, Jackson, JUnit, etc. | Versions cohérentes, build standard |
| `spring-boot-starter-webmvc` | Starter web MVC | API REST, Tomcat, Jackson 3 | Exposer les 45 endpoints |
| `spring-boot-starter-validation` | Validation | `@Valid` sur les DTO de requête | Rejeter les entrées invalides en 400 ProblemDetail |
| `spring-boot-starter-data-jpa` | Persistance JPA | Repositories, Specifications, pagination/tri, Hibernate | Accéder aux 9 entités PostgreSQL |
| `postgresql` (runtime) | Pilote JDBC | Connexion PostgreSQL 17 | Base de développement et de test |
| `spring-boot-starter-flyway` + `flyway-database-postgresql` | Migrations | Applique `V1__schema_initial.sql` | Schéma versionné + `ddl-auto=validate` |
| `spring-boot-starter-security` | Sécurité | Chaîne de filtres, BCrypt, autorisations | Auth JWT/RBAC, deny by default |
| `jjwt-api` / `jjwt-impl` / `jjwt-jackson` 0.13.0 | JWT | Émission/vérification HS512 | Access tokens 15 min |
| `spring-boot-starter-actuator` | Exploitation | `/actuator/health`, `/actuator/info` | Santé et supervision |
| `springdoc-openapi-starter-webmvc-ui` 3.2.1 | Documentation | Swagger UI / OpenAPI | Documentation interactive en dev |
| `lombok` (optional) | Outillage | Getters/setters/constructeurs/`@Slf4j` | Réduire le boilerplate |
| `spring-boot-starter-data-jpa-test` | Tests | Support JPA test | Tests d'intégration |
| `spring-boot-starter-security-test` | Tests | Utilitaires sécurité | Tester autorisations |
| `spring-boot-starter-webmvc-test` | Tests | MockMvc, JSONPath | Tester les endpoints |

**Ce que le projet n'ajoute pas (et pourquoi) :** MapStruct (mappers manuels explicites), H2 (tests sur PostgreSQL réel), WebFlux (non requis), Spring Cloud (monolithe), Testcontainers (base locale dédiée), Prometheus/OTel (amélioration identifiée dans le fichier 18), Kafka (pas de flux asynchrone).

**Évolutions de dépendances prioritaires (voir fichiers 16 et 18) :** Testcontainers pour la CI, Micrometer Prometheus + OTel, logs JSON, rate limiting (Bucket4j/Redis), `Spring Modulith`/ArchUnit si le domaine grossit, `springdoc` et `jjwt` suivis hors BOM.

---

## 9. Questions pièges & QCM

### 9.1 Questions ouvertes fréquentes

1. **« Pourquoi ne mettez-vous pas de version sur `spring-boot-starter-webmvc` ? »** → Elle est gérée par le BOM hérité du parent Boot ; surcharger casse la cohérence testée.
2. **« Quelle est la différence entre un starter et une dépendance ? »** → Un starter est un agrégateur POM + auto-configuration ; une dépendance est un artefact précis.
3. **« `jjwt-api`, `jjwt-impl`, `jjwt-jackson` : pourquoi trois artefacts et ces scopes ? »** → API en compile pour utiliser les types, implémentation et sérialiseur en runtime selon la doc JJWT ; permet de changer d'implémentation et évite d'exposer les internes.
4. **« Pourquoi `postgresql` en `runtime` ? »** → Le code n'utilise pas les classes du driver, seulement le protocole JDBC au démarrage.
5. **« Pourquoi ne pas tester avec H2 ? »** → Types, contraintes, index, SQL, Flyway et plans d'exécution diffèrent de PostgreSQL ; les tests passeraient à tort.
6. **« À quoi sert `spring-boot-starter-validation` alors que Spring MVC accepte déjà `@Valid` ? »** → `@Valid` vient de Jakarta Validation ; le starter apporte l'implémentation (Hibernate Validator) et l'auto-configuration.
7. **« Pourquoi `open-in-view=false` ? »** → Éviter de garder une session/ connexion ouverte pendant la sérialisation, révéler les N+1 et provoquer des `LazyInitializationException`.
8. **« Quand ajouteriez-vous WebFlux ? »** → Besoin réactif réel (concurrence I/O, streaming), maîtrise Reactor, pas de JDBC bloquant.
9. **« Que vérifiez-vous avant d'ajouter une dépendance ? »** → Besoin, starter officiel, BOM/version, scope, transitives, licence, CVE, alternative interne, coût de maintenance.
10. **« Comment savez-vous qu'une dépendance est vulnérable ? »** → SCA continu, SBOM, veille CVE, Dependabot/Renovate, tests de mise à jour.

### 9.2 QCM (15 questions, corrigé en fin)

1. La version d'une dépendance gérée par le BOM Spring Boot doit être :
   a) toujours écrite explicitement b) omise c) mise en `SNAPSHOT` d) copiée depuis un blog
2. Le scope pour le pilote PostgreSQL est :
   a) compile b) runtime c) test d) provided
3. `spring-boot-starter-webmvc` remplace dans Spring Boot 4 :
   a) `spring-boot-starter-web` b) `spring-boot-starter-rest` c) `spring-boot-starter-webflux` d) rien
4. Le BOM Spring Boot sert à :
   a) générer le code b) aligner les versions des dépendances c) scanner les CVE d) créer les tables
5. Quel starter apporte Hibernate Validator ?
   a) `spring-boot-starter-validation` b) `spring-boot-starter-webmvc` c) `spring-boot-starter-security` d) `spring-boot-starter-actuator`
6. Pour une migration de schéma versionnée, on choisit :
   a) `ddl-auto=update` b) Flyway ou Liquibase c) un script manuel en prod d) `ddl-auto=create-drop`
7. `spring-boot-starter-actuator` en production doit :
   a) exposer tous les endpoints b) exposer le minimum nécessaire c) être supprimé d) être public sans auth
8. `jjwt-impl` et `jjwt-jackson` sont déclarés en scope :
   a) test b) compile c) runtime d) provided
9. Lequel n'est **pas** un avantage de Testcontainers ?
   a) vraie base PostgreSQL en test b) reproductibilité en CI c) suppression des tests unitaires d) même comportement qu'en prod
10. `lombok` est déclaré avec :
   a) `optional=true` b) scope `test` c) scope `provided` obligatoirement d) une version explicite hors BOM
11. Pour une API REST classique avec JPA, le choix par défaut est :
   a) WebFlux + R2DBC b) MVC + Spring Data JPA c) WebFlux + JPA d) GraphQL
12. Lequel n'est pas géré par le BOM Spring Boot (à vérifier et versionner explicitement) ?
   a) Hibernate b) Jackson c) JJWT d) Flyway
13. `dependency:tree` sert à :
   a) lancer les tests b) voir les dépendances directes et transitives c) formater le code d) générer le JAR
14. Ajouter `spring-boot-starter-data-rest` en production :
   a) est recommandé pour toute API b) expose automatiquement les repositories et doit être évité sans cadre c) remplace Spring Security d) supprime les DTO
15. En Spring Boot 4, les starters de test sont :
   a) un seul starter obligatoire b) modulaires par technologie (`webmvc-test`, `data-jpa-test`, `security-test`…) c) supprimés d) réservés à WebFlux

**Corrigé :** 1-b ; 2-b ; 3-a ; 4-b ; 5-a ; 6-b ; 7-b ; 8-c ; 9-c ; 10-a ; 11-b ; 12-c ; 13-b ; 14-b ; 15-b.

---

## 10. Checklist finale « création de projet & dépendances »

- [ ] Je sais générer un projet avec Initializr (web ou CLI) et expliquer chaque fichier généré.
- [ ] Je sais à quoi servent le parent, le BOM, un starter, un scope, `optional` et une exclusion.
- [ ] Je choisis `webmvc` vs `webflux` et `data-jpa` vs `data-r2dbc` selon le besoin, pas par mode.
- [ ] Je ne mets jamais de version sur une dépendance gérée par le BOM ; je versionne les hors-BOM dans `<properties>`.
- [ ] Je sais nommer et expliquer le rôle, la mission et l'objectif de chaque dépendance de mon `pom.xml`.
- [ ] Je vérifie les transitives (`dependency:tree`) et les conflits Jackson 2/3.
- [ ] Je configure Flyway + `ddl-auto=validate` + `open-in-view=false`.
- [ ] Je protège les secrets (env/coffre), je valide la config au démarrage.
- [ ] Je teste sur une vraie base (Testcontainers ou PostgreSQL de test) et je teste la sécurité.
- [ ] Je rends le projet observable (Actuator minimal, logs corrélés, métriques/traces) et livrable (Docker non-root, CI, scans).
- [ ] Je documente les dépendances, les décisions (ADR) et la dette technique.

> Pour la partie publication du dossier sur GitHub, voir la section « Publier ce dossier sur GitHub » du [`00-guide-du-dossier.md`](00-guide-du-dossier.md).
