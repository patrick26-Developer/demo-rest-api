# Journal des changements (changelog)

> Historique des versions et des changements notables du projet `demo-rest-api`.
> Format inspiré de [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/).
> Dernière mise à jour : 20 décembre 2026.

Le projet est actuellement en version Maven `0.0.1-SNAPSHOT`. Les sections ci-dessous
distinguent le **squelette initial** (avant refonte) de l'**état de référence** actuel.

---

## [Non publié] — Finalisation de la documentation et de la modélisation (20 décembre 2026)

### Documentation

- Ajout des documents de fond : `architecture.md`, `securite.md`, `erreurs.md`,
  `api-endpoints.md`, `fichiers-images.md`, `sql.md`, `seed-et-configuration.md`,
  `journal-de-bord.md`, `tests-et-qualite.md`, `dependances.md`, `depannage.md`, `roadmap.md`,
  `changelog.md`, `guide-reference-futurs-projets.md`.
- Mise à jour de `guide-de-lecture.md` (parcours en 7 étapes, état réel, renvois).
- Ajout de `docs/modelisation/` : diagramme de classes, cas d'utilisation, séquences de tous les
  scénarios, activités, états-transitions, interactions et fréquences, résultats et
  interprétations.
- Ajout du classeur visuel `docs/modelisation/demo-rest-api-uml.drawio` (multi-pages, ouvrable
  dans draw.io / diagrams.net).
- `README.md` complété : vue d'ensemble, 45 endpoints, pile technique, démarrage, comptes de
  démo, profils, tests, arborescence, règles et index de la documentation.

### Qualité

- Nettoyage des logs temporaires dans `target/`.
- Vérification de l'absence de secret et de sauvegarde dans le dépôt.
- Relance complète de la suite : **68 tests, 0 échec, 0 erreur**.

---

## [0.0.1-SNAPSHOT] — État de référence : API REST complète (20 décembre 2026)

### Ajouté — Fonctionnalités

- **Articles** (8 endpoints) : CRUD, recherche (libellé/description), filtres (catégorie, prix,
  stock, `enStock`), tri sur liste blanche, pagination, image principale (upload, remplacement,
  affichage, suppression).
- **Clients** (5 endpoints) : CRUD, recherche multi-champs, filtre VIP, unicité d'email
  insensible à la casse, suppression refusée si le client possède des commandes.
- **Commandes** (6 endpoints) : CRUD, cycle de vie en 6 statuts avec machine à états,
  décrément/restauration du stock, prix unitaire historisé, montant calculé côté serveur,
  référence `CMD-AAAA-NNNNNN`, filtres statut/client/période, suppression encadrée.
- **Fichiers** (6 endpoints) : upload d'images (JPEG, PNG, GIF, WEBP — 5 Mo), détection du type
  réel par *magic bytes*, nom physique UUID, SHA-256, affichage `inline`, téléchargement
  `attachment`, liste/recherche/filtre/tri, suppression protégée.
- **Authentification** (6 endpoints) : inscription publique (rôle `LECTEUR`), connexion, JWT
  d'accès court + refresh token opaque haché SHA-256 avec rotation et détection de réutilisation,
  déconnexion, profil `/moi`, changement de mot de passe.
- **Administration** : utilisateurs (6 endpoints, rôles multiples, activation, réinitialisation
  de mot de passe), rôles (2 endpoints), permissions (1 endpoint).
- **Infrastructure** : accueil JSON, santé Actuator, Swagger UI / OpenAPI (profil `dev`).

### Ajouté — Sécurité

- Chaîne Spring Security stateless, filtre JWT, rechargement des droits en base à chaque requête.
- RBAC : 19 permissions, 3 rôles (`ADMIN` 19, `GESTIONNAIRE` 17, `LECTEUR` 4), `@PreAuthorize`
  sur chaque endpoint.
- Refresh tokens opaques (64 octets aléatoires), stockage du condensé SHA-256, rotation,
  révocation globale en cas de réutilisation, de changement de mot de passe, de désactivation ou
  de suppression.
- Garde-fous d'administration : auto-suppression interdite, auto-désactivation et retrait de son
  propre rôle `ADMIN` interdits, dernier administrateur actif protégé.
- CORS configurable par environnement, pré-vérifications `OPTIONS` publiques.
- Validation des secrets au démarrage (`JWT_SECRET` Base64 ≥ 256 bits, algorithme HS512/384/256
  choisi selon la taille).

### Ajouté — Erreurs et traçabilité

- Format unique **RFC 9457** (`ProblemDetail`) pour toutes les erreurs : `type`, `title`, `status`,
  `detail`, `instance`, `code`, `timestamp`, `requestId`, `erreurs` (validation).
- Catalogue de codes fonctionnels stables : `RESSOURCE_INTROUVABLE`, `RESSOURCE_EN_DOUBLE`,
  `TRI_INVALIDE`, `REGLE_METIER_NON_RESPECTEE`, `AUTHENTIFICATION_ECHOUEE`, `NON_AUTHENTIFIE`,
  `ACCES_REFUSE`, `VALIDATION_ECHOUEE`, `PARAMETRE_INVALIDE`, `PARAMETRE_MANQUANT`,
  `PARTIE_MANQUANTE`, `CORPS_REQUETE_INVALIDE`, `METHODE_NON_SUPPORTEE`,
  `TYPE_MEDIA_NON_SUPPORTE`, `FICHIER_TROP_VOLUMINEUX`, `MULTIPART_INVALIDE`,
  `CONFLIT_DONNEES`, `CONFLIT_CONCURRENCE`, `ERREUR_STOCKAGE`, `ERREUR_INTERNE`.
- Filtre `RequestIdFilter` : en-tête `X-Request-Id` (généré ou validé), MDC `traceId`, présent
  sur toutes les réponses y compris 401/403.
- Aucune fuite technique dans les 500 (message générique, pile journalisée côté serveur).

### Ajouté — Persistance et configuration

- Migration Flyway `V1__schema_initial.sql` (361 lignes) : additive et compatible avec les tables
  historiques, appliquée sur `demo_rest_api` et `demo_rest_api_test`.
- `ddl-auto=validate`, `open-in-view=false`, audit JPA (`BaseEntity`), verrouillage optimiste
  (`@Version`), `Instant`/`TIMESTAMPTZ` en UTC, `BigDecimal`/`NUMERIC(12,2)`.
- Index sur les colonnes filtrées/triées, contraintes uniques, clés étrangères.
- `DataSeeder` idempotent, conditionnel (`app.seed.enabled`), transactionnel, utilisant les
  services métier : 19 permissions, 3 rôles, 3 comptes, 10 articles, 6 clients, 3 commandes
  (8 lignes).
- Profils `dev` (défaut), `prod` (sans seed, sans Swagger, SQL muet) et `test` (base dédiée).
- `AppProperties` typé et validé au démarrage.

### Ajouté — Tests

- 10 fichiers de test (1 classe de base abstraite + 9 classes exécutables), **68 tests** :
  - `DemoRestApiApplicationTests` (4), `PageUtilsTest` (8), `AuthSecuriteIntegrationTest` (15),
    `ArticleIntegrationTest` (7), `ClientIntegrationTest` (4), `CommandeIntegrationTest` (7),
    `FichierIntegrationTest` (7), `UtilisateurIntegrationTest` (9), `ErreursIntegrationTest` (7).
- Tests d'intégration sur PostgreSQL réel (`demo_rest_api_test`), transactions annulées,
  `MockMvc` à travers la chaîne de sécurité complète.
- Smoke test HTTP hors dépôt : **181 vérifications, 0 échec**.

### Corrigé (par rapport aux premières versions de la refonte)

- **Tri éclaté par Spring MVC** : `?sort=prix,desc` arrive en `["prix","desc"]` ; normalisation
  ajoutée dans `PageUtils.normaliserTris` (couvert par `PageUtilsTest`).
- **Champ `vip` absent** : passage de `boolean` à `Boolean` dans `ClientRequest` (Jackson 3 refuse
  un primitif absent) ; `false` par défaut dans le mapper.
- **En-tête `Allow` manquant sur 405** : `gererMethodeNonSupporte` reçoit désormais
  `HttpServletResponse` et pose `Allow` (RFC 9110), en plus de `methodesAutorisees`.
- **Champ `type` absent du `ProblemDetail`** : `type` fixé explicitement à `about:blank`.
- **Suppression d'utilisateur en test** : `viderContexteJpa()` avant le `DELETE` (contexte JPA
  partagé par la transaction de test) ; code de production inchangé.

### Sécurité

- `.env` ignoré par Git (`.gitignore`), aucun secret dans le dépôt ni dans la documentation.
- Mots de passe BCrypt, jamais exposés dans les DTO.
- Jetons et hash jamais journalisés.
- Sauvegarde préalable de la base de développement conservée hors dépôt.

### Documentation

- `README.md` et dossier `docs/` complets (voir section « Non publié » pour la liste finale).

---

## [0.0.1] — Squelette initial (avant refonte)

### Existant

- Projet Spring Boot généré (Maven Wrapper, `DemoRestApiApplication`).
- Premières entités et endpoints CRUD partiels (`article`, `clients`, `commandes`,
  `ligne_commandes`).
- Tables PostgreSQL historiques déjà peuplées (10 articles, 6 clients, 3 commandes, 8 lignes).
- Guide de lecture initial (`docs/guide-de-lecture.md`).

### Limites de départ

- Pas de sécurité JWT aboutie, pas de RBAC, pas de normalisation des erreurs, pas de tests.
- Tri non sécurisé, DTO incomplets, pas de gestion des fichiers, pas de migration versionnée.
- Documentation limitée à un guide de lecture.

---

## Modèle pour les versions futures

```markdown
## [0.2.0] — AAAA-MM-JJ

### Ajouté
- ...

### Modifié
- ...

### Corrigé
- ...

### Sécurité
- ...

### Migration
- `V2__description.sql` : ...

### Tests
- Nombre de tests : ... (0 échec)
```
