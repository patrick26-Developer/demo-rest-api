# Diagrammes de cas d'utilisation

> Acteurs, cas d'utilisation, relations `include`/`extend`, catalogues détaillés et scénarios
> nominaux. Les 45 cas couvrent les 41 endpoints applicatifs et les 4 endpoints d'infrastructure.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Acteurs

| Acteur | Description | Droits |
|---|---|---|
| **Visiteur** | Utilisateur non authentifié | Accueil, santé, documentation OpenAPI, inscription, connexion, rafraîchissement |
| **Lecteur** | Compte de rôle `LECTEUR` (rôle par défaut à l'inscription) | Consultation des articles, clients, commandes et fichiers (4 permissions `*_READ`) |
| **Gestionnaire** | Compte de rôle `GESTIONNAIRE` | Tout le catalogue, clients, commandes et fichiers (17 permissions), sauf la gestion des utilisateurs |
| **Administrateur** | Compte de rôle `ADMIN` | Les 19 permissions, y compris utilisateurs, rôles et permissions |
| **Système** | Acteur secondaire (Flyway, Hibernate, `DataSeeder`, planificateur de suppression de fichiers) | Migre, valide le schéma, seede, supprime les fichiers après commit |

Un utilisateur peut cumuler plusieurs rôles : ses droits sont l'union des permissions.

---

## 2. Diagramme global

```mermaid
flowchart LR
    Visiteur(("Visiteur"))
    Lecteur(("Lecteur"))
    Gestionnaire(("Gestionnaire"))
    Admin(("Administrateur"))
    Systeme(("Système"))

    UC_INFRA(["Consulter l'infrastructure<br/>accueil, santé, OpenAPI"])
    UC_AUTH(["S'authentifier et gérer sa session"])
    UC_CAT_LIRE(["Consulter le catalogue"])
    UC_CAT_GERER(["Gérer le catalogue et les images"])
    UC_CLIENT_LIRE(["Consulter les clients"])
    UC_CLIENT_GERER(["Gérer les clients"])
    UC_CMD_LIRE(["Consulter les commandes"])
    UC_CMD_GERER(["Gérer les commandes et leurs statuts"])
    UC_FIC_LIRE(["Consulter et télécharger les fichiers"])
    UC_FIC_GERER(["Déposer et supprimer des fichiers"])
    UC_ADMIN(["Administrer utilisateurs, rôles et permissions"])
    UC_DEMARRAGE(["Démarrer l'application<br/>Flyway, validation, seed"])

    Visiteur --> UC_INFRA
    Visiteur --> UC_AUTH
    Lecteur --> UC_AUTH
    Gestionnaire --> UC_AUTH
    Admin --> UC_AUTH
    Lecteur --> UC_CAT_LIRE
    Lecteur --> UC_CLIENT_LIRE
    Lecteur --> UC_CMD_LIRE
    Lecteur --> UC_FIC_LIRE
    Gestionnaire --> UC_CAT_LIRE
    Gestionnaire --> UC_CLIENT_LIRE
    Gestionnaire --> UC_CMD_LIRE
    Gestionnaire --> UC_FIC_LIRE
    Gestionnaire --> UC_CAT_GERER
    Gestionnaire --> UC_CLIENT_GERER
    Gestionnaire --> UC_CMD_GERER
    Gestionnaire --> UC_FIC_GERER
    Admin --> UC_CAT_GERER
    Admin --> UC_CLIENT_GERER
    Admin --> UC_CMD_GERER
    Admin --> UC_FIC_GERER
    Admin --> UC_ADMIN
    Systeme --> UC_DEMARRAGE
```

---

## 3. Focus authentification et infrastructure

```mermaid
flowchart LR
    V(("Visiteur"))
    U(("Utilisateur<br/>authentifié"))
    S(("Système"))

    UC01(["Consulter l'accueil"])
    UC02(["Vérifier la santé"])
    UC03(["Consulter les informations"])
    UC04(["Ouvrir Swagger UI"])
    UC05(["Lire le contrat OpenAPI"])
    UC06(["S'inscrire"])
    UC07(["Se connecter"])
    UC08(["Rafraîchir les jetons"])
    UC09(["Se déconnecter"])
    UC10(["Consulter son profil"])
    UC11(["Changer son mot de passe"])

    V --> UC01
    V --> UC02
    V --> UC03
    V --> UC04
    V --> UC05
    V --> UC06
    V --> UC07
    V --> UC08
    U --> UC09
    U --> UC10
    U --> UC11
    UC06 -.->|include| UC07
    UC11 -.->|include| UC09
    S -.->|"révoque les sessions"| UC09
```

**Relations** :
- `S'inscrire` **inclut** `Se connecter` (l'inscription renvoie directement des jetons).
- `Changer son mot de passe` **inclut** la révocation de toutes les sessions (déconnexion
  globale).
- `Rafraîchir les jetons` **étend** `Se connecter` en cas d'expiration de l'access token.

---

## 4. Focus catalogue et clients

```mermaid
flowchart LR
    L(("Lecteur"))
    G(("Gestionnaire / Admin"))

    UC12(["Lister, rechercher, filtrer les articles"])
    UC13(["Consulter un article"])
    UC14(["Créer un article"])
    UC15(["Modifier un article"])
    UC16(["Supprimer un article"])
    UC17(["Déposer ou remplacer l'image"])
    UC18(["Afficher l'image"])
    UC19(["Supprimer l'image"])
    UC20(["Lister, rechercher les clients"])
    UC21(["Consulter un client"])
    UC22(["Créer un client"])
    UC23(["Modifier un client"])
    UC24(["Supprimer un client"])

    L --> UC12
    L --> UC13
    L --> UC18
    L --> UC20
    L --> UC21
    G --> UC12
    G --> UC13
    G --> UC14
    G --> UC15
    G --> UC16
    G --> UC17
    G --> UC18
    G --> UC19
    G --> UC20
    G --> UC21
    G --> UC22
    G --> UC23
    G --> UC24

    UC16 -.->|include| UC19
    UC17 -.->|extend| UC15
    UC24 -.->|"vérifie l'absence de commandes"| UC20
```

**Relations** :
- `Supprimer un article` **inclut** la suppression de son image.
- `Déposer une image` **étend** `Modifier un article` (mise à jour du champ `image`).
- `Supprimer un client` vérifie d'abord l'absence de commandes.

---

## 5. Focus commandes et fichiers

```mermaid
flowchart LR
    L(("Lecteur"))
    G(("Gestionnaire / Admin"))

    UC25(["Lister et filtrer les commandes"])
    UC26(["Consulter une commande"])
    UC27(["Créer une commande"])
    UC28(["Modifier une commande en attente"])
    UC29(["Changer le statut"])
    UC30(["Supprimer une commande"])
    UC31(["Déposer un fichier"])
    UC32(["Lister et filtrer les fichiers"])
    UC33(["Consulter les métadonnées"])
    UC34(["Afficher le contenu"])
    UC35(["Télécharger le fichier"])
    UC36(["Supprimer un fichier"])

    L --> UC25
    L --> UC26
    L --> UC32
    L --> UC33
    L --> UC34
    L --> UC35
    G --> UC25
    G --> UC26
    G --> UC27
    G --> UC28
    G --> UC29
    G --> UC30
    G --> UC31
    G --> UC32
    G --> UC33
    G --> UC34
    G --> UC35
    G --> UC36

    UC27 -.->|include| UC26
    UC27 -.->|"vérifie le stock"| UC32
    UC28 -.->|"restaure puis redécrémente le stock"| UC27
    UC29 -.->|"annulation : restaure le stock"| UC27
    UC30 -.->|"suppression en attente : restaure le stock"| UC27
    UC36 -.->|"refuse si image d'article"| UC17
```

---

## 6. Focus administration

```mermaid
flowchart LR
    A(("Administrateur"))
    G(("Gestionnaire"))

    UC37(["Lister et filtrer les utilisateurs"])
    UC38(["Consulter un utilisateur"])
    UC39(["Créer un utilisateur"])
    UC40(["Modifier rôles et activation"])
    UC41(["Réinitialiser un mot de passe"])
    UC42(["Supprimer un utilisateur"])
    UC43(["Lister les rôles"])
    UC44(["Consulter un rôle"])
    UC45(["Lister les permissions"])

    A --> UC37
    A --> UC38
    A --> UC39
    A --> UC40
    A --> UC41
    A --> UC42
    A --> UC43
    A --> UC44
    A --> UC45
    G --> UC43
    G --> UC44
    G --> UC45

    UC40 -.->|"révoque les sessions si désactivation"| UC42
    UC41 -.->|"révoque les sessions"| UC42
    UC42 -.->|"garde-fous : soi-même, dernier admin"| UC40
```

---

## 7. Catalogue des 45 cas d'utilisation

### 7.1 Infrastructure et authentification (UC-01 à UC-11)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint | Résultat |
|---|---|---|---|---|---|
| UC-01 | Consulter l'accueil | Visiteur | — | `GET /` | 200 `ApiInfoResponse` |
| UC-02 | Vérifier la santé | Visiteur | — | `GET /actuator/health` | 200 `{status:UP}` |
| UC-03 | Consulter les informations | Visiteur | — | `GET /actuator/info` | 200 |
| UC-04 | Ouvrir Swagger UI | Visiteur (dev) | — | `GET /swagger-ui.html` | 200 HTML |
| UC-05 | Lire le contrat OpenAPI | Visiteur (dev) | — | `GET /v3/api-docs` | 200 JSON |
| UC-06 | S'inscrire | Visiteur | — | `POST /api/v1/auth/inscription` | 201 `AuthResponse`, rôle `LECTEUR` |
| UC-07 | Se connecter | Visiteur | — | `POST /api/v1/auth/connexion` | 200 `AuthResponse` |
| UC-08 | Rafraîchir les jetons | Visiteur (refresh valide) | — | `POST /api/v1/auth/rafraichir` | 200 `AuthResponse` (rotation) |
| UC-09 | Se déconnecter | Authentifié | JWT | `POST /api/v1/auth/deconnexion` | 204 |
| UC-10 | Consulter son profil | Authentifié | JWT | `GET /api/v1/auth/moi` | 200 `UtilisateurResponse` |
| UC-11 | Changer son mot de passe | Authentifié | JWT | `PUT /api/v1/auth/mot-de-passe` | 204, sessions révoquées |

### 7.2 Articles (UC-12 à UC-19)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint |
|---|---|---|---|---|
| UC-12 | Lister, rechercher, filtrer, trier | Lecteur+ | `ARTICLE_READ` | `GET /api/v1/articles` |
| UC-13 | Consulter un article | Lecteur+ | `ARTICLE_READ` | `GET /api/v1/articles/{id}` |
| UC-14 | Créer un article | Gestionnaire/Admin | `ARTICLE_CREATE` | `POST /api/v1/articles` |
| UC-15 | Modifier un article | Gestionnaire/Admin | `ARTICLE_UPDATE` | `PUT /api/v1/articles/{id}` |
| UC-16 | Supprimer un article | Gestionnaire/Admin | `ARTICLE_DELETE` | `DELETE /api/v1/articles/{id}` |
| UC-17 | Déposer ou remplacer l'image | Gestionnaire/Admin | `ARTICLE_UPDATE` | `POST /api/v1/articles/{id}/image` |
| UC-18 | Afficher l'image | Lecteur+ | `ARTICLE_READ` | `GET /api/v1/articles/{id}/image` |
| UC-19 | Supprimer l'image | Gestionnaire/Admin | `ARTICLE_UPDATE` | `DELETE /api/v1/articles/{id}/image` |

### 7.3 Clients (UC-20 à UC-24)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint |
|---|---|---|---|---|
| UC-20 | Lister, rechercher, filtrer | Lecteur+ | `CLIENT_READ` | `GET /api/v1/clients` |
| UC-21 | Consulter un client | Lecteur+ | `CLIENT_READ` | `GET /api/v1/clients/{id}` |
| UC-22 | Créer un client | Gestionnaire/Admin | `CLIENT_CREATE` | `POST /api/v1/clients` |
| UC-23 | Modifier un client | Gestionnaire/Admin | `CLIENT_UPDATE` | `PUT /api/v1/clients/{id}` |
| UC-24 | Supprimer un client | Gestionnaire/Admin | `CLIENT_DELETE` | `DELETE /api/v1/clients/{id}` |

### 7.4 Commandes (UC-25 à UC-30)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint |
|---|---|---|---|---|
| UC-25 | Lister et filtrer | Lecteur+ | `COMMANDE_READ` | `GET /api/v1/commandes` |
| UC-26 | Consulter une commande | Lecteur+ | `COMMANDE_READ` | `GET /api/v1/commandes/{id}` |
| UC-27 | Créer une commande | Gestionnaire/Admin | `COMMANDE_CREATE` | `POST /api/v1/commandes` |
| UC-28 | Modifier une commande en attente | Gestionnaire/Admin | `COMMANDE_UPDATE` | `PUT /api/v1/commandes/{id}` |
| UC-29 | Changer le statut | Gestionnaire/Admin | `COMMANDE_UPDATE` | `PATCH /api/v1/commandes/{id}/statut` |
| UC-30 | Supprimer une commande | Gestionnaire/Admin | `COMMANDE_DELETE` | `DELETE /api/v1/commandes/{id}` |

### 7.5 Fichiers (UC-31 à UC-36)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint |
|---|---|---|---|---|
| UC-31 | Déposer un fichier | Gestionnaire/Admin | `FICHIER_UPLOAD` | `POST /api/v1/fichiers` |
| UC-32 | Lister et filtrer | Lecteur+ | `FICHIER_READ` | `GET /api/v1/fichiers` |
| UC-33 | Consulter les métadonnées | Lecteur+ | `FICHIER_READ` | `GET /api/v1/fichiers/{id}` |
| UC-34 | Afficher le contenu (`inline`) | Lecteur+ | `FICHIER_READ` | `GET /api/v1/fichiers/{id}/contenu` |
| UC-35 | Télécharger (`attachment`) | Lecteur+ | `FICHIER_READ` | `GET /api/v1/fichiers/{id}/telecharger` |
| UC-36 | Supprimer un fichier | Gestionnaire/Admin | `FICHIER_DELETE` | `DELETE /api/v1/fichiers/{id}` |

### 7.6 Administration (UC-37 à UC-45)

| UC | Cas d'utilisation | Acteur | Permission | Endpoint |
|---|---|---|---|---|
| UC-37 | Lister et filtrer les utilisateurs | Admin | `UTILISATEUR_READ` | `GET /api/v1/utilisateurs` |
| UC-38 | Consulter un utilisateur | Admin | `UTILISATEUR_READ` | `GET /api/v1/utilisateurs/{id}` |
| UC-39 | Créer un utilisateur | Admin | `UTILISATEUR_MANAGE` | `POST /api/v1/utilisateurs` |
| UC-40 | Modifier rôles et activation | Admin | `UTILISATEUR_MANAGE` | `PUT /api/v1/utilisateurs/{id}` |
| UC-41 | Réinitialiser un mot de passe | Admin | `UTILISATEUR_MANAGE` | `PUT /api/v1/utilisateurs/{id}/mot-de-passe` |
| UC-42 | Supprimer un utilisateur | Admin | `UTILISATEUR_MANAGE` | `DELETE /api/v1/utilisateurs/{id}` |
| UC-43 | Lister les rôles | Gestionnaire/Admin | `ROLE_READ` | `GET /api/v1/roles` |
| UC-44 | Consulter un rôle | Gestionnaire/Admin | `ROLE_READ` | `GET /api/v1/roles/{id}` |
| UC-45 | Lister les permissions | Gestionnaire/Admin | `PERMISSION_READ` | `GET /api/v1/permissions` |

---

## 8. Scénarios nominaux détaillés

### UC-07 — Se connecter

| | |
|---|---|
| **Acteur** | Visiteur |
| **Préconditions** | Compte actif, email et mot de passe valides |
| **Postconditions** | Jeton d'accès JWT (15 min) + refresh token (7 j) émis ; refresh haché en base |
| **Endpoint** | `POST /api/v1/auth/connexion` |

**Scénario nominal** :
1. Le visiteur envoie `{email, motDePasse}`.
2. Le contrôleur valide le corps (`@Valid`).
3. `AuthService` délègue à `AuthenticationManager` → `DaoAuthenticationProvider` →
   `CustomUserDetailsService` → `UtilisateurRepository.findByEmailAvecDroits`.
4. `BCryptPasswordEncoder.matches` vérifie le mot de passe.
5. `JwtService` génère l'access token (claims `iss`, `sub`, `uid`, `roles`, `iat`, `exp`, `jti`).
6. `RefreshTokenService` génère 64 octets aléatoires, stocke le SHA-256 et l'expiration.
7. Réponse 200 `AuthResponse` (`accessToken`, `refreshToken`, `tokenType`, `expiresIn`,
   `utilisateur`).

**Exceptions** :
- Corps invalide → 400 `VALIDATION_ECHOUEE` + `erreurs`.
- Mauvais mot de passe ou email inconnu → 401 `AUTHENTIFICATION_ECHOUEE`, **message identique**.
- Compte désactivé → 401 (même message).

### UC-12 — Lister, rechercher, filtrer et trier les articles

| | |
|---|---|
| **Acteur** | Lecteur, Gestionnaire, Admin |
| **Permission** | `ARTICLE_READ` |
| **Préconditions** | JWT valide |
| **Postconditions** | Aucune écriture ; réponse paginée |

**Scénario nominal** :
1. `GET /api/v1/articles?recherche=stylo&categorie=PAPETERIE&prixMin=100&sort=prix,desc&page=0&size=5`.
2. `ArticleController.lister` lie `ArticleFilter`, `page`, `size`, `sort`.
3. `ArticleService.lister` construit le `Pageable` via `PageUtils.construire` (page ≥ 0,
   taille 1..100, champ dans la liste blanche, direction `asc`/`desc`).
4. `ArticleSpecifications.avecFiltre` combine les prédicats optionnels (recherche échappée,
   catégorie, bornes de prix/stock, `enStock`).
5. `ArticleRepository.findAll(spec, pageable)` exécute le count puis la page.
6. `PageResponse.depuis` mappe chaque entité en `ArticleResponse`.

**Exceptions** :
- `sort=inconnu,asc` → 400 `TRI_INVALIDE`.
- `categorie=INCONNUE` ou `prixMin=abc` → 400 `VALIDATION_ECHOUEE`.
- `page=-1` ou `size=101` → 400 `REGLE_METIER_NON_RESPECTEE`.
- Sans jeton → 401 `NON_AUTHENTIFIE` ; rôle sans `ARTICLE_READ` → 403.

### UC-14 — Créer un article

| | |
|---|---|
| **Acteur** | Gestionnaire, Admin |
| **Permission** | `ARTICLE_CREATE` |
| **Postconditions** | Article créé, `Location: /api/v1/articles/{id}` |

**Scénario nominal** :
1. `POST /api/v1/articles` avec `ArticleRequest`.
2. Validation : `libelle` non vide ≤ 150, `poids` ≥ 0, `prix` ≥ 0 avec 2 décimales, `stock` ≥ 0,
   `categorie` obligatoire.
3. `ArticleMapper.toEntity` construit l'entité ; `categorie` par défaut `AUTRE` si absente.
4. `articleRepository.saveAndFlush` ; l'audit renseigne `createdAt`/`createdBy`.
5. Réponse 201 + `Location` + `ArticleResponse`.

**Exceptions** : 400 validation ; 401 ; 403 ; 415 si `Content-Type` non JSON.

### UC-16 — Supprimer un article

| | |
|---|---|
| **Acteur** | Gestionnaire, Admin |
| **Permission** | `ARTICLE_DELETE` |
| **Préconditions** | Article existant, non utilisé dans une commande |

**Scénario nominal** :
1. `DELETE /api/v1/articles/{id}`.
2. `ArticleService.supprimer` charge l'article avec son image.
3. Vérifie `commandeRepository.existsByLignesArticleId(id)` : si vrai → 400
   `REGLE_METIER_NON_RESPECTEE` (« utilisé dans une ou plusieurs commandes »).
4. Détache l'image, supprime l'article, planifie la suppression du fichier après commit.
5. Réponse 204.

**Exceptions** : 404 si absent ; 400 si commandé ; 403 si permission absente.

### UC-27 — Créer une commande

| | |
|---|---|
| **Acteur** | Gestionnaire, Admin |
| **Permission** | `COMMANDE_CREATE` |
| **Postconditions** | Commande `EN_ATTENTE`, stock décrémenté, prix historisés, référence générée |

**Scénario nominal** :
1. `POST /api/v1/commandes` avec `{clientId, lignes:[{articleId, quantite}]}`.
2. Validation : `clientId` obligatoire, au moins une ligne, `quantite` ≥ 1.
3. Chargement du client (404 si absent) et de chaque article (404 si absent).
4. Refus des doublons d'article dans les lignes (400).
5. Pour chaque ligne : vérification du stock, décrément, copie du prix courant.
6. `Commande.ajouterLigne` + `recalculerMontantTotal` (Σ quantité × prix unitaire).
7. `saveAndFlush` puis génération de `reference = CMD-<AAAA>-<id sur 6 chiffres>`.
8. Réponse 201 + `Location` + `CommandeResponse` avec lignes.

**Exceptions** : 400 stock insuffisant (quantité demandée/disponible), doublon, quantité
invalide ; 404 client/article ; 403.

### UC-29 — Changer le statut d'une commande

| | |
|---|---|
| **Acteur** | Gestionnaire, Admin |
| **Permission** | `COMMANDE_UPDATE` |
| **Préconditions** | Commande existante, transition autorisée |

**Scénario nominal** :
1. `PATCH /api/v1/commandes/{id}/statut` avec `{statut}`.
2. `CommandeService.changerStatut` vérifie la transition dans la machine à états.
3. Si nouveau statut = `ANNULEE`, restaure le stock de chaque ligne.
4. Sauvegarde et renvoie 200 `CommandeResponse`.

**Exceptions** :
- Transition interdite (ex. `EN_ATTENTE → LIVREE`) → 400 `REGLE_METIER_NON_RESPECTEE`.
- Statut identique → 400 (« déjà au statut … »).
- Statut inconnu → 400 `CORPS_REQUETE_INVALIDE`.
- 404 si commande absente.

### UC-31 — Déposer un fichier

| | |
|---|---|
| **Acteur** | Gestionnaire, Admin |
| **Permission** | `FICHIER_UPLOAD` |
| **Postconditions** | Métadonnées en base, contenu sur disque, `Location` renvoyé |

**Scénario nominal** :
1. `POST /api/v1/fichiers` en `multipart/form-data`, partie `fichier`.
2. Vérification non vide et taille ≤ 5 Mo.
3. Lecture des octets et détection du type réel (*magic bytes*).
4. Refus si type non reconnu ou non autorisé (JPEG, PNG, GIF, WEBP).
5. Nettoyage du nom d'origine ; nom physique `<UUID>.<ext>`.
6. Écriture disque, calcul SHA-256, `saveAndFlush`.
7. En cas d'échec base : suppression physique de compensation.
8. Réponse 201 + `Location` + `FichierResponse`.

**Exceptions** : 400 fichier vide/type/taille (service) ; 413 (conteneur) ; 400
`PARTIE_MANQUANTE` ; 400 `MULTIPART_INVALIDE` ; 500 `ERREUR_STOCKAGE`.

### UC-39 — Créer un utilisateur

| | |
|---|---|
| **Acteur** | Admin |
| **Permission** | `UTILISATEUR_MANAGE` |
| **Postconditions** | Compte créé avec rôles, mot de passe BCrypt, aucun secret exposé |

**Scénario nominal** :
1. `POST /api/v1/utilisateurs` avec nom, prénom, email, téléphone, mot de passe, rôles, `actif`.
2. Validation du corps et de la robustesse du mot de passe.
3. Normalisation de l'email en minuscules ; refus si déjà utilisé (409).
4. Résolution des rôles (casse ignorée) ; rôle inconnu → 400 listant les rôles valides.
5. Hachage BCrypt, création, `saveAndFlush`.
6. Réponse 201 + `Location` + `UtilisateurResponse` (sans mot de passe).

### UC-42 — Supprimer un utilisateur

| | |
|---|---|
| **Acteur** | Admin |
| **Permission** | `UTILISATEUR_MANAGE` |
| **Préconditions** | Cible existante, pas soi-même, pas le dernier admin actif |

**Scénario nominal** :
1. `DELETE /api/v1/utilisateurs/{id}`.
2. Chargement de la cible (404 si absente).
3. Garde-fou : si cible = utilisateur courant → 400.
4. Garde-fou : si cible est le dernier administrateur actif → 400.
5. Révocation de tous les refresh tokens, suppression du compte (cascade sur les jetons).
6. Réponse 204 ; une seconde suppression renvoie 404.

---

## 9. Traçabilité cas d'utilisation → tests

| Cas | Tests représentatifs |
|---|---|
| UC-06, UC-07, UC-08, UC-09, UC-10, UC-11 | `AuthSecuriteIntegrationTest` (15 tests) |
| UC-12 à UC-19 | `ArticleIntegrationTest` (7), `FichierIntegrationTest` (image d'article) |
| UC-20 à UC-24 | `ClientIntegrationTest` (4) |
| UC-25 à UC-30 | `CommandeIntegrationTest` (7) |
| UC-31 à UC-36 | `FichierIntegrationTest` (7) |
| UC-37 à UC-45 | `UtilisateurIntegrationTest` (9), `DemoRestApiApplicationTests` (rôles/permissions) |
| UC-01 à UC-05 | `AuthSecuriteIntegrationTest.accueil_et_sante_sont_publics`, smoke test |
| Transverse erreurs | `ErreursIntegrationTest` (7) |

Détail des résultats : [`resultats-et-interpretations.md`](resultats-et-interpretations.md).

---

## 10. Interprétation

- **45 cas pour 45 endpoints** : la couverture fonctionnelle est exhaustive et traçable. Chaque
  cas a un acteur, une permission, un résultat et des exceptions documentées.
- **La séparation Visiteur / Lecteur / Gestionnaire / Admin** reflète exactement le modèle RBAC :
  aucune permission n'est implicite, et les cas d'administration sont isolés.
- **Les relations `include`/`extend`** traduisent les règles métier fortes : suppression d'article
  avec son image, création de commande avec vérification de stock, changement de statut avec
  restauration du stock, suppression d'utilisateur avec révocation des sessions.
- **Le cas « démarrer l'application »** est modélisé comme un cas système : il conditionne la
  disponibilité de tous les autres (Flyway, validation Hibernate, seed).
- **Limite** : les cas ne décrivent pas les interactions internes (filtres, transactions,
  afterCommit) ; elles sont couvertes par les diagrammes de séquence et d'activité.
