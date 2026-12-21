# Sécurité : JWT, sessions de rafraîchissement, RBAC et CORS

> Ce document explique le modèle de sécurité complet de l'API : authentification stateless par
> jeton d'accès JWT, jetons de rafraîchissement opaques avec rotation et détection de
> réutilisation, contrôle d'accès par permissions (`@PreAuthorize`), garde-fous
> d'administration et politique CORS. Dernière mise à jour : 20 décembre 2026.

---

## 1. Vue d'ensemble

```text
Client ──(1) POST /auth/connexion──────────────► AuthService
   ▲                                               │ vérifie BCrypt (DaoAuthenticationProvider)
   │                                               │ génère accessToken JWT (15 min)
   │                                               │ crée refreshToken opaque (7 j), stocke SHA-256
   │◄── accessToken + refreshToken + utilisateur ─┘
   │
   ├──(2) Requête API : Authorization: Bearer <accessToken>
   │        RequestIdFilter → JwtAuthenticationFilter
   │          ├─ vérifie signature + iss + exp (JwtService, JJWT)
   │          ├─ recharge l'utilisateur, ses rôles et permissions EN BASE à chaque requête
   │          └─ peuple SecurityContext (autorités = ROLE_<rôle> + codes de permissions)
   │        SecurityFilterChain → @PreAuthorize("hasAuthority('...')") → contrôleur
   │
   └──(3) accessToken expiré : POST /auth/rafraichir { refreshToken }
            RefreshTokenService : rotation (ancien révoqué, nouveau émis), détection de réutilisation
```

Choix structurants :

| Décision | Justification |
|---|---|
| API **stateless** (`SessionCreationPolicy.STATELESS`) | Aucun cookie de session, scalable horizontalement ; le jeton porte l'identité. |
| **CSRF désactivé** | Sans cookie de session, un site tiers ne peut pas faire envoyer automatiquement l'en-tête `Authorization`. |
| `formLogin`, `httpBasic`, `logout` désactivés | API JSON pure ; l'authentification et la déconnexion passent par `/api/v1/auth/*`. |
| Mots de passe **BCrypt** (coût par défaut 10) | Hachage lent et salé, résistant aux attaques par force brute. |
| Jeton d'accès **court** (15 min) + jeton de rafraîchissement **long** (7 j) révocable | Compromis entre sécurité (vol de JWT limité dans le temps) et confort (pas de reconnexion toutes les 15 min). |
| Jeton de rafraîchissement **opaque**, haché SHA-256 en base | Un vol de la table `refresh_tokens` ne permet pas de rejouer les jetons ; révocable individuellement ou globalement. |
| **Rechargement en base à chaque requête** (`JwtAuthenticationFilter`) | Un changement de rôle, une désactivation ou une suppression prennent effet **immédiatement**, même avec un jeton déjà émis. |
| Permissions fines (`*_READ`, `*_CREATE`…) | Contrôle précis par `@PreAuthorize` ; les rôles ne sont que des regroupements. |
| 401 générique | Ne révèle jamais si l'email existe ou si le compte est désactivé. |

---

## 2. Jeton d'accès JWT (`JwtService`)

- **Algorithme** : HMAC-SHA, choisi selon la taille de la clé décodée : `HS512` si ≥ 512 bits
  (cas nominal avec `openssl rand -base64 64`), sinon `HS384` (≥ 384), sinon `HS256` (≥ 256).
  En dessous de 256 bits, `JwtService` refuse de démarrer (`IllegalStateException`).
- **Clé** : `app.jwt.secret` (`JWT_SECRET`), chaîne Base64 décodée en octets.
- **Claims émis** :

| Claim | Contenu |
|---|---|
| `iss` | Émetteur (`app.jwt.issuer`, défaut `demo-rest-api`) — **exigé** à la vérification |
| `sub` | Email de l'utilisateur |
| `uid` | Identifiant technique de l'utilisateur |
| `roles` | Liste triée des noms de rôles (information lisible ; les autorités réelles sont rechargées de la base) |
| `iat` / `exp` | Émission / expiration (`app.jwt.access-token-ttl`, défaut 15 min) |
| `jti` | UUID unique du jeton |

- **Vérification** : `Jwts.parser().verifyWith(cle).requireIssuer(emetteur)`. Toute `JwtException`
  (signature altérée, jeton expiré, malformé) est convertie en `Optional.empty()` → contexte non
  authentifié → 401 `NON_AUTHENTIFIE`. Le détail n'est journalisé qu'en `DEBUG`.
- **Réponse d'authentification** (`AuthResponse`) : `accessToken`, `refreshToken`, `tokenType`
  (`"Bearer"`), `expiresIn` (secondes), `utilisateur`.

---

## 3. Jeton de rafraîchissement (`RefreshTokenService`)

- Génération : **64 octets aléatoires** (`SecureRandom`), encodés en Base64 URL sans padding
  (≈ 86 caractères). Le jeton en clair n'est renvoyé qu'une fois au client.
- Stockage : table `refresh_tokens` avec `token_hash = SHA-256(jeton)` (hexadécimal, 64 car.),
  `utilisateur_id`, `date_expiration` (`app.jwt.refresh-token-ttl`, défaut 7 jours),
  `revoque` (booléen).
- **Rotation** : chaque `POST /api/v1/auth/rafraichir` valide révoque l'ancien jeton
  (`revoque = true`) et en émet un nouveau. Un jeton de rafraîchissement ne sert donc qu'une fois.
- **Détection de réutilisation** : si un jeton déjà révoqué est présenté, **toutes** les sessions
  de l'utilisateur sont révoquées (`revoquerTousParUtilisateur`) et la réponse est 401
  `AUTHENTIFICATION_ECHOUEE` (« Jeton de rafraîchissement déjà utilisé : toutes les sessions ont
  été révoquées par sécurité. »).
- **Expiration** : un jeton expiré est marqué révoqué puis refusé (401).
- **Compte désactivé** : tous ses jetons sont révoqués puis refusé (401).
- **Atomicité de la révocation** : `AuthService.rafraichir` et `RefreshTokenService.rafraichir`
  sont annotés `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que
  la révocation en masse soit **validée en base** même si l'exception 401 est ensuite levée.
  (Sans cela, le rollback annulerait la révocation de sécurité.)
- **Déconnexion** : `POST /api/v1/auth/deconnexion` marque le jeton fourni comme révoqué
  (silencieux si inconnu). Un jeton d'accès déjà émis reste valide jusqu'à son expiration
  (≤ 15 min) : c'est le compromis stateless assumé.
- **Révocation globale** (`revoquerTous`) déclenchée par : changement de mot de passe,
  réinitialisation par un administrateur, désactivation, suppression d'un utilisateur,
  réutilisation détectée.

| État du jeton présenté à `/rafraichir` | Comportement |
|---|---|
| Inconnu (jamais émis ou altéré) | 401, aucun effet |
| Actif et non expiré, compte actif | Rotation : ancien révoqué + nouveau jeton + nouvel `accessToken` |
| Déjà révoqué (réutilisation) | 401 + révocation de **toutes** les sessions de l'utilisateur |
| Expiré | 401 + jeton marqué révoqué |
| Compte désactivé | 401 + révocation de tous les jetons de l'utilisateur |

La table `refresh_tokens` a une clé étrangère `ON DELETE CASCADE` vers `utilisateurs` et
`RefreshTokenRepository.revoquerTousParUtilisateur` effectue une mise à jour groupée
(`@Modifying(flushAutomatically = true)`).

---

## 4. Filtre JWT et contexte de sécurité

`JwtAuthenticationFilter` (étend `OncePerRequestFilter`, placé avant
`UsernamePasswordAuthenticationFilter`) :

1. Lit `Authorization: Bearer <jeton>`. Absent, mal préfixé ou vide → passe au filtre suivant
   sans authentifier (l'accès sera refusé par `authorizeHttpRequests` si l'URL est protégée).
2. Extrait le sujet (`sub`) via `JwtService.extraireSujet`.
3. Charge l'utilisateur via `CustomUserDetailsService.loadUserByUsername(email)` →
   `UtilisateurRepository.findByEmailAvecDroits` (`@EntityGraph` rôles + permissions, email
   normalisé en minuscules).
4. Si le compte est actif (`isEnabled()`), construit un `UsernamePasswordAuthenticationToken`
   avec les autorités de `UserPrincipal` et le place dans le `SecurityContext`.
   Sinon (désactivé) ou utilisateur introuvable, vide le contexte.
5. Poursuit la chaîne.

`UserPrincipal` (record `UserDetails`) expose :

- `getAuthorities()` : `ROLE_<NOM>` pour chaque rôle **et** chaque code de permission tel quel
  (`ARTICLE_READ`, `UTILISATEUR_MANAGE`…). Les contrôleurs utilisent
  `hasAuthority('<PERMISSION>')` ; `hasRole('ADMIN')` fonctionnerait aussi via le préfixe `ROLE_`.
- `isEnabled()` = `actif` ; les autres drapeaux (`accountNonExpired`, etc.) sont vrais.

Conséquence vérifiée par les tests : **un jeton émis avant un changement de rôle porte
immédiatement les nouveaux droits** (promotion `LECTEUR → GESTIONNAIRE` ou l'inverse), et un
compte désactivé ou supprimé est refusé (401) dès la requête suivante, sans attendre l'expiration
du JWT.

---

## 5. Règles d'accès par URL (`SecurityConfig`)

| Motif | Accès |
|---|---|
| `OPTIONS /**` | Public (pré-vérification CORS) |
| `/`, `/actuator/health`, `/actuator/health/**`, `/actuator/info` | Public |
| `/api/v1/auth/inscription`, `/api/v1/auth/connexion`, `/api/v1/auth/rafraichir` | Public |
| `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs/**`, `/v3/api-docs.yaml` | Public (désactivés en prod) |
| **Tout le reste** | Authentifié (JWT valide obligatoire) |

Puis, au niveau de chaque méthode de contrôleur, `@PreAuthorize("hasAuthority('...')")` applique
le contrôle fin par permission (voir [`api-endpoints.md`](api-endpoints.md)).

Points d'attention :

- `/api/v1/auth/deconnexion`, `/api/v1/auth/moi`, `/api/v1/auth/mot-de-passe` exigent un JWT
  valide (règle `anyRequest().authenticated()`).
- `/actuator/info` est public mais `management.endpoints.web.exposure.include=health,info`
  limite les endpoints exposés ; en prod, seul `health` est exposé.
- Les 401 et 403 de la chaîne de filtres sont écrits par `RestAuthenticationEntryPoint` /
  `RestAccessDeniedHandler` via `SecurityErrorWriter` (JSON `application/problem+json`,
  champs identiques à `GlobalExceptionHandler`, `code` = `NON_AUTHENTIFIE` ou `ACCES_REFUSE`).
- Un 403 `@PreAuthorize` (méthode) est intercepté par `GlobalExceptionHandler` (même code
  `ACCES_REFUSE`, même format).

---

## 6. RBAC : rôles et permissions

### 6.1 Catalogue des 19 permissions (`PermissionCode`)

| Catégorie | Code | Description |
|---|---|---|
| ARTICLE | `ARTICLE_READ` | Consulter les articles |
| ARTICLE | `ARTICLE_CREATE` | Créer un article |
| ARTICLE | `ARTICLE_UPDATE` | Modifier un article et son image |
| ARTICLE | `ARTICLE_DELETE` | Supprimer un article |
| CLIENT | `CLIENT_READ` | Consulter les clients |
| CLIENT | `CLIENT_CREATE` | Créer un client |
| CLIENT | `CLIENT_UPDATE` | Modifier un client |
| CLIENT | `CLIENT_DELETE` | Supprimer un client |
| COMMANDE | `COMMANDE_READ` | Consulter les commandes |
| COMMANDE | `COMMANDE_CREATE` | Créer une commande |
| COMMANDE | `COMMANDE_UPDATE` | Modifier une commande et son statut |
| COMMANDE | `COMMANDE_DELETE` | Supprimer une commande |
| FICHIER | `FICHIER_READ` | Consulter et télécharger les fichiers |
| FICHIER | `FICHIER_UPLOAD` | Déposer un fichier |
| FICHIER | `FICHIER_DELETE` | Supprimer un fichier |
| ADMINISTRATION | `UTILISATEUR_READ` | Consulter les utilisateurs |
| ADMINISTRATION | `UTILISATEUR_MANAGE` | Créer, modifier, désactiver et supprimer les utilisateurs |
| ADMINISTRATION | `ROLE_READ` | Consulter les rôles |
| ADMINISTRATION | `PERMISSION_READ` | Consulter les permissions |

### 6.2 Rôles (`RoleName`)

| Rôle | Permissions |
|---|---|
| `ADMIN` | Les 19 |
| `GESTIONNAIRE` | 17 : toutes sauf `UTILISATEUR_READ` et `UTILISATEUR_MANAGE` |
| `LECTEUR` | 4 : `ARTICLE_READ`, `CLIENT_READ`, `COMMANDE_READ`, `FICHIER_READ` |

Un utilisateur peut cumuler plusieurs rôles (ensemble `Set<Role>`). Ses permissions effectives
sont l'union des permissions de ses rôles (`UserPrincipal.depuis`).

### 6.3 Matrice synthétique rôle × domaine

| Domaine | ADMIN | GESTIONNAIRE | LECTEUR |
|---|---|---|---|
| Articles (lire) | oui | oui | oui |
| Articles (créer / modifier / image / supprimer) | oui | oui | **non** (403) |
| Clients (lire) | oui | oui | oui |
| Clients (créer / modifier / supprimer) | oui | oui | **non** |
| Commandes (lire) | oui | oui | oui |
| Commandes (créer / modifier / statut / supprimer) | oui | oui | **non** |
| Fichiers (lire / afficher / télécharger) | oui | oui | oui |
| Fichiers (uploader / supprimer) | oui | oui | **non** |
| Rôles / permissions (lire) | oui | oui | **non** |
| Utilisateurs (lire / gérer) | oui | **non** | **non** |

---

## 7. Garde-fous d'administration (`UtilisateurService`)

- **Auto-suppression interdite** : un administrateur ne peut pas supprimer son propre compte
  (400 `REGLE_METIER_NON_RESPECTEE`).
- **Auto-désactivation / retrait de son propre rôle ADMIN interdit** : passer son propre compte
  à `actif=false` ou retirer `ADMIN` de ses rôles est refusé.
- **Dernier administrateur actif protégé** : impossible de désactiver, rétrograder ou supprimer
  le dernier compte actif portant `ADMIN` (400).
- **Email unique** insensible à la casse (normalisé en minuscules, 409 `RESSOURCE_EN_DOUBLE`).
- **Rôles validés** : noms acceptés sans tenir compte de la casse, espaces retirés ; rôle inconnu →
  400 `REGLE_METIER_NON_RESPECTEE` listant les rôles valides ; ensemble vide → 400 validation.
- **Désactivation** : révoque toutes les sessions de rafraîchissement ; le JWT en cours devient
  inutilisable immédiatement (compte rechargé à chaque requête).
- **Suppression** : révoque les jetons puis supprime le compte (les jetons sont aussi supprimés
  par `ON DELETE CASCADE`).
- **Réinitialisation de mot de passe / changement de mot de passe** : révoque toutes les
  sessions ; l'ancien mot de passe est refusé, le nouveau accepté.
- **Changement de son propre mot de passe** (`PUT /api/v1/auth/mot-de-passe`) : vérifie l'ancien
  mot de passe, refuse un nouveau mot de passe identique à l'ancien, applique la politique de
  robustesse (8–72 caractères, au moins une minuscule, une majuscule et un chiffre).
- **Inscription publique** : attribue toujours et uniquement le rôle `LECTEUR`, compte actif,
  confirmation du mot de passe obligatoire, email unique.

---

## 8. Politique CORS

Configurée dans `SecurityConfig.corsConfigurationSource()` à partir de
`app.cors.allowed-origins` :

| Réglage | Valeur |
|---|---|
| Origines autorisées | `app.cors.allowed-origins` (dev : `http://localhost:3000,http://localhost:5173` ; prod : variable `CORS_ALLOWED_ORIGINS`, vide par défaut) |
| Méthodes | `GET, POST, PUT, PATCH, DELETE, OPTIONS` |
| En-têtes autorisés | `Authorization, Content-Type, Accept, X-Request-Id` |
| En-têtes exposés | `Content-Disposition, X-Request-Id, Location` |
| Cookies (`allowCredentials`) | `false` (les identifiants passent par `Authorization`) |
| Pré-vérification en cache | `maxAge = 3600` s |

Une origine non listée reçoit un refus CORS (403) ; les pré-vérifications `OPTIONS` sont
publiques. Comportement vérifié dans `AuthSecuriteIntegrationTest.cors_preflight_autorise_les_origines_configurees`
(origine autorisée : 200 + `Access-Control-Allow-Origin` ; origine inconnue : 403).

---

## 9. Journalisation et secrets

- Les échecs de connexion sont journalisés en `WARN` (email et message, **jamais** le mot de
  passe) ; les jetons JWT rejetés en `DEBUG` uniquement.
- Aucun jeton, mot de passe ou condensé n'apparaît dans les réponses (`UtilisateurResponse`
  n'expose ni `motDePasse`, ni `accessToken`, ni `refreshToken` — vérifié par les tests).
- `JWT_SECRET` et `DB_PASSWORD` vivent dans `.env` (ignoré par Git) ou dans l'environnement.
- En cas de fuite suspectée de `JWT_SECRET` : rotation de la clé (tous les jetons d'accès
  deviennent invalides) et révocation des sessions en base si nécessaire.

---

## 10. Couverture par les tests

- `AuthSecuriteIntegrationTest` (15 tests) : connexion des 3 rôles, message d'erreur identique
  (mauvais mot de passe / email inconnu), validation 400, `/moi`, 401 sans jeton + `X-Request-Id`,
  JWT malformé / signature altérée, inscription (rôle `LECTEUR`), confirmation différente /
  mot de passe faible, rotation + hachage SHA-256 en base + réutilisation révoquant tout,
  déconnexion, changement de mot de passe, RBAC par rôle, CORS, accueil et santé publics.
- `UtilisateurIntegrationTest` (9 tests) : prise en compte immédiate d'un changement de rôle avec
  l'ancien jeton, réinitialisation, désactivation, garde-fous admin, suppression, filtres.
- `FichierIntegrationTest` : permissions `LECTEUR` / `GESTIONNAIRE` sur upload et suppression.

Interprétation et résultats détaillés : [`tests-et-qualite.md`](tests-et-qualite.md).
