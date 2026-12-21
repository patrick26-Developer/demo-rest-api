# Configuration, profils et jeu de données de démonstration (seed)

> Ce document décrit **toutes les propriétés** de l'application, le rôle des profils Spring,
> la gestion des secrets (`.env`), la logique du `DataSeeder` et l'état attendu de la base
> après initialisation. Référence citée par `DataSeeder.java`.

Dernière mise à jour : 20 décembre 2026.

---

## 1. Fichiers de configuration

| Fichier | Rôle |
|---|---|
| `src/main/resources/application.properties` | Configuration **commune** à tous les profils : import `.env`, profil par défaut, datasource, JPA, Flyway, multipart, `app.*`, Actuator, OpenAPI, logs |
| `src/main/resources/application-dev.properties` | Profil **dev** (défaut) : SQL affiché, seed actif, Swagger actif, stockage `./uploads`, logs `DEBUG` sur le code métier |
| `src/main/resources/application-prod.properties` | Profil **prod** : SQL muet, seed désactivé, Swagger désactivé, stockage `/var/lib/demo-rest-api/uploads`, CORS vide par défaut, seul `health` est exposé |
| `src/test/resources/application-test.properties` | Profil **test** : base dédiée `demo_rest_api_test`, seed actif, stockage `target/test-uploads`, Swagger désactivé |
| `.env` (racine, **jamais commité**) | Secrets locaux importés par `spring.config.import=optional:file:.env[.properties]` |

Le profil par défaut est fixé par `spring.profiles.default=dev` : lancer l'application sans rien
préciser utilise `dev`. En production, définir `SPRING_PROFILES_ACTIVE=prod`.

---

## 2. Variables d'environnement et `.env`

### 2.1 Variables obligatoires

| Variable | Utilisée par | Remarque |
|---|---|---|
| `DB_URL` | `spring.datasource.url` | `jdbc:postgresql://localhost:5432/demo_rest_api` en dev. En test, `TEST_DB_URL` a priorité. |
| `DB_USER` | `spring.datasource.username` | Compte PostgreSQL. |
| `DB_PASSWORD` | `spring.datasource.password` | **Secret** : ne jamais l'afficher ni le committer. |
| `JWT_SECRET` | `app.jwt.secret` | **Secret** : clé HMAC encodée en Base64, ≥ 256 bits (512 bits conseillés pour HS512). Générer avec `openssl rand -base64 64`. `JwtService` refuse de démarrer si la clé est trop courte ou mal encodée. |

> `.env` est listé dans `.gitignore` (`.env`, `.env.*`, avec exception pour un futur `.env.example`).
> Le dépôt ne contient **aucun** secret. En production, les variables sont fournies par
> l'orchestrateur ou le gestionnaire de secrets, pas par un fichier.

### 2.2 Variables optionnelles (valeurs par défaut)

| Variable | Défaut | Effet |
|---|---|---|
| `SERVER_PORT` | `8080` | Port HTTP |
| `JWT_ACCESS_TTL` | `15m` | Durée de vie du jeton d'accès JWT |
| `JWT_REFRESH_TTL` | `7d` | Durée de vie du jeton de rafraîchissement |
| `JWT_ISSUER` | `demo-rest-api` | Émetteur (`iss`) vérifié à chaque requête |
| `UPLOAD_DIR` | `uploads` (dev), `/var/lib/demo-rest-api/uploads` (prod) | Répertoire physique des images |
| `UPLOAD_MAX_FILE_SIZE` | `5MB` | Taille max d'un fichier (`app.storage.taille-max` et multipart) |
| `UPLOAD_MAX_REQUEST_SIZE` | `6MB` | Taille max de la requête multipart (enveloppe comprise) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` (dev), vide (prod) | Origines navigateur autorisées |
| `APP_SEED_ENABLED` | `true` | Active le `DataSeeder` (forcé à `false` dans `application-prod.properties`) |
| `TEST_DB_URL` | `jdbc:postgresql://localhost:5432/demo_rest_api_test` | Base du profil `test` |

Le format des durées et tailles suit les conventions Spring Boot (`15m`, `7d`, `5MB`).

---

## 3. Propriétés principales (`app.*` typées par `AppProperties`)

`AppProperties` (`@ConfigurationProperties(prefix = "app")`, `@Validated`) regroupe la
configuration applicative et la valide **au démarrage** (*fail fast*) :

| Propriété | Contrainte | Rôle |
|---|---|---|
| `app.jwt.secret` | `@NotBlank` | Clé de signature HMAC |
| `app.jwt.access-token-ttl` | — | TTL du JWT (défaut 15 min) |
| `app.jwt.refresh-token-ttl` | — | TTL du refresh token (défaut 7 jours) |
| `app.jwt.issuer` | — | Émetteur JWT |
| `app.storage.repertoire` | `@NotBlank` | Répertoire de stockage des fichiers |
| `app.storage.taille-max` | — | Taille maximale d'un fichier (5 Mo) |
| `app.storage.types-autorises` | `@NotEmpty` | `image/jpeg,image/png,image/gif,image/webp` |
| `app.cors.allowed-origins` | — | Origines CORS autorisées |
| `app.seed.enabled` | — | Active le seed |

Autres réglages notables de `application.properties` :

- **JPA** : `ddl-auto=validate` (Hibernate ne modifie jamais le schéma), `open-in-view=false`
  (les chargements `LAZY` se font dans les services `@Transactional`), `jdbc.time_zone=UTC`.
- **Flyway** : `enabled=true`, `locations=classpath:db/migration`, `baseline-on-migrate=true`,
  `baseline-version=0`, `validate-on-migrate=true`, `clean-disabled=true`.
- **Erreurs** : `server.error.include-stacktrace=never`, `include-message=never`,
  `include-binding-errors=never`, `include-exception=false`.
- **Actuator** : seuls `health` et `info` sont exposés publiquement ; `show-details=never`.
- **Arrêt propre** : `server.shutdown=graceful`, `spring.lifecycle.timeout-per-shutdown-phase=20s`.
- **Logs** : motif incluant `[%X{traceId:-}]`, alimenté par `RequestIdFilter` (MDC).
- **Swagger** : `/v3/api-docs`, `/swagger-ui.html`, tri par méthode et par tag, `tryItOutEnabled`.

### Piège Jackson 3 (Spring Boot 4)

Les dates `java.time` sont sérialisées en ISO-8601 par défaut. Les anciennes clés
`spring.jackson.serialization.WRITE_DATES_AS_TIMESTAMPS` n'existent plus sous cette forme
(Jackson 3 utilise `DateTimeFeature`). Aucune surcharge n'est donc nécessaire ici.

Autre conséquence de Jackson 3 : `FAIL_ON_NULL_FOR_PRIMITIVES` est actif par défaut. Un champ
primitif (`boolean vip`) absent du JSON provoque une erreur 400. Les DTO de requête utilisent
donc des **wrappers** (`Boolean vip`, `Boolean actif`) et les mappers appliquent la valeur par
défaut (`Boolean.TRUE.equals(vip)` → `false`).

---

## 4. Le `DataSeeder`

### 4.1 Principes

- Actif uniquement si `app.seed.enabled=true` (`@ConditionalOnProperty`) → **jamais en prod**.
- Exécuté au démarrage (`CommandLineRunner`), dans **une seule transaction** (`@Transactional`).
- **Idempotent** : chaque étape vérifie l'existence avant création ou ne complète que ce qui
  manque. Rejouer le seed ne duplique rien et ne réinitialise ni les stocks ni les mots de passe.
- Les commandes de démonstration passent par `CommandeService.creer` / `changerStatut`, ce qui
  applique les vraies règles métier (décrément du stock, prix historisé, références, machine à états).
- Ordre d'exécution : permissions → rôles → utilisateurs → articles → clients → commandes.

### 4.2 Permissions (19)

Catalogue `PermissionCode` : 15 permissions métier (`ARTICLE_*` ×4, `CLIENT_*` ×4,
`COMMANDE_*` ×4, `FICHIER_READ/UPLOAD/DELETE` ×3) et 4 permissions d'administration
(`UTILISATEUR_READ`, `UTILISATEUR_MANAGE`, `ROLE_READ`, `PERMISSION_READ`).
Chaque permission possède un `code`, une `description` et une `categorie`
(`ARTICLE`, `CLIENT`, `COMMANDE`, `FICHIER`, `ADMINISTRATION`). Le seed crée les permissions
manquantes et met à jour description/catégorie si le code a évolué.

### 4.3 Rôles (3) et leurs permissions

| Rôle | Nb permissions | Détail |
|---|---|---|
| `ADMIN` | **19** | Toutes les permissions (`EnumSet.allOf`) |
| `GESTIONNAIRE` | **17** | Tout sauf `UTILISATEUR_READ` et `UTILISATEUR_MANAGE` |
| `LECTEUR` | **4** | `ARTICLE_READ`, `CLIENT_READ`, `COMMANDE_READ`, `FICHIER_READ` |

Le seed ajoute au rôle les permissions manquantes définies dans `RoleName` (jamais de retrait
automatique).

### 4.4 Comptes de démonstration (3)

| Rôle | Nom | Prénom | Email | Mot de passe en clair (seed) |
|---|---|---|---|---|
| `ADMIN` | Démo | Admin | `admin@degrace.dev` | `Admin@123!` |
| `GESTIONNAIRE` | Démo | Gestionnaire | `gestionnaire@degrace.dev` | `Gestion@123!` |
| `LECTEUR` | Démo | Lecteur | `lecteur@degrace.dev` | `Lecteur@123!` |

Les mots de passe sont hachés en BCrypt avant stockage. Si le compte existe déjà, le seed ne
modifie pas son mot de passe ; il rattache seulement les rôles manquants.

### 4.5 Articles (10) et stocks après seed

| id | Libellé | Catégorie | Poids (kg) | Prix | Stock initial | Stock final après commandes |
|---:|---|---|---:|---:|---:|---:|
| 1 | Stylo | PAPETERIE | 0,02 | 500 | 200 | **198** |
| 2 | Stylo rouge | PAPETERIE | 0,02 | 500 | 150 | **148** |
| 3 | Cahier 200p | PAPETERIE | 0,40 | 1 500 | 80 | **79** |
| 4 | Cahier 100p | PAPETERIE | 0,25 | 800 | 120 | **116** |
| 5 | Sac à dos | FOURNITURES | 0,80 | 12 000 | 25 | **24** |
| 6 | Règle 30 cm | FOURNITURES | 0,05 | 300 | 60 | **60** |
| 7 | Gomme | PAPETERIE | 0,01 | 250 | 300 | **298** |
| 8 | Calculatrice | INFORMATIQUE | 0,15 | 8 500 | 15 | **14** |
| 9 | Classeur | FOURNITURES | 0,35 | 2 000 | 40 | **39** |
| 10 | Trousse | FOURNITURES | 0,10 | 3 500 | 35 | **35** |

Sur une base historique (articles existants sans catégorie ou avec `AUTRE`), le seed enrichit
une seule fois la catégorie, la description, le stock s'il est nul et le poids s'il est nul.
Il ne touche jamais au prix ni au stock d'un article déjà enrichi.

### 4.6 Clients (6)

Emails déterministes : `nom.prenom@example.cg` en minuscules.

| id | Nom | Prénom | Email | Téléphone | Adresse | VIP |
|---:|---|---|---|---|---|---|
| 1 | Makosso | Jean | `makosso.jean@example.cg` | +242 06 512 34 01 | Poto-Poto, Brazzaville | non |
| 2 | Ngoma | Marie | `ngoma.marie@example.cg` | +242 06 512 34 02 | Bacongo, Brazzaville | non |
| 3 | Okemba | Paul | `okemba.paul@example.cg` | +242 06 512 34 03 | Talangaï, Brazzaville | non |
| 4 | Mouanda | Sophie | `mouanda.sophie@example.cg` | +242 06 512 34 04 | Moungali, Brazzaville | **oui** |
| 5 | Nzaba | Gilbert | `nzaba.gilbert@example.cg` | +242 06 512 34 05 | Ouenzé, Brazzaville | non |
| 6 | Tsiba | Clarisse | `tsiba.clarisse@example.cg` | +242 06 512 34 06 | Makélékélé, Brazzaville | **oui** |

### 4.7 Commandes (3) — créées uniquement si la table `commandes` est vide

| id | Référence | Client | Statut | Lignes (article × quantité à prix historisé) | Montant total |
|---:|---|---|---|---|---:|
| 1 | `CMD-2026-000001` | Jean Makosso (1) | `EN_ATTENTE` | Stylo ×2 (500), Cahier 200p ×1 (1 500), Sac à dos ×1 (12 000) | **14 500** |
| 2 | `CMD-2026-000002` | Marie Ngoma (2) | `CONFIRMEE` | Cahier 100p ×4 (800), Gomme ×2 (250) | **3 700** |
| 3 | `CMD-2026-000003` | Sophie Mouanda (4, VIP) | `EN_PREPARATION` | Calculatrice ×1 (8 500), Classeur ×1 (2 000), Stylo rouge ×2 (500) | **11 500** |

L'année de la référence dépend de la date de création (UTC) : `CMD-<AAAA>-<id sur 6 chiffres>`.
La commande 3 passe par `EN_ATTENTE → CONFIRMEE → EN_PREPARATION` (la machine à états interdit
de sauter une étape).

### 4.8 Idempotence — preuve par les tests

Le test `DemoRestApiApplicationTests.seed_est_idempotent_quand_on_le_rejoue` réexécute
`DataSeeder.run()` et vérifie que les compteurs restent **19 permissions / 3 rôles / 3 comptes /
10 articles / 6 clients / 3 commandes**. En développement, un redémarrage supplémentaire ne
recrée rien (les logs l'indiquent : « déjà présents »).

---

## 5. Historique de la migration de la base de développement

La base `demo_rest_api` existait avant Flyway avec les tables historiques `article`, `clients`,
`commandes`, `ligne_commandes` (10 articles, 6 clients, 3 commandes, 8 lignes). La migration a
été validée ainsi :

1. **Sauvegarde** préalable hors dépôt (`pg_dump`).
2. Application avec `baseline-on-migrate=true` et `baseline-version=0` : Flyway enregistre une
   ligne de baseline (version 0), puis exécute `V1__schema_initial.sql`.
3. `V1` crée les tables manquantes (`fichiers`, `permissions`, `roles`, `role_permissions`,
   `utilisateurs`, `utilisateur_roles`, `refresh_tokens`), ajoute les colonnes/contraintes/index
   manquants, renseigne des valeurs par défaut pour les lignes historiques (emails clients,
   références de commandes, prix unitaires, montants, colonnes d'audit) **sans supprimer de données**.
4. `ddl-auto=validate` confirme l'alignement entités ↔ schéma au démarrage.
5. Le seed enrichit les articles/clients historiques et crée les 3 commandes via le service.
6. Les redémarrages suivants sont sans effet (idempotence).

> **Important** : `V1__schema_initial.sql` est appliquée sur `demo_rest_api` **et**
> `demo_rest_api_test` (checksums enregistrés dans `flyway_schema_history`). Elle ne doit
> **plus être modifiée**. Toute évolution de schéma passe par `V2__description.sql`, etc.

---

## 6. Recréer un environnement propre

```powershell
# 1. Recréer la base de test (jamais la base de dev sans sauvegarde)
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE IF EXISTS demo_rest_api_test;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api_test;"

# 2. Lancer les tests : Flyway applique V1, le seed s'exécute
.\mvnw.cmd test
```

Voir aussi [`sql.md`](sql.md) pour les requêtes de contrôle et [`depannage.md`](depannage.md).
