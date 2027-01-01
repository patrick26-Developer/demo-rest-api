# demo-rest-api

> **API REST de référence** construite avec **Spring Boot 4.2.0**, **Java 25** et **PostgreSQL 17**.
> CRUD complet, recherche, filtres, tri et pagination, upload/download d'images, comptes
> utilisateurs / rôles / permissions (JWT + RBAC), erreurs normalisées **RFC 9457**, seed
> idempotent, migrations **Flyway** et tests d'intégration sur base dédiée.

Dernière mise à jour : 20 décembre 2026.

> **Site public du dossier de préparation aux entretiens :** [patrick26-developer.github.io/demo-rest-api](https://patrick26-developer.github.io/demo-rest-api/) — 19 modules (Spring Boot, architecture, audit SI), guide de création de projet, catalogue des dépendances, 135 QCM corrigés et cas pratiques.

---

## 1. Ce que fait l'API (vue d'ensemble)

| Domaine | Ce qui est fourni | Préfixe |
|---|---|---|
| **Articles** | CRUD, recherche, filtres (catégorie, prix, stock), tri, pagination, image principale (upload / remplacement / suppression) | `/api/v1/articles` |
| **Clients** | CRUD, recherche multi-champs, filtre VIP, tri, pagination, garde-fou si le client possède des commandes | `/api/v1/clients` |
| **Commandes** | CRUD, cycle de vie en 6 statuts (machine à états), réservation et restauration du stock, prix unitaire historisé, référence `CMD-AAAA-NNNNNN`, filtres (statut, client, période) | `/api/v1/commandes` |
| **Fichiers** | Upload d'images (JPEG, PNG, GIF, WEBP — 5 Mo max) avec détection du type réel (*magic bytes*), métadonnées, affichage `inline`, téléchargement `attachment`, liste/recherche/filtre, suppression | `/api/v1/fichiers` |
| **Authentification** | Inscription publique (rôle `LECTEUR`), connexion, jeton d'accès JWT (HS512) + jeton de rafraîchissement opaque haché, rotation, détection de réutilisation, déconnexion, profil, changement de mot de passe | `/api/v1/auth` |
| **Administration** | Utilisateurs (CRUD, rôles, activation, réinitialisation de mot de passe), rôles et permissions en lecture | `/api/v1/utilisateurs`, `/api/v1/roles`, `/api/v1/permissions` |
| **Observabilité** | Accueil JSON, santé Actuator, Swagger UI / OpenAPI (profil `dev`), identifiant de corrélation `X-Request-Id` | `/`, `/actuator/health`, `/swagger-ui.html` |

**45 endpoints HTTP** (41 applicatifs + 4 d'infrastructure), tous documentés dans [`docs/api-endpoints.md`](docs/api-endpoints.md)
et dans Swagger UI.

### Rôles et permissions (RBAC)

| Rôle | Permissions | Usage |
|---|---|---|
| `ADMIN` | 19 / 19 | Accès complet, y compris la gestion des utilisateurs, rôles et permissions |
| `GESTIONNAIRE` | 17 / 19 (tout sauf `UTILISATEUR_*`) | Catalogue, clients, commandes, fichiers, consultation des rôles et permissions |
| `LECTEUR` | 4 / 19 (`*_READ` articles, clients, commandes, fichiers) | Consultation seule ; **rôle par défaut** à l'inscription publique |

Le contrôle fin se fait par `@PreAuthorize("hasAuthority('...')")` sur chaque méthode de
contrôleur. Détail complet : [`docs/securite.md`](docs/securite.md).

---

## 2. Pile technique

| Composant | Version | Rôle |
|---|---|---|
| Java | cible 25 (exécuté et validé sur JDK 26.0.1) | Langage |
| Spring Boot | 4.2.0 (Spring Framework 7.1.0, Spring Security 7.2.0) | Socle applicatif |
| Hibernate ORM | 7.4.15 | Persistance JPA (`ddl-auto=validate`) |
| Jackson | 3.1.8 (`tools.jackson`) | Sérialisation JSON |
| PostgreSQL | 17 | Base de données |
| Flyway | `V1__schema_initial.sql` | Source de vérité du schéma |
| JJWT | 0.13.0 | Jetons JWT (HS512) |
| Springdoc OpenAPI | 3.2.1 | Swagger UI / contrat OpenAPI |
| Maven Wrapper | 3.10.3 (`mvnw.cmd`) | Construction reproductible |
| Lombok | version du BOM Spring Boot | Réduction du code répétitif |
| Tests | Spring Boot Test 4 (`MockMvc`), JUnit 5, AssertJ, Hamcrest | 68 tests d'intégration et unitaires |

Détail des dépendances et de leur juste-utilisation : [`docs/dependances.md`](docs/dependances.md).

---

## 3. Démarrage rapide

### 3.1 Prérequis

1. **JDK 25 ou supérieur** (`java -version`).
2. **PostgreSQL 17** démarré sur `localhost:5432`.
3. Deux bases de données :
   - `demo_rest_api` (développement, migration et seed de démonstration) ;
   - `demo_rest_api_test` (tests d'intégration, recréable à volonté).
4. Un fichier **`.env`** à la racine du projet (jamais commité, ignoré par `.gitignore`).

### 3.2 Créer les bases et le fichier `.env`

```sql
-- À exécuter avec psql en tant que superutilisateur
CREATE DATABASE demo_rest_api;
CREATE DATABASE demo_rest_api_test;
```

Modèle de `.env` (adapter les valeurs, ne jamais les partager) :

```properties
DB_URL=jdbc:postgresql://localhost:5432/demo_rest_api
DB_USER=postgres
DB_PASSWORD=<mot de passe PostgreSQL>
# Clé HMAC encodée en Base64, au moins 256 bits (512 bits conseillés pour HS512) :
#   openssl rand -base64 64
JWT_SECRET=<clé Base64>
```

Variables optionnelles (valeurs par défaut entre parenthèses) :
`SERVER_PORT` (8080), `JWT_ACCESS_TTL` (15m), `JWT_REFRESH_TTL` (7d), `JWT_ISSUER` (demo-rest-api),
`UPLOAD_DIR` (`uploads` en dev), `UPLOAD_MAX_FILE_SIZE` (5MB), `UPLOAD_MAX_REQUEST_SIZE` (6MB),
`CORS_ALLOWED_ORIGINS` (`http://localhost:3000,http://localhost:5173`), `APP_SEED_ENABLED` (`true`),
`TEST_DB_URL` (`jdbc:postgresql://localhost:5432/demo_rest_api_test`).
Toutes les clés et les pièges associés sont détaillés dans
[`docs/seed-et-configuration.md`](docs/seed-et-configuration.md).

### 3.3 Lancer l'application

```powershell
# Profil dev par défaut (SQL affiché, Swagger actif, seed idempotent)
.\mvnw.cmd spring-boot:run
```

Au premier démarrage sur une base vierge : Flyway applique `V1__schema_initial.sql`, Hibernate
valide le schéma (`ddl-auto=validate`), le `DataSeeder` crée les permissions, rôles, comptes,
articles, clients et commandes de démonstration. Aux démarrages suivants, le seed ne recrée rien.

| URL | Description |
|---|---|
| `http://localhost:8080/` | Informations générales sur l'API (public) |
| `http://localhost:8080/swagger-ui.html` | Console Swagger UI (profil `dev`) |
| `http://localhost:8080/v3/api-docs` | Contrat OpenAPI JSON |
| `http://localhost:8080/actuator/health` | Santé de l'application (public) |

### 3.4 Comptes de démonstration (profil `dev` / `test` uniquement)

| Rôle | Email | Mot de passe |
|---|---|---|
| `ADMIN` | `admin@degrace.dev` | `Admin@123!` |
| `GESTIONNAIRE` | `gestionnaire@degrace.dev` | `Gestion@123!` |
| `LECTEUR` | `lecteur@degrace.dev` | `Lecteur@123!` |

> Ces comptes ne sont **jamais** créés en profil `prod` (`app.seed.enabled=false`).

### 3.5 Premier appel utile

```powershell
# Connexion
$auth = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/connexion `
  -ContentType 'application/json' `
  -Body '{"email":"admin@degrace.dev","motDePasse":"Admin@123!"}'

# Liste triée et filtrée des articles
Invoke-RestMethod -Uri 'http://localhost:8080/api/v1/articles?categorie=PAPETERIE&sort=prix,desc&page=0&size=5' `
  -Headers @{ Authorization = "Bearer $($auth.accessToken)" }
```

---

## 4. Tests et qualité

```powershell
# Suite complète : 68 tests (base demo_rest_api_test, transactions annulées)
.\mvnw.cmd test

# Compilation seule
.\mvnw.cmd -DskipTests compile

# Paquet exécutable (target/demo-rest-api-0.0.1-SNAPSHOT.jar)
.\mvnw.cmd clean package
```

- Les tests d'intégration démarrent le contexte complet, traversent les filtres de sécurité et
  Spring MVC via `MockMvc`, et travaillent dans une transaction annulée (`@Transactional`).
- Ils nécessitent la base `demo_rest_api_test` et le `.env` (mêmes identifiants).
- Résultats de référence et méthode : [`docs/tests-et-qualite.md`](docs/tests-et-qualite.md).
- Les fichiers physiques déposés par les tests restent dans `target/test-uploads/` (ignoré par
  Git, supprimé par `mvnw.cmd clean`).

---

## 5. Profils Spring

| Profil | Base | Seed | Swagger | SQL dans les logs | Usage |
|---|---|---|---|---|---|
| `dev` (défaut) | `DB_URL` (`.env`) | activé | activé | affiché | Développement local |
| `prod` | Variables d'environnement | **désactivé** | **désactivé** | masqué | Production (`SPRING_PROFILES_ACTIVE=prod`) |
| `test` | `demo_rest_api_test` | activé | désactivé | masqué | Tests d'intégration (`@ActiveProfiles("test")`) |

En production, toutes les valeurs sensibles et les origines CORS passent par des variables
d'environnement (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`,
`UPLOAD_DIR`). Voir [`docs/seed-et-configuration.md`](docs/seed-et-configuration.md).

---

## 6. Documentation

### 6.1 Comprendre le code

| Document | Contenu |
|---|---|
| [`docs/guide-de-lecture.md`](docs/guide-de-lecture.md) | Parcours guidé en 7 étapes pour maîtriser Spring Boot à travers ce projet |
| [`docs/architecture.md`](docs/architecture.md) | Architecture en couches, paquets, flux d'une requête, décisions de conception |
| [`docs/securite.md`](docs/securite.md) | JWT, refresh tokens, rotation, RBAC, CORS, garde-fous |
| [`docs/erreurs.md`](docs/erreurs.md) | Format RFC 9457, catalogue des codes, en-tête `X-Request-Id`, logs |
| [`docs/api-endpoints.md`](docs/api-endpoints.md) | Inventaire complet des 45 endpoints (41 applicatifs + 4 d'infrastructure), paramètres, codes de retour |
| [`docs/fichiers-images.md`](docs/fichiers-images.md) | Pipeline d'upload, validation, stockage disque, téléchargement, image d'article |
| [`docs/sql.md`](docs/sql.md) | Schéma PostgreSQL, migrations Flyway, requêtes utiles de contrôle |
| [`docs/seed-et-configuration.md`](docs/seed-et-configuration.md) | Properties, `.env`, profils, contenu et logique du seed |

### 6.2 Modélisation UML et conception

| Document | Contenu |
|---|---|
| [`docs/modelisation/README.md`](docs/modelisation/README.md) | Sommaire de la modélisation, conventions, mode d'ouverture des fichiers `.drawio` |
| [`docs/modelisation/diagramme-classes.md`](docs/modelisation/diagramme-classes.md) | Diagramme de classes du domaine (entités, relations, enums, contraintes) |
| [`docs/modelisation/cas-utilisation.md`](docs/modelisation/cas-utilisation.md) | Diagramme de cas d'utilisation (acteurs, cas, relations) |
| [`docs/modelisation/sequences.md`](docs/modelisation/sequences.md) | Diagrammes de séquence de tous les scénarios (authentification, CRUD, fichiers, erreurs) |
| [`docs/modelisation/activite.md`](docs/modelisation/activite.md) | Diagrammes d'activité (upload, commande, suppression, inscription, requête HTTP) |
| [`docs/modelisation/etats-transitions.md`](docs/modelisation/etats-transitions.md) | Machines à états : commande, jeton de rafraîchissement, compte utilisateur |
| [`docs/modelisation/interactions-et-frequences.md`](docs/modelisation/interactions-et-frequences.md) | Toutes les interactions (matrice rôles × endpoints × permissions) et analyses de fréquence |
| [`docs/modelisation/resultats-et-interpretations.md`](docs/modelisation/resultats-et-interpretations.md) | Résultats des tests, du smoke test et de la migration, interprétations et limites |
| `docs/modelisation/demo-rest-api-uml.drawio` | Classeur **draw.io / diagrams.net** multi-pages (tous les diagrammes visuels) |

### 6.3 Gestion de projet, audit et transmission

| Document | Contenu |
|---|---|
| [`docs/journal-de-bord.md`](docs/journal-de-bord.md) | Chronologie, méthodologie, audit, anomalies trouvées et corrections apportées |
| [`docs/tests-et-qualite.md`](docs/tests-et-qualite.md) | Stratégie de tests, 68 tests, pièges des tests `@Transactional`, résultats |
| [`docs/dependances.md`](docs/dependances.md) | Rôle de chaque dépendance, versions, justifications |
| [`docs/guide-reference-futurs-projets.md`](docs/guide-reference-futurs-projets.md) | Checklist et patrons réutilisables pour un nouveau projet Spring Boot |
| [`docs/depannage.md`](docs/depannage.md) | Dépannage (IntelliJ, PostgreSQL, Maven, `.env`, ports, erreurs fréquentes) |
| [`docs/roadmap.md`](docs/roadmap.md) | Pistes d'évolution (pagination par curseur, cache, audit, déploiement…) |
| [`docs/changelog.md`](docs/changelog.md) | Journal des versions et des changements notables |

### 6.4 Préparation aux entretiens

| Document | Contenu |
|---|---|
| [`entretiens/index.md`](entretiens/index.md) | Accueil du dossier d'entretiens : parcours par niveau, 19 modules, clonage et lancement du projet |
| [`entretiens/00-guide-du-dossier.md`](entretiens/00-guide-du-dossier.md) | Guide d'utilisation du dossier : sommaire, parcours par niveau, plan 7 jours, conseils |
| `entretiens/01` à `entretiens/19` | Modules : fondamentaux Spring Boot, API REST, JPA, sécurité/JWT, microservices, architecture, audit SI, création de projet et dépendances, QCM, cas pratiques |

Le dossier est publié comme site statique avec **MkDocs Material** (`mkdocs.yml`, `requirements-docs.txt`, workflow `.github/workflows/pages.yml`) sur [patrick26-developer.github.io/demo-rest-api](https://patrick26-developer.github.io/demo-rest-api/).

---

## 7. Arborescence du projet

```text
demo-rest-api/
├── .env                        # secrets locaux (JAMAIS commité)
├── .gitignore
├── mvnw / mvnw.cmd / .mvn/     # Maven Wrapper
├── pom.xml
├── README.md
├── mkdocs.yml                  # configuration du site de documentation (GitHub Pages)
├── entretiens/                 # dossier de préparation aux entretiens (site public)
├── docs/                       # documentation (ce dossier)
│   └── modelisation/           # diagrammes UML (Mermaid + draw.io)
├── uploads/                    # images déposées en dev (ignoré par Git)
├── src/main/
│   ├── java/com/degrace/demo_rest_api/
│   │   ├── config/             # sécurité, CORS, propriétés typées, audit, OpenAPI, RequestIdFilter, seed
│   │   ├── controller/         # 9 contrôleurs REST (@RestController)
│   │   ├── dto/                # request / filter / response (records uniquement)
│   │   ├── entities/           # 9 entités JPA + BaseEntity + 2 enums
│   │   ├── exception/          # exceptions métier + GlobalExceptionHandler (RFC 9457)
│   │   ├── mapper/             # conversion entité ↔ DTO
│   │   ├── repository/         # 8 repositories Spring Data JPA
│   │   ├── security/           # JWT, filtre, UserPrincipal, permissions, handlers 401/403
│   │   ├── service/            # 9 services (@Transactional)
│   │   ├── specification/      # 5 Specifications + SpecificationUtils
│   │   └── util/               # PageUtils (tri sécurisé), ReponseFichierUtils
│   └── resources/
│       ├── application*.properties
│       └── db/migration/V1__schema_initial.sql
└── src/test/
    ├── java/com/degrace/demo_rest_api/   # 10 fichiers de test : 9 classes exécutables + AbstractIntegrationTest (68 tests)
    └── resources/application-test.properties
```

Volumétrie indicative (code principal) : 108 fichiers Java, ≈ 6 300 lignes ; 10 fichiers de test,
≈ 3 250 lignes ; 361 lignes de migration SQL.

---

## 8. Règles du projet à respecter

1. **Jamais d'entité JPA exposée** : les contrôleurs ne renvoient que des DTO `record`.
2. **Commentaires exclusivement en français**, utiles et concis.
3. **URLs et clés JSON en français** (`/api/v1/articles`, `accessToken`, `montantTotal`, `requestId`…).
4. **Migrations Flyway immuables** : `V1__schema_initial.sql` a été appliquée sur les deux bases ;
   toute évolution ultérieure passe par une nouvelle migration `V2__*.sql`.
5. **Pas de secret dans le dépôt** : `.env` est ignoré par Git ; en production, tout vient de
   l'environnement.
6. **Tri sur liste blanche uniquement** (`PageUtils.construire`), pagination bornée (1 à 100).
7. **Erreurs toujours au format ProblemDetail** (RFC 9457), sans fuite technique en 500.
8. **Chaque évolution est couverte par un test d'intégration** dans la base dédiée `demo_rest_api_test`.

---

## 9. Licence et usage

Projet pédagogique et de démonstration (usage libre pour l'apprentissage et comme base de départ).
