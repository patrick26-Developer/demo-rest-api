# Interactions et fréquences

> Trois lectures complémentaires de la « fréquence » : quelles interactions existent, quels
> acteurs/ rôles peuvent les déclencher, et à quel rythme le système est sollicité — dans les
> preuves (tests, smoke test) comme en production attendue.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Les trois sens de la « fréquence »

| Sens | Question posée | Où le lire dans ce document |
|---|---|---|
| **Fréquence structurelle** | Quelles interactions sont possibles, entre quels composants, pour quel rôle ? | Sections 2 à 5 (catalogue, matrices) |
| **Fréquence observée** | Combien de fois chaque interaction est-elle exercée par les tests et le smoke test ? | Sections 6 à 8 (décomptes, graphiques) |
| **Fréquence attendue** | Quels endpoints seront chauds en production, et à quel rythme ? | Section 9 (hypothèses, optimisations) |

Les décomptes observés proviennent de deux sources :

- **Tests JUnit** : comptage des appels `mockMvc.perform` dans `src/test/java` (234 appels) et des
  méthodes `@Test` (68 tests).
- **Smoke test** : rapport d'exécution hors dépôt, 181 vérifications sur 7 sections
  fonctionnelles (181 OK / 0 KO), exécuté sur la base de développement.

---

## 2. Acteurs et frontières du système

```mermaid
flowchart LR
    subgraph ACTEURS["Acteurs"]
        V["Visiteur"]
        L["Lecteur"]
        G["Gestionnaire"]
        A["Administrateur"]
        SYS["Système<br/>Flyway, Hibernate, DataSeeder"]
    end

    subgraph API["demo-rest-api"]
        F["Filtres<br/>RequestId, JWT, CORS"]
        M["Spring MVC<br/>45 endpoints"]
        SVC["Services métier"]
        R["Repositories JPA"]
        FS["Stockage disque<br/>uploads/"]
        EX["GlobalExceptionHandler"]
        SEC["SecurityErrorWriter"]
    end

    PG[("PostgreSQL 17")]
    LOG["Logs + MDC traceId"]

    V --> F
    L --> F
    G --> F
    A --> F
    F --> M
    M --> SVC
    SVC --> R
    R --> PG
    SVC --> FS
    M -.->|exceptions| EX
    F -.->|401/403| SEC
    F --> LOG
    EX --> LOG
    SYS --> PG
    API --> LOG
```

| Acteur | Nature | Interfaces | Volume relatif attendu |
|---|---|---|---|
| Visiteur | Humain ou client non authentifié | 8 endpoints publics (accueil, santé, info, OpenAPI/Swagger, inscription, connexion, rafraîchissement) | Élevé sur `connexion` et `rafraichir` |
| Lecteur | Compte `LECTEUR` | 22 endpoints (8 publics + 14 protégés en lecture) | Élevé en lecture catalogue |
| Gestionnaire | Compte `GESTIONNAIRE` | 39 endpoints (8 publics + 31 protégés) | Moyen, écritures métier |
| Administrateur | Compte `ADMIN` | 45 endpoints (tous) | Faible en volume, critique en droits |
| Système | Flyway, Hibernate, DataSeeder, planificateur `afterCommit` | Base, disque, démarrage | Une fois au démarrage + événements d'écriture |

Un utilisateur peut cumuler plusieurs rôles : ses accès sont l'**union** de ceux de ses rôles.

---

## 3. Catalogue des interactions

### 3.1 Interactions externes (acteur ↔ système)

| Code | Interaction | Déclencheur | Protocole | Réponse |
|---|---|---|---|---|
| I01 | Consulter l'accueil | `GET /` | HTTP JSON | 200 `ApiInfoResponse` |
| I02 | Vérifier la santé | `GET /actuator/health` | HTTP JSON | 200 `{status: UP}` |
| I03 | Consulter les informations | `GET /actuator/info` | HTTP JSON | 200 |
| I04 | Ouvrir Swagger UI / lire OpenAPI | `GET /swagger-ui.html`, `GET /v3/api-docs` | HTTP | 200 HTML/JSON (profil dev) |
| I05 | S'inscrire | `POST /api/v1/auth/inscription` | HTTP JSON | 201 `AuthResponse` |
| I06 | Se connecter | `POST /api/v1/auth/connexion` | HTTP JSON | 200 `AuthResponse` |
| I07 | Rafraîchir les jetons | `POST /api/v1/auth/rafraichir` | HTTP JSON | 200 `AuthResponse` (rotation) |
| I08 | Se déconnecter | `POST /api/v1/auth/deconnexion` | HTTP JSON + JWT | 204 |
| I09 | Consulter son profil | `GET /api/v1/auth/moi` | HTTP + JWT | 200 `UtilisateurResponse` |
| I10 | Changer son mot de passe | `PUT /api/v1/auth/mot-de-passe` | HTTP JSON + JWT | 204 |
| I11 | Gérer le catalogue et les images | `/api/v1/articles/**` | HTTP JSON / multipart | 200/201/204 |
| I12 | Gérer les clients | `/api/v1/clients/**` | HTTP JSON | 200/201/204 |
| I13 | Gérer les commandes et statuts | `/api/v1/commandes/**` | HTTP JSON | 200/201/204 |
| I14 | Déposer, lire, supprimer des fichiers | `/api/v1/fichiers/**` | HTTP multipart / binaire | 200/201/204 |
| I15 | Administrer utilisateurs, rôles, permissions | `/api/v1/utilisateurs/**`, `/roles`, `/permissions` | HTTP JSON | 200/201/204 |
| I16 | Pré-vérification CORS | `OPTIONS /**` | HTTP | 200, en-têtes CORS |
| I17 | Recevoir une erreur normalisée | Toute requête en échec | HTTP `application/problem+json` | 4xx/5xx RFC 9457 |

### 3.2 Interactions internes (composant ↔ composant)

| Code | Source → Cible | Déclencheur | Nature | Fréquence |
|---|---|---|---|---|
| J01 | `RequestIdFilter` → MDC / logs | Chaque requête | Pose `X-Request-Id` + `traceId` | 1 / requête |
| J02 | `JwtAuthenticationFilter` → `JwtService` | En-tête `Bearer` présent | Vérification signature, `iss`, `exp` | 1 / requête authentifiée |
| J03 | `JwtAuthenticationFilter` → `CustomUserDetailsService` → `UtilisateurRepository` → PostgreSQL | Jeton cryptographiquement valide | Rechargement utilisateur + rôles + permissions | 1 SELECT / requête authentifiée |
| J04 | `SecurityFilterChain` → `RestAuthenticationEntryPoint` / `RestAccessDeniedHandler` → `SecurityErrorWriter` | 401/403 au niveau filtre | Écriture `ProblemDetail` | 0 en nominal ; 1 en refus |
| J05 | Contrôleur → Service | Chaque endpoint applicatif | Appel de méthode transactionnelle | 1 / requête applicative |
| J06 | Contrôleur → `@PreAuthorize` | Endpoint protégé | Contrôle de permission | 1 / requête protégée |
| J07 | Service → Repository | Lecture/écriture | `findById`, `findAll`, `saveAndFlush`, `delete` | 1 à n / requête |
| J08 | Repository → PostgreSQL | Requête JPA / Specification | `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `COUNT` | 1 à n / requête |
| J09 | Service → Mapper | Conversion entité ↔ DTO | `toResponse`, `toEntity`, `appliquer` | 1 / entité mappée |
| J10 | Service → `PageUtils` | Endpoints de liste | Validation tri + construction `Pageable` | 1 / liste |
| J11 | Service → `Specification` | Endpoints de liste | Prédicats dynamiques | 1 / liste |
| J12 | AuthService → `AuthenticationManager` → `PasswordEncoder` | Connexion | Vérification BCrypt | 1 / connexion |
| J13 | AuthService → `JwtService` | Connexion, inscription, rafraîchissement | Émission JWT | 1 / émission |
| J14 | AuthService / RefreshTokenService → `RefreshTokenRepository` → PostgreSQL | Connexion, inscription, rafraîchissement, déconnexion, mot de passe | Hash SHA-256, INSERT/SELECT/UPDATE | 1 à 2 / opération |
| J15 | ArticleService → `CommandeRepository` | Suppression d'article | `existsByLignesArticleId` | 1 / suppression |
| J16 | ArticleService → `FichierService` | Image d'article (upload, remplacement, suppression, suppression article) | Validation, écriture, planification | 1 / opération |
| J17 | FichierService → `ArticleRepository` | Suppression directe de fichier | `existsByImage_Id` | 1 / suppression |
| J18 | FichierService → Disque | Upload, lecture, suppression après commit | Écriture/lecture/suppression `uploads/` | 1 / opération fichier |
| J19 | `TransactionSynchronization.afterCommit` → Disque | Commit d'une suppression d'image/fichier | Suppression physique différée | 1 / suppression concernée |
| J20 | UtilisateurService → `RefreshTokenService` | Réinitialisation mot de passe, désactivation, suppression | Révocation globale | 1 / opération sensible |
| J21 | UtilisateurService → `RoleRepository` | Création/modification d'utilisateur | Résolution des rôles | 1 / opération |
| J22 | CommandeService → `ArticleRepository` | Création/modification/annulation/suppression | Contrôle et mise à jour du stock | 1 / ligne ± 1 |
| J23 | `GlobalExceptionHandler` → logs + client | Exception applicative | Log + `ProblemDetail` | 1 / erreur |
| J24 | Flyway → PostgreSQL | Démarrage | Validation/migration `V1__schema_initial.sql` | 1 / démarrage |
| J25 | Hibernate → PostgreSQL | Démarrage | `ddl-auto=validate` | 1 / démarrage |
| J26 | `DataSeeder` → services/repositories | Démarrage (dev/test, `app.seed.enabled=true`) | Création idempotente des données | 0 ou 1 / démarrage |

### 3.3 Interactions avec les ressources externes

| Ressource | Sens | Opérations | Fréquence | Sécurité |
|---|---|---|---|---|
| PostgreSQL 17 | Bidirectionnel | SELECT/COUNT/INSERT/UPDATE/DELETE, validation de schéma | Plusieurs par requête | Identifiants via `.env`, jamais commités |
| Disque `uploads/` | Écriture/lecture/suppression | Fichiers `<UUID>.<extension>` | 1 par upload/lecture/suppression | Chemin résolu confiné au répertoire, nom aléatoire |
| Logs applicatifs | Écriture | INFO/WARN/ERROR + `traceId` | 1+ par requête | Aucun secret, aucune pile SQL détaillée côté client |

---

## 4. Matrice rôles × permissions (19 permissions)

Légende : ✅ accordée par le rôle ; — non accordée.

| # | Permission | Catégorie | LECTEUR | GESTIONNAIRE | ADMIN | Endpoints concernés |
|---|---|---|---|---|---|---|
| 1 | `ARTICLE_READ` | ARTICLE | ✅ | ✅ | ✅ | `GET /articles`, `GET /articles/{id}`, `GET /articles/{id}/image` |
| 2 | `ARTICLE_CREATE` | ARTICLE | — | ✅ | ✅ | `POST /articles` |
| 3 | `ARTICLE_UPDATE` | ARTICLE | — | ✅ | ✅ | `PUT /articles/{id}`, `POST /articles/{id}/image`, `DELETE /articles/{id}/image` |
| 4 | `ARTICLE_DELETE` | ARTICLE | — | ✅ | ✅ | `DELETE /articles/{id}` |
| 5 | `CLIENT_READ` | CLIENT | ✅ | ✅ | ✅ | `GET /clients`, `GET /clients/{id}` |
| 6 | `CLIENT_CREATE` | CLIENT | — | ✅ | ✅ | `POST /clients` |
| 7 | `CLIENT_UPDATE` | CLIENT | — | ✅ | ✅ | `PUT /clients/{id}` |
| 8 | `CLIENT_DELETE` | CLIENT | — | ✅ | ✅ | `DELETE /clients/{id}` |
| 9 | `COMMANDE_READ` | COMMANDE | ✅ | ✅ | ✅ | `GET /commandes`, `GET /commandes/{id}` |
| 10 | `COMMANDE_CREATE` | COMMANDE | — | ✅ | ✅ | `POST /commandes` |
| 11 | `COMMANDE_UPDATE` | COMMANDE | — | ✅ | ✅ | `PUT /commandes/{id}`, `PATCH /commandes/{id}/statut` |
| 12 | `COMMANDE_DELETE` | COMMANDE | — | ✅ | ✅ | `DELETE /commandes/{id}` |
| 13 | `FICHIER_READ` | FICHIER | ✅ | ✅ | ✅ | `GET /fichiers`, `/{id}`, `/{id}/contenu`, `/{id}/telecharger` |
| 14 | `FICHIER_UPLOAD` | FICHIER | — | ✅ | ✅ | `POST /fichiers` |
| 15 | `FICHIER_DELETE` | FICHIER | — | ✅ | ✅ | `DELETE /fichiers/{id}` |
| 16 | `UTILISATEUR_READ` | ADMINISTRATION | — | — | ✅ | `GET /utilisateurs`, `GET /utilisateurs/{id}` |
| 17 | `UTILISATEUR_MANAGE` | ADMINISTRATION | — | — | ✅ | `POST/PUT/DELETE /utilisateurs`, `PUT /{id}/mot-de-passe` |
| 18 | `ROLE_READ` | ADMINISTRATION | — | ✅ | ✅ | `GET /roles`, `GET /roles/{id}` |
| 19 | `PERMISSION_READ` | ADMINISTRATION | — | ✅ | ✅ | `GET /permissions` |
| | **Total** | | **4** | **17** | **19** | |

```mermaid
pie showData
    title Permissions accordées par rôle (sur 19)
    "ADMIN" : 19
    "GESTIONNAIRE" : 17
    "LECTEUR" : 4
```

**Interprétation** : `ADMIN` est un sur-ensemble strict de `GESTIONNAIRE`, qui est lui-même un
sur-ensemble strict de `LECTEUR`. Les deux permissions d'administration des comptes
(`UTILISATEUR_READ`, `UTILISATEUR_MANAGE`) sont les **seules** non déléguées au gestionnaire.
Les rôles sont contrôlés par `hasAuthority` sur les codes de permission, jamais par un test de
nom de rôle dans les contrôleurs : ajouter un rôle personnalisé ne demande aucun changement de
code.

---

## 5. Matrice rôles × 45 endpoints

Légende : `Public` = accessible sans jeton ; `JWT` = tout utilisateur authentifié ;
`✅` = autorisé ; `❌` = refusé (401 si non authentifié, 403 si authentifié sans la permission).

### 5.1 Infrastructure, accueil, authentification (11 endpoints)

| # | Méthode | Chemin | Accès | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 1 | GET | `/` | Public | ✅ | ✅ | ✅ | ✅ |
| 2 | GET | `/actuator/health` | Public | ✅ | ✅ | ✅ | ✅ |
| 3 | GET | `/actuator/info` | Public | ✅ | ✅ | ✅ | ✅ |
| 4 | GET | `/swagger-ui.html` | Public (dev) | ✅ | ✅ | ✅ | ✅ |
| 5 | GET | `/v3/api-docs` | Public (dev) | ✅ | ✅ | ✅ | ✅ |
| 6 | POST | `/api/v1/auth/inscription` | Public | ✅ | ✅ | ✅ | ✅ |
| 7 | POST | `/api/v1/auth/connexion` | Public | ✅ | ✅ | ✅ | ✅ |
| 8 | POST | `/api/v1/auth/rafraichir` | Public | ✅ | ✅ | ✅ | ✅ |
| 9 | POST | `/api/v1/auth/deconnexion` | JWT | ❌ | ✅ | ✅ | ✅ |
| 10 | GET | `/api/v1/auth/moi` | JWT | ❌ | ✅ | ✅ | ✅ |
| 11 | PUT | `/api/v1/auth/mot-de-passe` | JWT | ❌ | ✅ | ✅ | ✅ |

### 5.2 Articles (8 endpoints)

| # | Méthode | Chemin | Permission | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 12 | GET | `/api/v1/articles` | `ARTICLE_READ` | ❌ | ✅ | ✅ | ✅ |
| 13 | GET | `/api/v1/articles/{id}` | `ARTICLE_READ` | ❌ | ✅ | ✅ | ✅ |
| 14 | POST | `/api/v1/articles` | `ARTICLE_CREATE` | ❌ | ❌ | ✅ | ✅ |
| 15 | PUT | `/api/v1/articles/{id}` | `ARTICLE_UPDATE` | ❌ | ❌ | ✅ | ✅ |
| 16 | DELETE | `/api/v1/articles/{id}` | `ARTICLE_DELETE` | ❌ | ❌ | ✅ | ✅ |
| 17 | POST | `/api/v1/articles/{id}/image` | `ARTICLE_UPDATE` | ❌ | ❌ | ✅ | ✅ |
| 18 | GET | `/api/v1/articles/{id}/image` | `ARTICLE_READ` | ❌ | ✅ | ✅ | ✅ |
| 19 | DELETE | `/api/v1/articles/{id}/image` | `ARTICLE_UPDATE` | ❌ | ❌ | ✅ | ✅ |

### 5.3 Clients (5 endpoints)

| # | Méthode | Chemin | Permission | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 20 | GET | `/api/v1/clients` | `CLIENT_READ` | ❌ | ✅ | ✅ | ✅ |
| 21 | GET | `/api/v1/clients/{id}` | `CLIENT_READ` | ❌ | ✅ | ✅ | ✅ |
| 22 | POST | `/api/v1/clients` | `CLIENT_CREATE` | ❌ | ❌ | ✅ | ✅ |
| 23 | PUT | `/api/v1/clients/{id}` | `CLIENT_UPDATE` | ❌ | ❌ | ✅ | ✅ |
| 24 | DELETE | `/api/v1/clients/{id}` | `CLIENT_DELETE` | ❌ | ❌ | ✅ | ✅ |

### 5.4 Commandes (6 endpoints)

| # | Méthode | Chemin | Permission | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 25 | GET | `/api/v1/commandes` | `COMMANDE_READ` | ❌ | ✅ | ✅ | ✅ |
| 26 | GET | `/api/v1/commandes/{id}` | `COMMANDE_READ` | ❌ | ✅ | ✅ | ✅ |
| 27 | POST | `/api/v1/commandes` | `COMMANDE_CREATE` | ❌ | ❌ | ✅ | ✅ |
| 28 | PUT | `/api/v1/commandes/{id}` | `COMMANDE_UPDATE` | ❌ | ❌ | ✅ | ✅ |
| 29 | PATCH | `/api/v1/commandes/{id}/statut` | `COMMANDE_UPDATE` | ❌ | ❌ | ✅ | ✅ |
| 30 | DELETE | `/api/v1/commandes/{id}` | `COMMANDE_DELETE` | ❌ | ❌ | ✅ | ✅ |

### 5.5 Fichiers (6 endpoints)

| # | Méthode | Chemin | Permission | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 31 | GET | `/api/v1/fichiers` | `FICHIER_READ` | ❌ | ✅ | ✅ | ✅ |
| 32 | GET | `/api/v1/fichiers/{id}` | `FICHIER_READ` | ❌ | ✅ | ✅ | ✅ |
| 33 | GET | `/api/v1/fichiers/{id}/contenu` | `FICHIER_READ` | ❌ | ✅ | ✅ | ✅ |
| 34 | GET | `/api/v1/fichiers/{id}/telecharger` | `FICHIER_READ` | ❌ | ✅ | ✅ | ✅ |
| 35 | POST | `/api/v1/fichiers` | `FICHIER_UPLOAD` | ❌ | ❌ | ✅ | ✅ |
| 36 | DELETE | `/api/v1/fichiers/{id}` | `FICHIER_DELETE` | ❌ | ❌ | ✅ | ✅ |

### 5.6 Administration (9 endpoints)

| # | Méthode | Chemin | Permission | Visiteur | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|---|
| 37 | GET | `/api/v1/utilisateurs` | `UTILISATEUR_READ` | ❌ | ❌ | ❌ | ✅ |
| 38 | GET | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_READ` | ❌ | ❌ | ❌ | ✅ |
| 39 | POST | `/api/v1/utilisateurs` | `UTILISATEUR_MANAGE` | ❌ | ❌ | ❌ | ✅ |
| 40 | PUT | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_MANAGE` | ❌ | ❌ | ❌ | ✅ |
| 41 | PUT | `/api/v1/utilisateurs/{id}/mot-de-passe` | `UTILISATEUR_MANAGE` | ❌ | ❌ | ❌ | ✅ |
| 42 | DELETE | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_MANAGE` | ❌ | ❌ | ❌ | ✅ |
| 43 | GET | `/api/v1/roles` | `ROLE_READ` | ❌ | ❌ | ✅ | ✅ |
| 44 | GET | `/api/v1/roles/{id}` | `ROLE_READ` | ❌ | ❌ | ✅ | ✅ |
| 45 | GET | `/api/v1/permissions` | `PERMISSION_READ` | ❌ | ❌ | ✅ | ✅ |

> Le catalogue canonique de ces 45 endpoints est aussi celui de
> [`cas-utilisation.md`](cas-utilisation.md) (UC-01 à UC-45), avec un mappage 1:1.

### 5.7 Récapitulatif par famille (45 endpoints uniques)

| Famille | Endpoints | Publics | Protégés | LECTEUR | GESTIONNAIRE | ADMIN |
|---|---|---|---|---|---|---|
| Infrastructure (santé, info, Swagger, OpenAPI) | 4 | 4 | 0 | 4 | 4 | 4 |
| Accueil (`GET /`) | 1 | 1 | 0 | 1 | 1 | 1 |
| Authentification | 6 | 3 | 3 | 6 | 6 | 6 |
| Articles | 8 | 0 | 8 | 3 | 8 | 8 |
| Clients | 5 | 0 | 5 | 2 | 5 | 5 |
| Commandes | 6 | 0 | 6 | 2 | 6 | 6 |
| Fichiers | 6 | 0 | 6 | 4 | 6 | 6 |
| Utilisateurs | 6 | 0 | 6 | 0 | 0 | 6 |
| Rôles | 2 | 0 | 2 | 0 | 2 | 2 |
| Permissions | 1 | 0 | 1 | 0 | 1 | 1 |
| **Total** | **45** | **8** | **37** | **22** | **39** | **45** |

### 5.8 Synthèse des accès

| Profil | Endpoints accessibles | Endpoints refusés (403) | Endpoints refusés (401) | Taux d'accès |
|---|---|---|---|---|
| Visiteur | 8 | 0 | 37 | 17,8 % |
| LECTEUR | 22 | 23 | 0 | 48,9 % |
| GESTIONNAIRE | 39 | 6 | 0 | 86,7 % |
| ADMIN | 45 | 0 | 0 | 100 % |

```mermaid
xychart-beta
    title "Endpoints accessibles par profil (sur 45)"
    x-axis ["Visiteur", "LECTEUR", "GESTIONNAIRE", "ADMIN"]
    y-axis "Endpoints" 0 --> 45
    bar [8, 22, 39, 45]
```

### 5.9 Lecture de la matrice

1. **8 endpoints publics** : seuls l'accueil, la supervision, la documentation (dev) et le cycle
   de vie du jeton (inscription, connexion, rafraîchissement) échappent au JWT. Tous les autres
   exigent un jeton valide.
2. **Le LECTEUR voit 4 domaines en lecture seule** (articles, clients, commandes, fichiers),
   soit 11 endpoints de lecture + 3 endpoints de session + 8 publics. Il ne voit ni rôles ni
   permissions.
3. **Le GESTIONNAIRE couvre tout le métier** (catalogue, clients, commandes, fichiers) et
   consulte les rôles/permissions, mais **aucun endpoint `/utilisateurs`** : la gestion des
   comptes est le marqueur de l'ADMIN.
4. **L'ADMIN accède aux 45 endpoints**. Les garde-fous métier (auto-suppression, dernier
   administrateur actif) s'appliquent même à lui.
5. **Les refus sont normalisés** : un visiteur sans jeton reçoit 401 `NON_AUTHENTIFIE` ; un
   Lecteur qui tente une écriture reçoit 403 `ACCES_REFUSE`, au même format `ProblemDetail`.

---

## 6. Fréquence des interactions par requête

Ordres de grandeur déduits du code (le nombre exact de SQL dépend du cache de persistance
Hibernate et des `EntityGraph`).

| Scénario | Filtre JWT (SQL) | Service → Repository (SQL) | Disque | Total SQL indicatif |
|---|---|---|---|---|
| `GET /` ou santé | 0 | 0 | 0 | 0 |
| `POST /auth/connexion` | 0 | 1 SELECT utilisateur + droits + 1 INSERT refresh token | 0 | 2 |
| `GET /articles` (liste) | 1 SELECT | 1 COUNT + 1 SELECT page | 0 | 3 |
| `GET /articles/{id}/image` | 1 SELECT | 1 SELECT article + image, 1 SELECT fichier | 1 lecture | 3 |
| `POST /articles` | 1 SELECT | 1 INSERT | 0 | 2 |
| `POST /articles/{id}/image` | 1 SELECT | 1 SELECT article, 1 INSERT fichier, 1 UPDATE article | 1 écriture (+ 1 suppression différée si remplacement) | 3–4 |
| `POST /commandes` (n lignes) | 1 SELECT | 1 SELECT client + n SELECT article + INSERT commande/lignes + n UPDATE stock + 1 UPDATE référence | 0 | ≈ 4 + 2n |
| `PATCH /commandes/{id}/statut` | 1 SELECT | 1 SELECT commande + lignes + UPDATE commande (+ UPDATE stocks si annulation) | 0 | 2 + n (annulation) |
| `POST /fichiers` | 1 SELECT | 1 INSERT fichier | 1 écriture | 2 |
| `DELETE /fichiers/{id}` | 1 SELECT | 1 SELECT fichier, 1 SELECT article, 1 DELETE | 1 suppression après commit | 3 |
| `GET /utilisateurs` | 1 SELECT | 1 COUNT + 1 SELECT page (+ chargement rôles par lots) | 0 | 3–4 |
| Requête en erreur | 0 ou 1 | 0 (échec avant service) ou rollback | 0 | 0–1 |

**Lecture** : le coût fixe d'une requête authentifiée est **1 SELECT** (rechargement des droits
par le filtre JWT). Ce choix garantit l'application immédiate des changements de rôle et de
désactivation, au prix d'un aller-retour base supplémentaire par appel — négligeable devant les
requêtes métier pour ce périmètre, et documenté dans [`../securite.md`](../securite.md).

---

## 7. Fréquence observée — tests JUnit

### 7.1 Appels `mockMvc.perform` par classe (234 au total)

| Classe de test | Appels MockMvc | Part | Tests `@Test` | Durée rapportée |
|---|---|---|---|---|
| `UtilisateurIntegrationTest` | 56 | 23,9 % | 9 | 4,72 s |
| `AuthSecuriteIntegrationTest` | 43 | 18,4 % | 15 | 4,94 s |
| `FichierIntegrationTest` | 38 | 16,2 % | 7 | 1,06 s |
| `CommandeIntegrationTest` | 32 | 13,7 % | 7 | 2,73 s |
| `ClientIntegrationTest` | 24 | 10,3 % | 4 | 0,77 s |
| `ArticleIntegrationTest` | 21 | 9,0 % | 7 | 49,78 s |
| `ErreursIntegrationTest` | 20 | 8,5 % | 7 | 0,38 s |
| `DemoRestApiApplicationTests` | 0 | 0 % | 4 | 0,76 s |
| `PageUtilsTest` | 0 | 0 % | 8 | 0,05 s |
| **Total** | **234** | **100 %** | **68** | **≈ 65,2 s** |

```mermaid
pie showData
    title Répartition des 234 appels MockMvc
    "Utilisateur" : 56
    "Auth" : 43
    "Fichier" : 38
    "Commande" : 32
    "Client" : 24
    "Article" : 21
    "Erreurs" : 20
```

```mermaid
xychart-beta
    title "Durée des tests par classe (secondes)"
    x-axis ["Article", "Auth", "Utilisateur", "Commande", "Fichier", "Demo", "Client", "Erreurs", "PageUtils"]
    y-axis "Secondes" 0 --> 50
    bar [49.78, 4.94, 4.72, 2.73, 1.06, 0.76, 0.77, 0.38, 0.05]
```

### 7.2 Lecture

- **Le domaine Utilisateur concentre le plus d'appels (56)** : c'est le domaine avec le plus de
  règles de sécurité (rôles, permissions, garde-fous, révocation, effet immédiat d'un
  changement de rôle). Cela reflète la criticité, pas la fréquence métier.
- **Auth (43 appels) et Fichier (38 appels)** suivent : rotation/réutilisation de jetons,
  401/403, et upload/remplacement/suppression d'images sont des zones à forte densité de cas
  limites.
- **ArticleIntegrationTest est le plus lent (49,78 s)** pour seulement 21 appels : il paie les
  redémarrages/contextes et les opérations de suppression avec vérifications de fichiers ; c'est
  la cible prioritaire si l'on veut réduire le temps de build.
- **`PageUtilsTest` (8 tests unitaires en 0,06 s)** montre le bon rapport coût/valeur des tests
  sans Spring.
- **Les 234 appels sont supérieurs aux 68 tests** : un test d'intégration enchaîne plusieurs
  requêtes (création → lecture → modification → suppression → contrôle 404), ce qui est le bon
  schéma pour vérifier un cycle de vie complet.

---

## 8. Fréquence observée — smoke test

### 8.1 Vérifications par section (181 au total)

| Section | Vérifications OK | Part | Contenu couvert |
|---|---|---|---|
| Santé, documentation, erreurs | 11 | 6,1 % | `/actuator/health`, `/`, OpenAPI, 404/405/415, en-têtes |
| Authentification, JWT, RBAC | 33 | 18,2 % | Connexions des 3 comptes, mauvais mots de passe, inscription, rotation, réutilisation, déconnexion, 401/403, CORS |
| Articles | 32 | 17,7 % | Liste, tri, filtres, recherche, pagination invalide, CRUD, 404, 400, image |
| Clients | 11 | 6,1 % | Liste, filtre VIP, CRUD, doublon email, suppression protégée |
| Commandes | 40 | 22,1 % | Liste, filtres, création, stock, modification, machine à états, annulation, suppression |
| Fichiers et images | 26 | 14,4 % | Upload, métadonnées, contenu, téléchargement, nom nettoyé, type refusé, image d'article, suppression |
| Utilisateurs, rôles, permissions | 28 | 15,5 % | Listes, filtres, création, connexion, changement de rôle immédiat, réinitialisation, désactivation, garde-fous, suppression |
| **Total** | **181** | **100 %** | **0 KO** |

```mermaid
xychart-beta
    title "Vérifications smoke par section (181 OK)"
    x-axis ["Santé/erreurs", "Auth/RBAC", "Articles", "Clients", "Commandes", "Fichiers", "Utilisateurs"]
    y-axis "Vérifications" 0 --> 45
    bar [11, 33, 32, 11, 40, 26, 28]
```

```mermaid
pie showData
    title Répartition des 181 vérifications smoke
    "Commandes" : 40
    "Auth/RBAC" : 33
    "Articles" : 32
    "Utilisateurs" : 28
    "Fichiers" : 26
    "Santé/erreurs" : 11
    "Clients" : 11
```

### 8.2 Lecture

- **181 OK / 0 KO** : le smoke test couvre les 7 familles et les parcours de bout en bout sur une
  instance réellement démarrée (PostgreSQL + seed), complémentaire des tests MockMvc.
- **Commandes (40) et Auth/RBAC (33)** sont les sections les plus fournies : ce sont les deux
  zones où les règles métier et de sécurité s'entrecroisent (stock, transitions, jetons,
  permissions).
- **Clients (11)** est la section la plus légère : c'est aussi le domaine le plus simple
  (CRUD + unicité email + suppression protégée).
- La répartition smoke (sections fonctionnelles) diffère de celle des tests MockMvc (classes) :
  le smoke privilégie les parcours visibles par un client HTTP, les tests privilégient les
  garde-fous et cas limites.

### 8.3 Croisement tests ↔ smoke

| Domaine | Tests MockMvc | Smoke OK | Lecture |
|---|---|---|---|
| Articles | 21 | 32 | Smoke plus dense sur les parcours lecture/filtres ; tests plus denses sur les validations |
| Auth / sécurité | 43 | 33 | Tests plus denses sur les 401/403 et la rotation |
| Clients | 24 | 11 | Tests plus denses sur les doublons et suppressions |
| Commandes | 32 | 40 | Smoke plus dense sur les états et stocks |
| Fichiers / images | 38 | 26 | Tests plus denses sur les refus de type et tailles |
| Utilisateurs / rôles | 56 + 4 (démarrage) | 28 | Tests plus denses sur les garde-fous et l'effet immédiat |
| Erreurs transverses | 20 | 11 (inclus santé/erreurs) | Complémentaire |
| Unitaires `PageUtils` | 0 | — | 8 tests dédiés au tri/pagination |

---

## 9. Fréquence attendue en production

### 9.1 Hypothèses de trafic

Hypothèses qualitatives pour une API de gestion commerciale (catalogue + commandes), à valider
par télémétrie dès la mise en production.

| Famille d'endpoints | Part attendue du trafic | Motif | Optimisation prioritaire |
|---|---|---|---|
| `GET /api/v1/articles` (liste) | 25–35 % | Navigation catalogue, recherche, filtres | Index sur `categorie`, `prix`, `stock`, `libelle` ; pagination plafonnée à 100 ; curseur si volumes > 10⁵ |
| `GET /api/v1/articles/{id}` et image | 15–20 % | Fiches produit | `EntityGraph` déjà en place ; en-tête `Cache-Control` côté image à étudier |
| `POST /auth/connexion` + `/rafraichir` | 8–12 % | Jeton d'accès de 15 min → 4 rafraîchissements/heure/session active | Limitation de débit par IP/email ; surveillance des réutilisations |
| `GET /commandes`, `GET /clients` | 10–15 % | Back-office, suivi | Pagination par défaut 20 ; index sur `statut`, `date_commande`, `email` |
| `GET /fichiers/{id}/contenu` et `/telecharger` | 5–10 % | Consultation d'images | Streaming `Resource` déjà en place ; ne pas charger en mémoire |
| Écritures (`POST`/`PUT`/`PATCH`/`DELETE`) | 5–10 % | Saisie back-office | Transactions courtes ; `@Version` pour la concurrence |
| Administration (`/utilisateurs`, `/roles`, `/permissions`) | < 2 % | Opérations rares | Aucune optimisation nécessaire à court terme |
| Infrastructure (`/`, santé, info, OpenAPI) | < 2 % | Supervision, documentation | OpenAPI désactivé en prod (`prod` : Swagger off) |

```mermaid
pie showData
    title Trafic attendu par famille (%)
    "Liste articles" : 30
    "Fiche article + image" : 18
    "Auth et rafraîchissement" : 10
    "Commandes et clients" : 13
    "Fichiers" : 8
    "Écritures métier" : 8
    "Admin et infrastructure" : 5
    "Autres" : 8
```

### 9.2 Ratio lecture / écriture

| Nature | Part attendue | Conséquence de conception |
|---|---|---|
| Lectures (`GET`) | ≈ 85–90 % | `@Transactional(readOnly = true)` sur les services de lecture ; index orientés requêtes de liste ; cache HTTP à envisager sur les images |
| Écritures (`POST`, `PUT`, `PATCH`, `DELETE`) | ≈ 10–15 % | Transactions courtes ; verrouillage optimiste `@Version` suffisant ; pas de verrou pessimiste |

### 9.3 Endpoints « chauds » et points de vigilance

| Endpoint | Criticité | Risque | Mesure existante | Mesure future |
|---|---|---|---|---|
| `POST /api/v1/auth/connexion` | Élevée | Force brute, énumération | Message d'erreur identique, BCrypt coût 10 | Limitation de débit, verrouillage temporaire |
| `POST /api/v1/auth/rafraichir` | Élevée | Rejeu de jeton volé | Rotation + révocation globale | Purge des jetons expirés |
| `GET /api/v1/articles` | Élevée | Requêtes lentes si gros volume | Index, tri sur liste blanche, taille max 100 | Cache de liste ou curseur |
| `POST /api/v1/commandes` | Moyenne | Contention de stock | Transaction unique, contrôle de stock, `@Version` sur Article | Verrouillage optimiste explicite avec retry si conflits fréquents |
| `POST /api/v1/fichiers` | Moyenne | Épuisement disque, fichiers malveillants | 5 Mo max, magic bytes, UUID, compensation | Quota par utilisateur, antivirus, nettoyage des orphelins |
| `DELETE /api/v1/utilisateurs/{id}` | Faible | Verrouillage de l'administration | Garde-fous dernier admin | Journal d'audit des actions admin |
| `GET /api/v1/commandes` | Moyenne | Explosion combinatoire de filtres | Spécifications composables, période validée | Index composites (`statut`, `date_commande`, `client_id`) |

### 9.4 Fréquence des événements système

| Événement | Fréquence | Effet |
|---|---|---|
| Migration Flyway | 1 fois au premier démarrage, puis contrôle de checksum à chaque démarrage | Aucune écriture si schéma à jour |
| Validation Hibernate `ddl-auto=validate` | 1 fois à chaque démarrage | Échec au démarrage si écart de schéma |
| Seed `DataSeeder` | 1 fois par démarrage en dev/test (idempotent) | Crée les manquants, ne modifie jamais l'existant |
| Révocation de refresh tokens | À chaque déconnexion, changement de mot de passe, réutilisation détectée, désactivation/suppression | UPDATE ciblé ou global |
| Suppression physique après commit | À chaque suppression d'image/fichier ou remplacement d'image | 1 fichier supprimé |
| Rotation de refresh token | À chaque appel réussi à `/rafraichir` (≈ toutes les 15 min par session active) | 1 UPDATE + 1 INSERT |
| Expiration de JWT | 15 min après émission | Aucune écriture (stateless) |
| Rotation des logs | Selon configuration du serveur | `traceId` dans chaque ligne |

---

## 10. Synthèse et interprétation

1. **Interactions possibles** : 45 endpoints, 19 permissions, 4 profils d'accès, 26 types
   d'interactions internes, 3 ressources externes (PostgreSQL, disque, logs). Le catalogue de la
   section 3 sert de référence unique pour vérifier qu'aucun composant n'appelle un autre
   composant hors des couches prévues.
2. **Fréquence structurelle** : la moitié environ des endpoints (22/45) est accessible à un
   simple Lecteur ; 8 sont publics ; 6 seulement sont réservés à l'Admin. La granularité RBAC
   est donc bien proportionnée : lecture large, écriture encadrée, administration isolée.
3. **Fréquence observée** : les tests concentrent leurs efforts sur les zones à règles
   (utilisateurs, auth, fichiers, commandes) plutôt que sur les lectures simples ; le smoke
   test, lui, épouse les parcours client. Les deux se complètent et convergent vers 68 tests
   verts et 181 vérifications OK.
4. **Fréquence attendue** : le trafic réel sera dominé par les lectures (catalogue, fiches,
   images), avec environ un appel d'authentification/rafraîchissement pour plusieurs lectures.
   Les optimisations prioritaires sont donc côté lecture (index, pagination, cache d'image) et
   côté sécurité des endpoints d'authentification (limitation de débit).
5. **Ce que la fréquence ne dit pas** : elle ne mesure ni la criticité métier (supprimer le
   dernier admin est rare mais critique) ni le coût des erreurs (un 500 est rare dans les tests
   mais doit être surveillé). Les matrices de rôles et les machines à états complètent cette
   lecture quantitative par une lecture de risque.

Voir les résultats détaillés et leur interprétation dans
[`resultats-et-interpretations.md`](resultats-et-interpretations.md).
