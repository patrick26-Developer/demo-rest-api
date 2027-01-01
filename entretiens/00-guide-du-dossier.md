# Dossier de préparation aux entretiens — Spring Boot & écosystème

> Objectif : te préparer aux entretiens techniques (et RH) pour des postes **Développeur / Ingénieur Java Spring Boot**, **Tech Lead / Architecte logiciel senior** et **Auditeur senior des systèmes d'information**, y compris dans des contextes **microservices**.
> Tout est en français, organisé par thème, avec **questions fréquentes + réponses détaillées + pièges + relances**.
> Les exemples renvoient souvent à ton projet `demo-rest-api` (Spring Boot 4.2, Java 25, PostgreSQL 17, JWT/RBAC, Flyway) pour que tu puisses **défendre ton projet** avec des arguments concrets.
> Les fichiers **16 à 18** couvrent explicitement le niveau **architecte logiciel senior** et **auditeur senior** (méthodes, référentiels, cas pratiques et corrigés).

---

## Comment utiliser ce dossier

1. **Lis d'abord le fichier 13** (`13-revision-express.md`) pour voir le plan de révision sur 7 jours et les fiches ultra-courtes.
2. **Travaille thème par thème** (fichiers 01 à 09) : réponds à voix haute avant de lire la réponse.
3. **Prépare ton projet** avec le fichier 10 : c'est ce que le recruteur creusera le plus.
4. **Entraîne-toi sur les scénarios** (fichier 11) et les **comparaisons / pièges** (fichier 12).
5. **Teste-toi** avec le QCM (fichier 14), puis prépare les questions RH (fichier 15).
6. **Vise architecte / auditeur senior** avec les fichiers 16 (architecture), 17 (audit SI) et 18 (cas pratiques corrigés sur le projet et en entreprise).
7. La veille : relis uniquement les fichiers 12 et 13 + le pitch projet (et 18 pour un poste architecte/auditeur).

> Conseil : ne récite pas. Pour chaque question, retiens **la réponse en 2 phrases** puis **un exemple concret** (projet ou expérience). Les recruteurs détectent le par-cœur ; ils valorisent la compréhension, les compromis (*trade-offs*) et les exemples vécus.

---

## Sommaire

| Fichier | Sujet | Contenu clé |
|---|---|---|
| [`01-spring-boot-fondamentaux.md`](01-spring-boot-fondamentaux.md) | Spring Boot — fondamentaux | IoC/DI, beans, scopes, cycle de vie, auto-configuration, starters, profils, configuration, Actuator, AOP, événements, démarrage, pièges |
| [`02-spring-web-rest-api.md`](02-spring-web-rest-api.md) | Spring Web & API REST | DispatcherServlet, annotations, validation, erreurs RFC 9457, filtres, CORS, pagination, upload, versions, REST best practices, MVC vs WebFlux, RestClient/WebClient |
| [`03-spring-data-jpa-hibernate.md`](03-spring-data-jpa-hibernate.md) | Persistance & SQL | JPA/Hibernate/Spring Data, états d'entité, relations, N+1, transactions, propagation, isolation, verrous, cache, HikariCP, Flyway, index, SQL utile |
| [`04-spring-security-jwt.md`](04-spring-security-jwt.md) | Sécurité applicative | Filtres, authentification, autorisation, JWT, refresh tokens, OAuth2/OIDC, CORS/CSRF, RBAC/ABAC, OWASP Top 10, secrets, sécurité microservices |
| [`05-spring-ecosystem.md`](05-spring-ecosystem.md) | Écosystème Spring | Spring Data, Batch, Integration, Events, Cache, Session, Modulith, Kafka/AMQP, GraphQL, WebFlux, HATEOAS, REST Docs, AI, Vault, etc. |
| [`06-microservices-architecture.md`](06-microservices-architecture.md) | Microservices & architecture | Monolithe vs microservices, DDD, communication sync/async, Saga, outbox, CQRS, event sourcing, résilience, Kafka/RabbitMQ, K8s, 12-factor, design d'architecture |
| [`07-spring-cloud-resilience-messaging.md`](07-spring-cloud-resilience-messaging.md) | Spring Cloud, résilience, messaging | Eureka, Config, Gateway, OpenFeign, LoadBalancer, Resilience4j, Micrometer Tracing, Spring Kafka/AMQP, ShedLock/Quartz |
| [`08-java-concurrence-architecture.md`](08-java-concurrence-architecture.md) | Java, concurrence, design | Java 8→25, collections, streams, HashMap, JVM/GC, threads, virtual threads, CompletableFuture, SOLID, design patterns, architecture hexagonale/DDD |
| [`09-tests-devops-observabilite.md`](09-tests-devops-observabilite.md) | Tests, qualité, DevOps, observabilité | JUnit 5, Mockito, slices, Testcontainers, MockMvc, TDD, Maven/Gradle, CI/CD, Docker, Kubernetes, logs/metrics/traces, debug prod |
| [`10-projet-demo-rest-api.md`](10-projet-demo-rest-api.md) | Défense de ton projet | Pitch 2 min, choix techniques, sécurité, erreurs, fichiers, commandes, tests, limites et évolutions, questions pièges sur ton projet |
| [`11-scenarios-pratiques-system-design.md`](11-scenarios-pratiques-system-design.md) | Scénarios pratiques & system design | URL shortener, e-commerce, notifications, rate limiter, upload, debugging prod, exercices SQL corrigés, code à écrire |
| [`12-questions-pieges-comparaisons.md`](12-questions-pieges-comparaisons.md) | Comparaisons & pièges | Tableaux comparatifs, vrai/faux corrigé, « que retourne ce code ? », questions pièges classiques |
| [`13-revision-express.md`](13-revision-express.md) | Révision express | Plan 7 jours, top 60 réponses en une phrase, flashcards, checklist veille, déroulé d'un entretien |
| [`14-annales-qcm-et-corriges.md`](14-annales-qcm-et-corriges.md) | QCM d'entraînement | 60 questions à choix multiples avec corrigé expliqué |
| [`15-entretien-rh-et-comportemental.md`](15-entretien-rh-et-comportemental.md) | Entretien RH & comportemental | Parlez-moi de vous, forces/faiblesses, STAR, salaire, questions au recruteur, relance, négociation |
| [`16-architecte-logiciel-senior.md`](16-architecte-logiciel-senior.md) | Architecte logiciel senior | Attributs de qualité mesurables, ASR, C4/4+1/arc42, ADR, ATAM, ArchUnit, DDD stratégique, styles et évolution, legacy/strangler, résilience, sécurité par conception, FinOps, Green IT, multi-tenant, Team Topologies, gouvernance, dette, QCM 20 questions |
| [`17-audit-senior-systemes-information.md`](17-audit-senior-systemes-information.md) | Audit senior des SI | Risque/menace/vulnérabilité, contrôle interne, COSO/COBIT/ITIL, ISO 27001, SOC 2, RGPD, PCI DSS, SOX, NIS2, DORA, NIST, OWASP ASVS/SAMM, SLSA, audit de code vs pentest, preuves et échantillonnage, accès/changements/incidents/continuité, rapport et constats, suivi, éthique, QCM 20 questions |
| [`18-cas-pratiques-architecte-auditeur.md`](18-cas-pratiques-architecte-auditeur.md) | Cas pratiques architecte & auditeur | Revue d'architecture de `demo-rest-api` (14 findings, matrice de risques, plan 180 jours, ATAM léger), threat model STRIDE, audit de sécurité (30 contrôles, 8 constats 5C), programme d'audit annuel, due diligence, 8 scénarios d'audit/incident, 8 exercices corrigés, QCM 20 questions |
| [`19-creation-projet-springboot-dependances.md`](19-creation-projet-springboot-dependances.md) | Créer un projet Spring Boot & dépendances | Guide pas à pas (Initializr, structure, config, Flyway, API, sécurité, tests, observabilité, Docker, CI/CD, docs), bonnes pratiques, BOM/scopes/transitives, catalogue des dépendances avec rôle, mission, objectif/but, packs par type de projet, application à `demo-rest-api`, QCM |

---

## Guide pas à pas : créer un projet Spring Boot et choisir ses dépendances

Le fichier **[`19-creation-projet-springboot-dependances.md`](19-creation-projet-springboot-dependances.md)** est conçu comme une recette à suivre dans l'ordre :

1. **Cadrer** le besoin (type d'application, base, sécurité, déploiement).
2. **Générer** avec Spring Initializr (web, CLI ou IDE).
3. **Vérifier** la structure, lancer le premier `mvnw clean verify`, initialiser Git + README + `.env.example`.
4. **Configurer** `application.yml`, profils et `@ConfigurationProperties` validé.
5. **Structurer** les packages par domaine et les couches (contrôleur fin, service transactionnel, repository, DTO records, mapper).
6. **Poser la base** : Flyway, `ddl-auto=validate`, `open-in-view=false`.
7. **Construire l'API** : validation, ProblemDetail RFC 9457, pagination/tri bornés, OpenAPI.
8. **Sécuriser** : SecurityFilterChain stateless, BCrypt, `@PreAuthorize`, secrets hors dépôt.
9. **Tester** : pyramide, intégration sur PostgreSQL réel/Testcontainers, cas limites et sécurité.
10. **Observer et livrer** : Actuator minimal, logs corrélés, métriques/traces, Docker non-root, CI/CD, Dependabot, docs/ADR.

Pour chaque dépendance, le fichier donne **rôle, mission, objectif/but, quand l'utiliser et pièges**, plus des **packs prêts à l'emploi** (API REST, production-ready, microservice, réactif, batch, messagerie, web SSR, OAuth2, tests/qualité) et la **procédure en 8 étapes avant d'ajouter une dépendance**.

---

## Parcours par niveau

| Niveau visé | Fichiers prioritaires | Objectif d'entretien |
|---|---|---|
| **Junior / débutant** | 19, 01, 02, 08 (bases Java), 13, 14, 15 | Savoir créer un projet propre et justifier ses dépendances ; répondre juste sur le socle Spring Boot, MVC, JPA, sécurité ; être propre en RH |
| **Confirmé** | 03, 04, 05, 08, 09, 10 | Maîtriser les mécanismes, les pièges (N+1, `@Transactional`, JWT/refresh), défendre son projet |
| **Senior / Tech Lead** | 06, 07, 09, 10, 11, 12 + 16 | Concevoir, arbitrer des compromis, encadrer, parler exploitation, dette, système |
| **Architecte logiciel senior** | 06, 16, 18 + 11, 09 | Partir des exigences mesurables, comparer les options, documenter (ADR/ATAM/C4), gouverner, anticiper pannes, coûts, organisation |
| **Auditeur senior SI / sécurité** | 04, 09, 17, 18 + 12 | Cadrer, tester des contrôles, collecter des preuves, rédiger des constats 5C, référentiels (ISO 27001, SOC 2, RGPD, ASVS, NIS2/DORA), suivi des plans d'action |
| **Architecte + audit (profil hybride)** | 16 + 17 + 18 (tout), 10, 04, 09 | Révise d'abord 16–17, puis entraîne-toi avec les cas et QCM du 18 |

---

## Les 10 réflexes qui font la différence en entretien

1. **Structurer** : réponse courte (définition) → mécanisme → exemple concret → limite/compromis.
2. **Dire « ça dépend » avec le critère** : « ça dépend du besoin de cohérence, de latence et d'équipe ; ici je choisirais… parce que… ».
3. **Relier au projet** : dès que possible, illustre avec `demo-rest-api` (JWT + rotation, Flyway + validate, ProblemDetail, tests d'intégration PostgreSQL).
4. **Assumer les compromis** : aucun choix n'est parfait. Un JWT court + refresh révocable a un coût (rechargement utilisateur en base) mais un bénéfice (révocation immédiate).
5. **Ne jamais inventer** : si tu ne sais pas, dis ce que tu sais, comment tu le vérifierais, et propose une piste.
6. **Parler sécurité par défaut** : validation des entrées, moindre privilège, secrets hors dépôt, pas de fuite technique dans les erreurs.
7. **Parler tests** : pyramide, tests d'intégration sur vraie base, cas limites, ce que tu ne mockes pas.
8. **Parler observabilité** : logs corrélés (`X-Request-Id`/MDC), métriques Actuator/Micrometer, traces distribuées.
9. **Connaître les pièges du framework** : auto-invocation `@Transactional`, proxy CGLIB, N+1, OSIV, CSRF/CORS, `ddl-auto=update` en prod.
10. **Poser des questions** : sur l'équipe, le Legacy, les pratiques de test, le déploiement, la dette technique. Un entretien est bidirectionnel.

---

## Parcours conseillé sur 7 jours (2 h/jour)

| Jour | Fichiers | Focus |
|---|---|---|
| J1 | 01 + 02 | Spring Boot core, auto-config, beans, Spring MVC, REST, erreurs |
| J2 | 03 + 04 | JPA/Hibernate/transactions + Spring Security/JWT (le duo le plus demandé) |
| J3 | 05 + 07 | Écosystème Spring + Spring Cloud & messaging |
| J4 | 06 | Microservices, architecture, événements, résilience, system design |
| J5 | 08 + 09 | Java/concurrence + tests/DevOps/observabilité |
| J6 | 10 + 11 | Défense de ton projet + scénarios pratiques et SQL |
| J7 | 12 + 13 + 14 | Comparaisons, pièges, fiches express, QCM, simulation orale chronométrée |

> Prévois aussi **30 min/jour à voix haute** : explique un sujet à un « recruteur imaginaire » sans regarder les notes (technique Feynman).

### Extension architecte / auditeur (J+1 à J+3)

| Jour | Fichiers | Focus |
|---|---|---|
| J+1 | 16 | Architecte : attributs de qualité mesurables, ADR, ATAM, C4, styles, DDD stratégique, résilience, FinOps, gouvernance, QCM |
| J+2 | 17 | Audit SI : concepts de risque, contrôle interne, référentiels (ISO 27001, SOC 2, RGPD, NIS2/DORA, ASVS, SLSA), contrôles par domaine, preuves, constats, reporting, éthique, QCM |
| J+3 | 18 + 10 | Cas pratiques : revue d'architecture et threat model STRIDE de `demo-rest-api`, audit de sécurité et constats 5C, programme d'audit, due diligence, scénarios d'incident, exercices corrigés, QCM final |

> Le fichier **19** se travaille en parallèle des fichiers 01–03 : c'est la mise en pratique « création de projet et dépendances » (à refaire une fois de zéro depuis Spring Initializr comme exercice).

---

## Arborescence

```text
entretiens/
├── index.md                      # Accueil du site de documentation
├── 00-guide-du-dossier.md        # Ce guide
├── 01-spring-boot-fondamentaux.md
├── 02-spring-web-rest-api.md
├── 03-spring-data-jpa-hibernate.md
├── 04-spring-security-jwt.md
├── 05-spring-ecosystem.md
├── 06-microservices-architecture.md
├── 07-spring-cloud-resilience-messaging.md
├── 08-java-concurrence-architecture.md
├── 09-tests-devops-observabilite.md
├── 10-projet-demo-rest-api.md
├── 11-scenarios-pratiques-system-design.md
├── 12-questions-pieges-comparaisons.md
├── 13-revision-express.md
├── 14-annales-qcm-et-corriges.md
├── 15-entretien-rh-et-comportemental.md
├── 16-architecte-logiciel-senior.md
├── 17-audit-senior-systemes-information.md
├── 18-cas-pratiques-architecte-auditeur.md
└── 19-creation-projet-springboot-dependances.md
```

---

## Publier ce dossier et son site sur GitHub — pas à pas

Le site est construit avec **MkDocs Material** (`mkdocs.yml`, `requirements-docs.txt`) et déployé automatiquement sur **GitHub Pages** par le workflow `.github/workflows/pages.yml` à chaque push sur `main`.

1. **Vérifier l'état du dépôt** : `git status` (aucun `.env` ni secret dans les fichiers suivis).
2. **Ajouter les fichiers** : `git add entretiens mkdocs.yml requirements-docs.txt .github/workflows/pages.yml .gitignore README.md`
3. **Relire ce qui sera commité** : `git diff --cached --stat`
4. **Commiter** : `git commit -m "docs: site public MkDocs Material du dossier d'entretiens"`
5. **Rendre le dépôt public** (nécessaire pour GitHub Pages gratuit et pour que tout le monde puisse cloner le projet) :
   ```powershell
   gh repo edit patrick26-Developer/demo-rest-api --visibility public --accept-visibility-change-consequences
   ```
6. **Activer GitHub Pages en mode GitHub Actions** (une seule fois) :
   ```powershell
   gh api -X POST repos/patrick26-Developer/demo-rest-api/pages -f build_type=workflow
   ```
   (Équivalent dans l'interface : *Settings → Pages → Build and deployment → Source : GitHub Actions*.)
7. **Pousser sur `main`** : `git push origin main` — le workflow construit le site (`mkdocs build --strict`) et le déploie.
8. **Suivre le déploiement et vérifier** :
   ```powershell
   gh run list --workflow pages.yml
   gh run watch
   ```
   Site public : **https://patrick26-developer.github.io/demo-rest-api/**

Pour prévisualiser localement :

```powershell
python -m venv .venv-docs
.\.venv-docs\Scripts\python.exe -m pip install -r requirements-docs.txt
.\.venv-docs\Scripts\python.exe -m mkdocs serve
```

> **Règles d'hygiène :** ne jamais pousser `.env`, secrets, clés privées ou données personnelles ; relire `git diff --cached` avant chaque commit ; commiter des messages explicites (Conventional Commits : `docs:`, `feat:`, `fix:`, `chore:`…). Le dossier `site/` généré par MkDocs est ignoré par Git (`.gitignore`).

Bon courage — et bonne préparation !
