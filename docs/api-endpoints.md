# Inventaire complet des endpoints HTTP

> Référence exhaustive des **45 endpoints** de l'API `demo-rest-api` (41 endpoints applicatifs et
> 4 endpoints d'infrastructure, version `/api/v1`).
> Toutes les réponses sont en JSON (sauf le contenu binaire des images) ; les erreurs suivent
> le format RFC 9457 décrit dans [`erreurs.md`](erreurs.md).
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Conventions générales

### 1.1 URL et en-têtes

- Base : `http://localhost:8080` (profil `dev`).
- En-tête d'authentification : `Authorization: Bearer <accessToken>` (sauf endpoints publics).
- En-tête de traçabilité : `X-Request-Id` (optionnel en entrée, toujours présent en sortie).
- Types de contenu : `application/json` (UTF-8), `multipart/form-data` pour les uploads,
  `application/problem+json` pour les erreurs.
- Dates JSON : ISO-8601 UTC (ex. `2026-12-20T15:42:10.123456Z`).

### 1.2 Pagination, tri, recherche

Tous les endpoints de liste renvoient un `PageResponse<T>` :

```json
{
  "contenu": [],
  "page": 0,
  "taille": 10,
  "totalElements": 10,
  "totalPages": 1,
  "premiere": true,
  "derniere": true,
  "nombreElements": 10,
  "vide": false
}
```

Paramètres communs :

| Paramètre | Type | Défaut | Règles |
|---|---|---|---|
| `page` | entier | `0` | ≥ 0, sinon 400 `REGLE_METIER_NON_RESPECTEE` |
| `size` | entier | `10` | 1 à 100, sinon 400 |
| `sort` | liste `champ,direction` | variable | Répétable (`?sort=prix,asc&sort=libelle,desc`). Sans direction : `asc`. Champs hors **liste blanche** ou direction invalide → 400 `TRI_INVALIDE`. |

Astuce Spring MVC : `?sort=prix,desc` est éclaté en `["prix", "desc"]` ; `PageUtils.normaliserTris`
reconstitue les paires avant validation.

### 1.3 Recherche textuelle

Les filtres `recherche` effectuent un `LIKE %…%` insensible à la casse ; les caractères `%`,
`_` et `\` sont échappés (un `%` recherché ne sert pas de joker).

### 1.4 Codes de retour récurrents

| Code | Signification |
|---|---|
| 200 | Succès (lecture, modification, changement de statut) |
| 201 | Création (`Location` pointe vers la ressource) — sauf inscription : 201 sans `Location` |
| 204 | Succès sans contenu (suppression, mot de passe, déconnexion) |
| 400 | Validation, règle métier, tri invalide, paramètre invalide, corps illisible, multipart invalide |
| 401 | Non authentifié ou échec d'authentification |
| 403 | Permission insuffisante |
| 404 | Ressource ou chemin introuvable |
| 405 | Méthode non supportée (+ en-tête `Allow`) |
| 409 | Doublon, conflit d'intégrité ou de concurrence |
| 413 | Fichier trop volumineux (conteneur) |
| 415 | Type de média non supporté |

---

## 2. Accueil, santé et documentation

| Méthode | URL | Accès | Réponse | Description |
|---|---|---|---|---|
| GET | `/` | Public | 200 `ApiInfoResponse` | `{nom, version:"v1", description, documentation:"/swagger-ui.html", sante:"/actuator/health"}` |
| GET | `/actuator/health` | Public | 200 `{status:"UP"}` | Santé (détails masqués) |
| GET | `/actuator/info` | Public | 200 | Informations `info.app.*` (exposé seulement en dev/test) |
| GET | `/swagger-ui.html` | Public (dev) | HTML | Console Swagger UI |
| GET | `/v3/api-docs` | Public (dev) | JSON | Contrat OpenAPI 3 |

---

## 3. Authentification (`/api/v1/auth`) — 6 endpoints

| Méthode | URL | Accès | Corps | Réponses |
|---|---|---|---|---|
| POST | `/inscription` | Public | `InscriptionRequest` | 201 `AuthResponse` · 400 validation ou confirmation différente · 409 email déjà pris |
| POST | `/connexion` | Public | `ConnexionRequest` | 200 `AuthResponse` · 400 validation · 401 `AUTHENTIFICATION_ECHOUEE` |
| POST | `/rafraichir` | Public | `RafraichirTokenRequest` | 200 `AuthResponse` (rotation) · 401 invalid/expired/reused/disabled |
| POST | `/deconnexion` | JWT | `DeconnexionRequest` | 204 · 400 validation · 401 |
| GET | `/moi` | JWT | — | 200 `UtilisateurResponse` · 401 |
| PUT | `/mot-de-passe` | JWT | `ChangementMotDePasseRequest` | 204 · 400 validation ou ancien mot de passe incorrect / identique · 401 |

### DTO

**`InscriptionRequest`** : `nom` (obligatoire, ≤ 100), `prenom` (obligatoire, ≤ 100),
`email` (obligatoire, email valide, ≤ 150, normalisé en minuscules), `telephone` (≤ 30, optionnel),
`motDePasse` (obligatoire, 8–72 car., au moins une minuscule, une majuscule et un chiffre),
`confirmationMotDePasse` (obligatoire, doit être identique). Le compte créé est actif et reçoit
le rôle `LECTEUR`.

**`ConnexionRequest`** : `email` (obligatoire, email valide, ≤ 150), `motDePasse` (obligatoire).

**`RafraichirTokenRequest` / `DeconnexionRequest`** : `refreshToken` (obligatoire).

**`ChangementMotDePasseRequest`** : `ancienMotDePasse` (obligatoire), `nouveauMotDePasse`
(obligatoire, 8–72 car., minuscule + majuscule + chiffre ; différent de l'ancien ; révoque toutes
les sessions).

**`AuthResponse`** :

```json
{
  "accessToken": "<jwt>",
  "refreshToken": "<jeton opaque>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "utilisateur": { }
}
```

`utilisateur` est un `UtilisateurResponse` : `id`, `nom`, `prenom`, `email`, `telephone`, `actif`,
`roles` (liste de `{id, nom, description, permissions:[codes]}`), `permissions` (ensemble des
codes effectifs), `createdAt`, `updatedAt`. **Jamais** de mot de passe ni de jeton dans cet objet.

---

## 4. Articles (`/api/v1/articles`) — 8 endpoints

| Méthode | URL | Permission | Corps | Réponses |
|---|---|---|---|---|
| GET | `` | `ARTICLE_READ` | — | 200 `PageResponse<ArticleResponse>` · 400 |
| GET | `/{id}` | `ARTICLE_READ` | — | 200 `ArticleResponse` · 400 id invalide · 404 |
| POST | `` | `ARTICLE_CREATE` | `ArticleRequest` | 201 `ArticleResponse` + `Location: /api/v1/articles/{id}` · 400 |
| PUT | `/{id}` | `ARTICLE_UPDATE` | `ArticleRequest` | 200 `ArticleResponse` · 400 · 404 |
| DELETE | `/{id}` | `ARTICLE_DELETE` | — | 204 · 400 si article utilisé dans une commande · 404 |
| POST | `/{id}/image` | `ARTICLE_UPDATE` | multipart `fichier` | 200 `ArticleResponse` (image déposée ou remplacée) · 400 fichier invalide · 404 article |
| GET | `/{id}/image` | `ARTICLE_READ` | — | 200 image `inline` · 404 article ou image absente |
| DELETE | `/{id}/image` | `ARTICLE_UPDATE` | — | 204 · 404 article ou image absente |

**Filtres de liste** (`ArticleFilter`) : `recherche` (libellé ou description), `categorie`
(`PAPETERIE`, `FOURNITURES`, `INFORMATIQUE`, `MOBILIER`, `AUTRE`), `prixMin`, `prixMax`,
`stockMin`, `stockMax`, `enStock=true` (stock > 0). Une valeur hors énumération ou non numérique
→ 400 `VALIDATION_ECHOUEE` avec `erreurs`.

**Tri** : `id, libelle, prix, poids, stock, categorie, createdAt, updatedAt` (défaut `libelle,asc`).

**`ArticleRequest`** :

| Champ | Type | Contraintes |
|---|---|---|
| `libelle` | string | obligatoire, ≤ 150 |
| `description` | string | ≤ 1000, optionnel |
| `poids` | nombre | obligatoire, ≥ 0 |
| `prix` | décimal | obligatoire, ≥ 0, max 10 chiffres entiers et 2 décimales |
| `stock` | entier | obligatoire, ≥ 0 |
| `categorie` | enum | obligatoire (`CategorieArticle`) |

**`ArticleResponse`** : `id`, `libelle`, `description`, `poids`, `prix`, `stock`, `categorie`,
`image` (`FichierResponse` ou `null`), `createdAt`, `updatedAt`.

**Règles spécifiques** :

- Supprimer un article utilisé dans au moins une ligne de commande → 400
  `REGLE_METIER_NON_RESPECTEE` (« il est utilisé dans une ou plusieurs commandes »).
- Supprimer un article supprime aussi son image (métadonnées `fichiers` + fichier physique
  après commit).
- Déposer une image sur un article qui en possède déjà une : la nouvelle est enregistrée,
  l'article pointe dessus, l'ancienne image est supprimée.
- `GET /{id}/image` sans image associée → 404 « Aucune image n'est associée à l'article : {id} ».
- `DELETE /{id}/image` sans image → 404.

---

## 5. Clients (`/api/v1/clients`) — 5 endpoints

| Méthode | URL | Permission | Corps | Réponses |
|---|---|---|---|---|
| GET | `` | `CLIENT_READ` | — | 200 `PageResponse<ClientResponse>` · 400 |
| GET | `/{id}` | `CLIENT_READ` | — | 200 `ClientResponse` · 404 |
| POST | `` | `CLIENT_CREATE` | `ClientRequest` | 201 + `Location` · 400 · 409 email déjà utilisé |
| PUT | `/{id}` | `CLIENT_UPDATE` | `ClientRequest` | 200 `ClientResponse` · 400 · 404 · 409 |
| DELETE | `/{id}` | `CLIENT_DELETE` | — | 204 · 400 si le client possède des commandes · 404 |

**Filtres** (`ClientFilter`) : `recherche` (nom, prénom, email, téléphone, adresse), `vip`
(`true`/`false`).

**Tri** : `id, nom, prenom, email, adresse, vip, createdAt, updatedAt` (défaut `nom,asc`).

**`ClientRequest`** : `nom` (obligatoire, ≤ 100), `prenom` (obligatoire, ≤ 100), `email`
(obligatoire, email valide, ≤ 150, normalisé en minuscules ; unicité insensible à la casse),
`telephone` (≤ 30), `adresse` (≤ 100), `vip` (`Boolean`, optionnel, défaut `false`).

> Jackson 3 refuse un primitif absent : `vip` est volontairement un wrapper `Boolean`. Un champ
> `vip` omis donne `false` ; un type incorrect (ex. chaîne) donne 400 `CORPS_REQUETE_INVALIDE`.

**`ClientResponse`** : `id`, `nom`, `prenom`, `email`, `telephone`, `adresse`, `vip`, `createdAt`,
`updatedAt`.

---

## 6. Commandes (`/api/v1/commandes`) — 6 endpoints

| Méthode | URL | Permission | Corps | Réponses |
|---|---|---|---|---|
| GET | `` | `COMMANDE_READ` | — | 200 `PageResponse<CommandeSummaryResponse>` (sans lignes) · 400 |
| GET | `/{id}` | `COMMANDE_READ` | — | 200 `CommandeResponse` (avec lignes) · 404 |
| POST | `` | `COMMANDE_CREATE` | `CommandeRequest` | 201 + `Location` · 400 · 404 client/article |
| PUT | `/{id}` | `COMMANDE_UPDATE` | `CommandeRequest` | 200 · 400 si statut ≠ `EN_ATTENTE`, stock insuffisant… · 404 |
| PATCH | `/{id}/statut` | `COMMANDE_UPDATE` | `StatutCommandeRequest` | 200 `CommandeResponse` · 400 transition invalide / statut identique · 404 |
| DELETE | `/{id}` | `COMMANDE_DELETE` | — | 204 si `EN_ATTENTE` ou `ANNULEE` · 400 autre statut · 404 |

**Filtres** (`CommandeFilter`) : `recherche` (référence, nom/prénom/email du client), `statut`
(enum `StatutCommande`), `clientId`, `dateDebut`, `dateFin` (dates ISO `AAAA-MM-JJ`, bornes
incluses en UTC : `dateDebut` à 00:00:00, `dateFin` exclue le lendemain à 00:00:00). Si
`dateDebut > dateFin` → 400 `REGLE_METIER_NON_RESPECTEE`.

**Tri** : `id, reference, statut, dateCommande, montantTotal, createdAt, updatedAt`
(défaut `dateCommande,desc`).

**`CommandeRequest`** : `clientId` (obligatoire), `lignes` (liste non vide d'objets
`LigneCommandeRequest` : `articleId` obligatoire, `quantite` obligatoire ≥ 1).

**`StatutCommandeRequest`** : `statut` (obligatoire, enum `StatutCommande`).

**`CommandeSummaryResponse`** : `id`, `reference`, `clientId`, `clientNomComplet`, `statut`,
`dateCommande`, `montantTotal`.

**`CommandeResponse`** : les mêmes champs + `clientEmail`, `lignes` (liste de
`LigneCommandeResponse` : `id`, `articleId`, `articleLibelle`, `quantite`, `prixUnitaire`,
`sousTotal`), `createdAt`, `updatedAt`.

**Règles métier vérifiées** :

1. **Création** : le client et chaque article doivent exister (404 sinon) ; un même article ne
   peut apparaître deux fois dans les lignes (400, regroupez les quantités) ; stock suffisant
   exigé pour chaque ligne (400 avec quantités demandée/disponible) ; le stock est **décrémenté** ;
   le `prixUnitaire` est copié du prix courant de l'article (**historisé**) ; `montantTotal` =
   Σ(quantité × prix unitaire) calculé côté serveur ; statut initial `EN_ATTENTE` ;
   référence provisoire puis `CMD-AAAA-NNNNNN` générée après le premier `flush`.
2. **Modification** (PUT) : uniquement au statut `EN_ATTENTE` ; le stock des anciennes lignes est
   restauré, les lignes sont reconstruites (mêmes contrôles qu'à la création), le total recalculé,
   la référence conservée.
3. **Changement de statut** (PATCH) : machine à états stricte :

| Statut actuel | Statuts autorisés |
|---|---|
| `EN_ATTENTE` | `CONFIRMEE`, `ANNULEE` |
| `CONFIRMEE` | `EN_PREPARATION`, `ANNULEE` |
| `EN_PREPARATION` | `EXPEDIEE`, `ANNULEE` |
| `EXPEDIEE` | `LIVREE` |
| `LIVREE` | aucune (terminal) |
| `ANNULEE` | aucune (terminal) |

   Statut identique → 400 (« La commande est déjà au statut … »). Passage à `ANNULEE` →
   **restauration du stock**. Les prix historisés ne changent jamais.
4. **Suppression** (DELETE) : autorisée pour `EN_ATTENTE` (le stock est restauré) ou `ANNULEE`
   (déjà restauré lors de l'annulation) ; refusée pour tout autre statut (400). Les lignes sont
   supprimées en cascade (`orphanRemoval`).

---

## 7. Fichiers (`/api/v1/fichiers`) — 6 endpoints

| Méthode | URL | Permission | Corps | Réponses |
|---|---|---|---|---|
| POST | `` | `FICHIER_UPLOAD` | multipart `fichier` | 201 `FichierResponse` + `Location: /api/v1/fichiers/{id}` · 400 fichier vide/type/taille · 413 conteneur · 400 `PARTIE_MANQUANTE` |
| GET | `` | `FICHIER_READ` | — | 200 `PageResponse<FichierResponse>` · 400 |
| GET | `/{id}` | `FICHIER_READ` | — | 200 `FichierResponse` · 404 |
| GET | `/{id}/contenu` | `FICHIER_READ` | — | 200 contenu binaire `inline` · 404 · 500 stockage |
| GET | `/{id}/telecharger` | `FICHIER_READ` | — | 200 contenu binaire `attachment` · 404 · 500 stockage |
| DELETE | `/{id}` | `FICHIER_DELETE` | — | 204 · 400 si utilisé comme image d'un article · 404 |

**Filtres** (`FichierFilter`) : `recherche` (nom d'origine), `typeContenu` (égalité, casse
ignorée : `IMAGE/GIF` → `image/gif`).

**Tri** : `id, nomOriginal, typeContenu, taille, createdAt, updatedAt` (défaut `createdAt,desc`).

**`FichierResponse`** : `id`, `nomOriginal`, `typeContenu`, `taille`, `hashSha256`, `uploadePar`,
`urlContenu` (`/api/v1/fichiers/{id}/contenu`), `urlTelechargement`
(`/api/v1/fichiers/{id}/telecharger`), `createdAt`.

**Contraintes d'upload** : parties multipart nommée `fichier` ; types acceptés `image/jpeg`,
`image/png`, `image/gif`, `image/webp` déterminés par les **magic bytes** (le type déclaré et
l'extension sont ignorés) ; taille maximale 5 Mo ; nom d'origine nettoyé (chemin retiré, caractères
de contrôle supprimés, 200 caractères max, défaut `fichier.<ext>`). Détails complets et en-têtes
de réponse : [`fichiers-images.md`](fichiers-images.md).

---

## 8. Utilisateurs (`/api/v1/utilisateurs`) — 6 endpoints (ADMIN)

| Méthode | URL | Permission | Corps | Réponses |
|---|---|---|---|---|
| GET | `` | `UTILISATEUR_READ` | — | 200 `PageResponse<UtilisateurResponse>` · 400 |
| GET | `/{id}` | `UTILISATEUR_READ` | — | 200 `UtilisateurResponse` · 404 |
| POST | `` | `UTILISATEUR_MANAGE` | `UtilisateurCreateRequest` | 201 + `Location` · 400 validation/rôle inconnu · 409 email |
| PUT | `/{id}` | `UTILISATEUR_MANAGE` | `UtilisateurUpdateRequest` | 200 `UtilisateurResponse` · 400 garde-fou/rôle inconnu · 404 · 409 |
| PUT | `/{id}/mot-de-passe` | `UTILISATEUR_MANAGE` | `ReinitialisationMotDePasseRequest` | 204 · 400 validation · 404 |
| DELETE | `/{id}` | `UTILISATEUR_MANAGE` | — | 204 · 400 auto-suppression ou dernier admin · 404 |

**Filtres** (`UtilisateurFilter`) : `recherche` (nom, prénom, email), `role` (nom de rôle, casse
ignorée), `actif` (`true`/`false`).

**Tri** : `id, nom, prenom, email, actif, createdAt, updatedAt` (défaut `nom,asc`).

**`UtilisateurCreateRequest`** : `nom`, `prenom` (obligatoires, ≤ 100), `email` (obligatoire,
email valide, ≤ 150), `telephone` (≤ 30), `motDePasse` (8–72, minuscule + majuscule + chiffre),
`roles` (ensemble non vide de noms de rôles, casse ignorée), `actif` (`Boolean`, optionnel,
défaut `true`).

**`UtilisateurUpdateRequest`** : `nom`, `prenom`, `email`, `telephone`, `roles` (non vide),
`actif` (**obligatoire** — un `actif` omis donne 400 `VALIDATION_ECHOUEE` avec `erreurs.actif`).

**`ReinitialisationMotDePasseRequest`** : `nouveauMotDePasse` (8–72, minuscule + majuscule +
chiffre). Révoque toutes les sessions de l'utilisateur cible.

**Garde-fous** (400 `REGLE_METIER_NON_RESPECTEE`) : pas d'auto-suppression, pas d'auto-désactivation
ni de retrait de son propre rôle `ADMIN`, conservation d'au moins un administrateur actif.
Une désactivation ou une suppression révoque toutes les sessions. La suppression d'un compte
supprime ses jetons en cascade. Détail : [`securite.md`](securite.md).

---

## 9. Rôles (`/api/v1/roles`) — 2 endpoints

| Méthode | URL | Permission | Réponse |
|---|---|---|---|
| GET | `` | `ROLE_READ` | 200 `List<RoleResponse>` (3 rôles du seed, chacun avec ses permissions) |
| GET | `/{id}` | `ROLE_READ` | 200 `RoleResponse` · 404 `RESSOURCE_INTROUVABLE` |

**`RoleResponse`** : `id`, `nom`, `description`, `permissions` (ensemble de codes).

---

## 10. Permissions (`/api/v1/permissions`) — 1 endpoint

| Méthode | URL | Permission | Réponse |
|---|---|---|---|
| GET | `` | `PERMISSION_READ` | 200 `List<PermissionResponse>` triées par catégorie puis code |

**`PermissionResponse`** : `id`, `code`, `description`, `categorie`.

---

## 11. Tableau récapitulatif des 45 endpoints

| # | Méthode | Chemin | Accès |
|---:|---|---|---|
| 1 | GET | `/` | Public |
| 2 | GET | `/actuator/health` | Public |
| 3 | GET | `/actuator/info` | Public |
| 4 | GET | `/swagger-ui.html` | Public (dev) |
| 5 | GET | `/v3/api-docs` | Public (dev) |
| 6 | POST | `/api/v1/auth/inscription` | Public |
| 7 | POST | `/api/v1/auth/connexion` | Public |
| 8 | POST | `/api/v1/auth/rafraichir` | Public |
| 9 | POST | `/api/v1/auth/deconnexion` | JWT |
| 10 | GET | `/api/v1/auth/moi` | JWT |
| 11 | PUT | `/api/v1/auth/mot-de-passe` | JWT |
| 12 | GET | `/api/v1/articles` | `ARTICLE_READ` |
| 13 | GET | `/api/v1/articles/{id}` | `ARTICLE_READ` |
| 14 | POST | `/api/v1/articles` | `ARTICLE_CREATE` |
| 15 | PUT | `/api/v1/articles/{id}` | `ARTICLE_UPDATE` |
| 16 | DELETE | `/api/v1/articles/{id}` | `ARTICLE_DELETE` |
| 17 | POST | `/api/v1/articles/{id}/image` | `ARTICLE_UPDATE` |
| 18 | GET | `/api/v1/articles/{id}/image` | `ARTICLE_READ` |
| 19 | DELETE | `/api/v1/articles/{id}/image` | `ARTICLE_UPDATE` |
| 20 | GET | `/api/v1/clients` | `CLIENT_READ` |
| 21 | GET | `/api/v1/clients/{id}` | `CLIENT_READ` |
| 22 | POST | `/api/v1/clients` | `CLIENT_CREATE` |
| 23 | PUT | `/api/v1/clients/{id}` | `CLIENT_UPDATE` |
| 24 | DELETE | `/api/v1/clients/{id}` | `CLIENT_DELETE` |
| 25 | GET | `/api/v1/commandes` | `COMMANDE_READ` |
| 26 | GET | `/api/v1/commandes/{id}` | `COMMANDE_READ` |
| 27 | POST | `/api/v1/commandes` | `COMMANDE_CREATE` |
| 28 | PUT | `/api/v1/commandes/{id}` | `COMMANDE_UPDATE` |
| 29 | PATCH | `/api/v1/commandes/{id}/statut` | `COMMANDE_UPDATE` |
| 30 | DELETE | `/api/v1/commandes/{id}` | `COMMANDE_DELETE` |
| 31 | POST | `/api/v1/fichiers` | `FICHIER_UPLOAD` |
| 32 | GET | `/api/v1/fichiers` | `FICHIER_READ` |
| 33 | GET | `/api/v1/fichiers/{id}` | `FICHIER_READ` |
| 34 | GET | `/api/v1/fichiers/{id}/contenu` | `FICHIER_READ` |
| 35 | GET | `/api/v1/fichiers/{id}/telecharger` | `FICHIER_READ` |
| 36 | DELETE | `/api/v1/fichiers/{id}` | `FICHIER_DELETE` |
| 37 | GET | `/api/v1/utilisateurs` | `UTILISATEUR_READ` |
| 38 | GET | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_READ` |
| 39 | POST | `/api/v1/utilisateurs` | `UTILISATEUR_MANAGE` |
| 40 | PUT | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_MANAGE` |
| 41 | PUT | `/api/v1/utilisateurs/{id}/mot-de-passe` | `UTILISATEUR_MANAGE` |
| 42 | DELETE | `/api/v1/utilisateurs/{id}` | `UTILISATEUR_MANAGE` |
| 43 | GET | `/api/v1/roles` | `ROLE_READ` |
| 44 | GET | `/api/v1/roles/{id}` | `ROLE_READ` |
| 45 | GET | `/api/v1/permissions` | `PERMISSION_READ` |

> Comptage : **41 endpoints applicatifs** (ligne 1 + lignes 6 à 45) et **4 endpoints
> d'infrastructure** (lignes 2 à 5 : santé, info, Swagger UI, contrat OpenAPI). Les sous-chemins
> `/actuator/health/**` et `/v3/api-docs/**` sont couverts par les mêmes règles d'accès.
