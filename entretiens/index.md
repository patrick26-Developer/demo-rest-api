---
title: Accueil
description: >-
  Dossier complet de préparation aux entretiens Spring Boot, architecture
  logicielle, sécurité et audit des systèmes d'information : fondamentaux,
  bonnes pratiques, création de projet, dépendances, scénarios, QCM et cas
  pratiques.
hide:
  - toc
---

<section class="hero" markdown="1">
<p class="hero__eyebrow">Dossier de préparation aux entretiens</p>

# Spring Boot, architecture et audit SI

<p class="hero__lead">
Un dossier structuré, en français, pour préparer les entretiens techniques et RH
des postes Java / Spring Boot jusqu'aux rôles d'architecte logiciel et d'auditeur
senior des systèmes d'information. Fondamentaux, bonnes pratiques, guide de création
de projet, catalogue des dépendances, scénarios, QCM et cas pratiques — avec un projet
réel à défendre.
</p>

<div class="hero__actions" markdown="1">
[Plan de révision sur 7 jours](13-revision-express.md){ .md-button .md-button--primary }
[Explorer les 19 modules](#les-modules){ .md-button }
</div>
</section>

<div class="stats" aria-label="Chiffres clés du dossier">
  <div class="stat"><span class="stat__value">19</span><span class="stat__label">modules thématiques</span></div>
  <div class="stat"><span class="stat__value">135</span><span class="stat__label">QCM corrigés</span></div>
  <div class="stat"><span class="stat__value">5</span><span class="stat__label">niveaux couverts</span></div>
  <div class="stat"><span class="stat__value">68</span><span class="stat__label">tests dans le projet</span></div>
</div>

Ce dossier s'adresse aux développeurs juniors, confirmés, tech leads, architectes et
auditeurs. Chaque module suit la même méthode : définitions, mécanismes, exemples
concrets, pièges et questions d'entretien. Le [guide du dossier](00-guide-du-dossier.md) détaille
le sommaire, les parcours et les conseils d'utilisation.

## Par où commencer

<div class="start-grid" markdown="1">

<div class="start-card" markdown="1">
<p class="start-card__step">Étape 1</p>

### Faire le point

Lisez le plan de révision sur 7 jours et les fiches express pour identifier vos points forts et vos lacunes.

[Plan de révision et fiches express →](13-revision-express.md)
</div>

<div class="start-card" markdown="1">
<p class="start-card__step">Étape 2</p>

### Maîtriser les fondamentaux

IoC, Spring MVC, JPA/Hibernate, transactions, sécurité JWT : un module par thème, avec réponses détaillées et pièges classiques.

[Commencer par Spring Boot →](01-spring-boot-fondamentaux.md)
</div>

<div class="start-card" markdown="1">
<p class="start-card__step">Étape 3</p>

### Créer un projet propre

Générez avec Spring Initializr, structurez, sécurisez, testez et livrez. Catalogue des dépendances avec rôle, mission et objectif.

[Créer un projet & choisir ses dépendances →](19-creation-projet-springboot-dependances.md)
</div>

<div class="start-card" markdown="1">
<p class="start-card__step">Étape 4</p>

### S'entraîner et viser senior

QCM corrigés, scénarios de system design, cas pratiques d'architecture, d'audit et de due diligence.

[QCM d'entraînement →](14-annales-qcm-et-corriges.md) · [Cas pratiques →](18-cas-pratiques-architecte-auditeur.md)
</div>

</div>

## Parcours par niveau

| Niveau visé | Modules prioritaires | Objectif d'entretien |
|---|---|---|
| **Junior / débutant** | [19](19-creation-projet-springboot-dependances.md), [01](01-spring-boot-fondamentaux.md), [02](02-spring-web-rest-api.md), [08](08-java-concurrence-architecture.md), [13](13-revision-express.md), [14](14-annales-qcm-et-corriges.md), [15](15-entretien-rh-et-comportemental.md) | Créer un projet propre et justifier ses dépendances ; répondre juste sur le socle Spring Boot, MVC, JPA et sécurité ; être solide en RH. |
| **Confirmé** | [03](03-spring-data-jpa-hibernate.md), [04](04-spring-security-jwt.md), [05](05-spring-ecosystem.md), [08](08-java-concurrence-architecture.md), [09](09-tests-devops-observabilite.md), [10](10-projet-demo-rest-api.md) | Maîtriser les mécanismes et les pièges (N+1, `@Transactional`, JWT/refresh) ; défendre son projet avec des arguments concrets. |
| **Senior / Tech Lead** | [06](06-microservices-architecture.md), [07](07-spring-cloud-resilience-messaging.md), [09](09-tests-devops-observabilite.md), [10](10-projet-demo-rest-api.md), [11](11-scenarios-pratiques-system-design.md), [12](12-questions-pieges-comparaisons.md), [16](16-architecte-logiciel-senior.md) | Concevoir, arbitrer des compromis, encadrer, parler exploitation, dette technique et architecture système. |
| **Architecte logiciel senior** | [16](16-architecte-logiciel-senior.md), [06](06-microservices-architecture.md), [18](18-cas-pratiques-architecte-auditeur.md), [11](11-scenarios-pratiques-system-design.md), [09](09-tests-devops-observabilite.md) | Partir des exigences mesurables, comparer les options, documenter (ADR, ATAM, C4) et gouverner l'architecture. |
| **Auditeur senior SI** | [17](17-audit-senior-systemes-information.md), [18](18-cas-pratiques-architecte-auditeur.md), [04](04-spring-security-jwt.md), [09](09-tests-devops-observabilite.md), [12](12-questions-pieges-comparaisons.md) | Cadrer, tester des contrôles, collecter des preuves, rédiger des constats 5C ; référentiels ISO 27001, SOC 2, RGPD, ASVS, NIS2/DORA. |

## Les 19 modules {#les-modules}

### Fondamentaux Spring & Java

| # | Module | Contenu clé |
|---|---|---|
| 01 | [Spring Boot — fondamentaux](01-spring-boot-fondamentaux.md) | IoC/DI, beans, scopes, cycle de vie, auto-configuration, starters, profils, configuration, Actuator, AOP, événements. |
| 02 | [Spring Web & API REST](02-spring-web-rest-api.md) | DispatcherServlet, validation, erreurs RFC 9457, filtres, CORS, pagination, upload, versions, MVC vs WebFlux, RestClient/WebClient. |
| 03 | [Spring Data JPA, Hibernate & SQL](03-spring-data-jpa-hibernate.md) | Entités, relations, N+1, transactions, propagation, isolation, verrous, cache, HikariCP, Flyway, index, SQL utile. |
| 04 | [Spring Security, JWT & sécurité](04-spring-security-jwt.md) | Chaîne de filtres, JWT/refresh, OAuth2/OIDC, CORS/CSRF, RBAC/ABAC, OWASP Top 10, secrets, sécurité microservices. |
| 08 | [Java, concurrence & design](08-java-concurrence-architecture.md) | Java 8→25, collections, streams, JVM/GC, threads, virtual threads, `CompletableFuture`, SOLID, design patterns, hexagonal/DDD. |

### Écosystème & architecture

| # | Module | Contenu clé |
|---|---|---|
| 05 | [Écosystème Spring](05-spring-ecosystem.md) | Spring Data, Batch, Integration, Events, Cache, Session, Modulith, Kafka/AMQP, GraphQL, WebFlux, AI, Vault. |
| 06 | [Microservices & architecture distribuée](06-microservices-architecture.md) | Monolithe vs microservices, DDD, communication sync/async, Saga, outbox, CQRS, event sourcing, résilience, Kafka/RabbitMQ, K8s, 12-factor. |
| 07 | [Spring Cloud, résilience & messaging](07-spring-cloud-resilience-messaging.md) | Eureka, Config, Gateway, OpenFeign, LoadBalancer, Resilience4j, Micrometer Tracing, Spring Kafka/AMQP, ShedLock/Quartz. |

### Projet, pratique & entretien

| # | Module | Contenu clé |
|---|---|---|
| 09 | [Tests, DevOps & observabilité](09-tests-devops-observabilite.md) | JUnit 5, Mockito, slices, Testcontainers, MockMvc, TDD, Maven/Gradle, CI/CD, Docker, Kubernetes, logs/metrics/traces, debug prod. |
| 10 | [Défendre demo-rest-api](10-projet-demo-rest-api.md) | Pitch 2 min, choix techniques, sécurité, erreurs, fichiers, commandes, tests, limites et évolutions, questions pièges sur le projet. |
| 11 | [Scénarios pratiques & system design](11-scenarios-pratiques-system-design.md) | URL shortener, e-commerce, notifications, rate limiter, upload, debugging prod, exercices SQL corrigés, code à écrire. |
| 12 | [Comparaisons, pièges & « que retourne ce code ? »](12-questions-pieges-comparaisons.md) | Tableaux comparatifs, vrai/faux corrigé, questions pièges classiques et exercices de lecture de code. |
| 13 | [Révision express & plan 7 jours](13-revision-express.md) | Plan de révision, top 60 réponses en une phrase, flashcards, checklist veille, déroulé d'un entretien. |
| 14 | [QCM d'entraînement — 60 questions](14-annales-qcm-et-corriges.md) | 60 questions à choix multiples avec corrigé expliqué. |
| 15 | [Entretien RH & comportemental](15-entretien-rh-et-comportemental.md) | Parlez-moi de vous, forces/faiblesses, méthode STAR, salaire, questions au recruteur, relance, négociation. |
| 19 | [Créer un projet Spring Boot & dépendances](19-creation-projet-springboot-dependances.md) | Guide pas à pas : Initializr, structure, configuration, Flyway, API, sécurité, tests, observabilité, Docker, CI/CD, docs. Catalogue des dépendances avec rôle, mission, objectif/but et pièges ; packs par type de projet ; QCM 15 questions. |

### Architecte & audit senior

| # | Module | Contenu clé |
|---|---|---|
| 16 | [Architecte logiciel senior](16-architecte-logiciel-senior.md) | Attributs de qualité mesurables, ASR, C4/4+1/arc42, ADR, ATAM, ArchUnit, DDD stratégique, styles et évolution, legacy/strangler, résilience, sécurité par conception, FinOps, Green IT, gouvernance, QCM 20 questions. |
| 17 | [Audit senior des systèmes d'information](17-audit-senior-systemes-information.md) | Risque, contrôle interne, COSO/COBIT/ITIL, ISO 27001, SOC 2, RGPD, PCI DSS, SOX, NIS2, DORA, NIST, OWASP ASVS/SAMM, SLSA, preuves et échantillonnage, constats, éthique, QCM 20 questions. |
| 18 | [Cas pratiques architecte & auditeur](18-cas-pratiques-architecte-auditeur.md) | Revue d'architecture de `demo-rest-api` (14 findings), threat model STRIDE, audit de sécurité (30 contrôles, 8 constats 5C), programme d'audit, due diligence, 8 scénarios, exercices corrigés, QCM 20 questions. |

## Cloner et lancer le projet {#cloner-le-projet}

Le dossier s'appuie sur un projet réel : **`demo-rest-api`**, une API REST Spring Boot 4.2.0 / Java 25 / PostgreSQL 17 — CRUD, recherche, filtres, tri, pagination, upload d'images, sécurité JWT/RBAC, erreurs RFC 9457, migrations Flyway, 45 endpoints et 68 tests. Le dépôt est public.

```bash
git clone https://github.com/patrick26-Developer/demo-rest-api.git
cd demo-rest-api
```

### Prérequis

- **JDK 25 ou supérieur** ;
- **PostgreSQL 17** démarré sur `localhost:5432` ;
- deux bases de données : `demo_rest_api` (développement) et `demo_rest_api_test` (tests d'intégration) ;
- un fichier `.env` à la racine du projet (jamais commité).

```sql
CREATE DATABASE demo_rest_api;
CREATE DATABASE demo_rest_api_test;
```

```properties
DB_URL=jdbc:postgresql://localhost:5432/demo_rest_api
DB_USER=postgres
DB_PASSWORD=<mot_de_passe_postgresql>
# Clé HMAC encodée en Base64 (512 bits conseillés pour HS512) : openssl rand -base64 64
JWT_SECRET=<cle_base64>
```

### Lancer l'application et les tests

```powershell
# Profil dev par défaut (SQL affiché, Swagger actif, seed idempotent)
.\mvnw.cmd spring-boot:run

# Suite complète : 68 tests (base demo_rest_api_test)
.\mvnw.cmd test
```

Sous Linux ou macOS, remplacer `.\mvnw.cmd` par `./mvnw`.

| Accès | URL |
|---|---|
| Console Swagger UI (profil `dev`) | `http://localhost:8080/swagger-ui.html` |
| Santé de l'application | `http://localhost:8080/actuator/health` |
| Contrat OpenAPI JSON | `http://localhost:8080/v3/api-docs` |

!!! note "Comptes de démonstration (profil `dev` uniquement)"
    `admin@degrace.dev` / `Admin@123!` (rôle `ADMIN`). Ces comptes ne sont jamais créés en profil `prod`.

### Ressources du projet

- [README du projet](https://github.com/patrick26-Developer/demo-rest-api#readme) — présentation, prérequis, endpoints, profils, comptes de démonstration ;
- [Documentation technique](https://github.com/patrick26-Developer/demo-rest-api/tree/main/docs) — architecture, sécurité, erreurs, dépendances, tests, modélisation UML ;
- [Module 10 — Défendre le projet](10-projet-demo-rest-api.md) et [Module 19 — Créer un projet Spring Boot & dépendances](19-creation-projet-springboot-dependances.md).
