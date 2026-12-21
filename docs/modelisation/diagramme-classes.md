# Diagramme de classes

> Modèle statique du projet : entités JPA du domaine, entités de sécurité, enums, DTO et
> architecture en couches. Chaque classe est décrite avec ses attributs, ses relations, ses
> invariants et sa traduction en base de données.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Vue d'ensemble

Le modèle se lit en trois plans :

1. **Domaine métier** : `Article`, `Client`, `Commande`, `LigneCommande`, `Fichier` et deux
   énumérations (`CategorieArticle`, `StatutCommande`).
2. **Sécurité** : `Utilisateur`, `Role`, `Permission`, `RefreshToken` et deux énumérations
   (`RoleName`, `PermissionCode`), plus le record `UserPrincipal` (vue Spring Security).
3. **Transverse** : `BaseEntity` (audit + verrouillage optimiste), `PageResponse<T>`,
   `ProblemDetail` (RFC 9457).

Toutes les entités héritent de `BaseEntity`. Aucune entité n'est exposée par un contrôleur : les
réponses sont des DTO `record`.

---

## 2. Diagramme de classes du domaine

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        +Instant createdAt
        +Instant updatedAt
        +String createdBy
        +String lastModifiedBy
        +Long version
    }

    class Article {
        +Long id
        +String libelle
        +String description
        +double poids
        +BigDecimal prix
        +Integer stock
        +CategorieArticle categorie
        +Fichier image
    }

    class Client {
        +Long id
        +String nom
        +String prenom
        +String email
        +String telephone
        +String adresse
        +boolean vip
    }

    class Commande {
        +Long id
        +String reference
        +Client client
        +StatutCommande statut
        +Instant dateCommande
        +BigDecimal montantTotal
        +List~LigneCommande~ lignes
        +ajouterLigne(LigneCommande ligne)
        +retirerLigne(LigneCommande ligne)
        +recalculerMontantTotal()
    }

    class LigneCommande {
        +Long id
        +Commande commande
        +Article article
        +Integer quantite
        +BigDecimal prixUnitaire
    }

    class Fichier {
        +Long id
        +String nomOriginal
        +String nomStocke
        +String typeContenu
        +long taille
        +String hashSha256
        +String uploadePar
    }

    class CategorieArticle {
        <<enumeration>>
        PAPETERIE
        FOURNITURES
        INFORMATIQUE
        MOBILIER
        AUTRE
    }

    class StatutCommande {
        <<enumeration>>
        EN_ATTENTE
        CONFIRMEE
        EN_PREPARATION
        EXPEDIEE
        LIVREE
        ANNULEE
    }

    BaseEntity <|-- Article
    BaseEntity <|-- Client
    BaseEntity <|-- Commande
    BaseEntity <|-- LigneCommande
    BaseEntity <|-- Fichier

    Client "1" --> "0..*" Commande : passe
    Commande "1" *-- "1..*" LigneCommande : contient
    Article "1" --> "0..*" LigneCommande : est commandé
    Article "0..1" --> "0..1" Fichier : image principale
    Article ..> CategorieArticle : catégorise
    Commande ..> StatutCommande : état
```

### 2.1 Description des classes

| Classe | Table | Rôle | Attributs clés | Invariants |
|---|---|---|---|---|
| `BaseEntity` | (colonnes communes) | Audit et concurrence | `createdAt`, `updatedAt`, `createdBy`, `lastModifiedBy`, `version` | `createdAt`/`updatedAt`/`version` non nuls ; `version` incrémenté à chaque mise à jour |
| `Article` | `article` | Produit du catalogue | `libelle` (≤ 150), `description` (≤ 1000), `poids` ≥ 0, `prix` ≥ 0 (`NUMERIC(12,2)`), `stock` ≥ 0, `categorie`, `image` | Prix et stock positifs ou nuls ; un article commandé est indélébile ; une seule image |
| `Client` | `clients` | Client final | `nom`, `prenom`, `email` unique, `telephone`, `adresse`, `vip` | Email unique (casse ignorée côté service) ; suppression refusée si commandes |
| `Commande` | `commandes` | Entête de commande | `reference` unique (`CMD-AAAA-NNNNNN`), `client`, `statut`, `dateCommande`, `montantTotal`, `lignes` | Au moins une ligne ; montant = Σ(quantité × prix unitaire) ; référence générée après le premier `flush` |
| `LigneCommande` | `ligne_commandes` | Détail d'une commande | `commande`, `article`, `quantite` ≥ 1, `prixUnitaire` | Un article ne figure qu'une fois par commande ; prix historisé |
| `Fichier` | `fichiers` | Métadonnées d'un fichier | `nomOriginal`, `nomStocke` unique, `typeContenu`, `taille`, `hashSha256`, `uploadePar` | Le binaire n'est jamais en base ; `nomStocke` = UUID + extension détectée |
| `CategorieArticle` | `VARCHAR(30)` | Classement du catalogue | 5 valeurs | Stockée en texte (`EnumType.STRING`) |
| `StatutCommande` | `VARCHAR(30)` | Cycle de vie | 6 valeurs | Transitions contrôlées par la machine à états |

### 2.2 Relations et cardinalités

| Relation | Multiplicité | Traduction en base | Règle métier |
|---|---|---|---|
| `Client` → `Commande` | 1 → 0..* | `commandes.client_id` FK `NOT NULL` | Un client peut avoir plusieurs commandes ; une commande a exactement un client |
| `Commande` → `LigneCommande` | 1 → 1..* | `ligne_commandes.commande_id` FK, `orphanRemoval` | Les lignes sont créées/supprimées avec la commande |
| `Article` → `LigneCommande` | 1 → 0..* | `ligne_commandes.article_id` FK | Un article peut être commandé plusieurs fois, mais pas deux fois dans la même commande |
| `Article` → `Fichier` | 0..1 → 0..1 | `article.image_id` UNIQUE, FK `ON DELETE SET NULL` | Un fichier ne peut être l'image que d'un seul article |
| `Commande` → `StatutCommande` | 1 → 1 | colonne `statut` | Transitions strictes (voir `etats-transitions.md`) |
| `Article` → `CategorieArticle` | 1 → 1 | colonne `categorie` | Valeur par défaut `AUTRE` |

### 2.3 Invariants transverses

- **Audit** : `createdAt` et `updatedAt` sont renseignés par `AuditingEntityListener` ;
  `createdBy`/`lastModifiedBy` reçoivent l'email de l'utilisateur authentifié ou `system`.
- **Concurrence** : `@Version` déclenche `OptimisticLockingFailureException` → 409
  `CONFLIT_CONCURRENCE` en cas de mise à jour simultanée.
- **Suppression** : les lignes de commande suivent la commande ; les refresh tokens suivent
  l'utilisateur (`ON DELETE CASCADE`) ; l'image d'un article est détachée puis supprimée.
- **Montants** : jamais de `double` pour l'argent ; `BigDecimal` + `NUMERIC(12,2)`.
- **Dates** : `Instant` + `TIMESTAMPTZ`, stockage UTC.

---

## 3. Diagramme de classes de sécurité

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        +Instant createdAt
        +Instant updatedAt
        +String createdBy
        +String lastModifiedBy
        +Long version
    }

    class Utilisateur {
        +Long id
        +String nom
        +String prenom
        +String email
        +String telephone
        +String motDePasse
        +boolean actif
        +Set~Role~ roles
    }

    class Role {
        +Long id
        +String nom
        +String description
        +Set~Permission~ permissions
    }

    class Permission {
        +Long id
        +String code
        +String description
        +String categorie
    }

    class RefreshToken {
        +Long id
        +String tokenHash
        +Utilisateur utilisateur
        +Instant dateExpiration
        +boolean revoque
    }

    class RoleName {
        <<enumeration>>
        ADMIN
        GESTIONNAIRE
        LECTEUR
    }

    class PermissionCode {
        <<enumeration>>
        ARTICLE_READ
        ARTICLE_CREATE
        ARTICLE_UPDATE
        ARTICLE_DELETE
        CLIENT_READ
        CLIENT_CREATE
        CLIENT_UPDATE
        CLIENT_DELETE
        COMMANDE_READ
        COMMANDE_CREATE
        COMMANDE_UPDATE
        COMMANDE_DELETE
        FICHIER_READ
        FICHIER_UPLOAD
        FICHIER_DELETE
        UTILISATEUR_READ
        UTILISATEUR_MANAGE
        ROLE_READ
        PERMISSION_READ
    }

    class UserPrincipal {
        <<record>>
        +Long id
        +String email
        +String motDePasse
        +String nom
        +String prenom
        +boolean actif
        +Set~String~ roles
        +Set~String~ permissions
        +getAuthorities()
        +isEnabled()
    }

    BaseEntity <|-- Utilisateur
    BaseEntity <|-- Role
    BaseEntity <|-- Permission
    BaseEntity <|-- RefreshToken

    Utilisateur "0..*" --> "1..*" Role : possède
    Role "0..*" --> "0..*" Permission : accorde
    Utilisateur "1" --> "0..*" RefreshToken : sessions
    Permission ..> PermissionCode : code
    Role ..> RoleName : nom
    UserPrincipal ..> Utilisateur : depuis()
    UserPrincipal ..> Role : roles
    UserPrincipal ..> Permission : permissions
```

### 3.1 Description des classes de sécurité

| Classe | Table | Rôle | Points clés |
|---|---|---|---|
| `Utilisateur` | `utilisateurs` | Compte authentifiable | Email unique, mot de passe BCrypt (`$2…`), `actif`, rôles multiples |
| `Role` | `roles` | Regroupement de permissions | `nom` unique (`ADMIN`, `GESTIONNAIRE`, `LECTEUR`) |
| `Permission` | `permissions` | Droit élémentaire | `code` unique (`ARTICLE_READ`…), `categorie` |
| `RefreshToken` | `refresh_tokens` | Session longue révocable | `tokenHash` SHA-256 unique, expiration, `revoque` |
| `RoleName` | — | Catalogue des rôles et permissions associées | `ADMIN` 19, `GESTIONNAIRE` 17, `LECTEUR` 4 |
| `PermissionCode` | — | Catalogue des 19 permissions | Code, description, catégorie |
| `UserPrincipal` | — | Principal Spring Security immuable | Autorités = `ROLE_<nom>` + codes de permissions |

### 3.2 Relations many-to-many

| Relation | Table d'association | Colonnes | Suppression |
|---|---|---|---|
| `Utilisateur` ↔ `Role` | `utilisateur_roles` | `utilisateur_id`, `role_id` (PK composite) | FK `ON DELETE CASCADE` |
| `Role` ↔ `Permission` | `role_permissions` | `role_id`, `permission_id` (PK composite) | FK `ON DELETE CASCADE` |

### 3.3 Règles RBAC modélisées

- Un utilisateur possède **au moins un rôle** (validé par les DTO `UtilisateurCreateRequest` et
  `UtilisateurUpdateRequest`).
- Les permissions effectives sont l'**union** des permissions de tous les rôles.
- `UserPrincipal` expose deux familles d'autorités :
  - `ROLE_ADMIN`, `ROLE_GESTIONNAIRE`, `ROLE_LECTEUR` pour `hasRole(...)` ;
  - `ARTICLE_READ`, `UTILISATEUR_MANAGE`… pour `hasAuthority(...)`.
- Le filtre JWT recharge l'utilisateur, ses rôles et ses permissions **à chaque requête** : un
  changement de rôle ou une désactivation s'applique immédiatement, même avec un jeton déjà émis.
- Le mot de passe n'est jamais renvoyé dans un DTO ; `UserPrincipal.getPassword()` sert uniquement
  à `DaoAuthenticationProvider` pendant la connexion.

---

## 4. Diagramme de composants (architecture en couches)

```mermaid
flowchart TB
    Client["Client HTTP<br/>navigateur, mobile, Postman"]

    subgraph FILTRES["Filtres servlet"]
        RID["RequestIdFilter<br/>X-Request-Id + MDC"]
        JWT["JwtAuthenticationFilter<br/>signature, iss, exp"]
        CORS["CORS<br/>origines autorisées"]
    end

    subgraph MVC["Spring MVC"]
        CTRL["Contrôleurs REST<br/>@RestController + @PreAuthorize"]
        VAL["Validation Jakarta<br/>@Valid, @ModelAttribute"]
        EXC["GlobalExceptionHandler<br/>ProblemDetail RFC 9457"]
    end

    subgraph METIER["Métier"]
        SVC["Services<br/>@Transactional"]
        MAP["Mappers<br/>entité ↔ DTO"]
        SPEC["Specifications<br/>filtres dynamiques"]
        PAGE["PageUtils<br/>tri sur liste blanche"]
    end

    subgraph PERSIST["Persistance"]
        REPO["Repositories<br/>Spring Data JPA"]
        ENT["Entités JPA<br/>Hibernate 7"]
    end

    DB[("PostgreSQL 17<br/>schéma Flyway")]
    FS[("Disque<br/>uploads/")]

    Client --> RID
    RID --> JWT
    JWT --> CORS
    CORS --> CTRL
    CTRL --> VAL
    CTRL --> SVC
    SVC --> REPO
    REPO --> ENT
    ENT --> DB
    SVC --> MAP
    SVC --> SPEC
    SVC --> PAGE
    SVC --> FS
    CTRL -.->|exceptions| EXC
    JWT -.->|401 / 403| EXC
```

### 4.1 Exemple de collaboration pour un domaine (Article)

```mermaid
classDiagram
    class ArticleController {
        +lister(ArticleFilter, int, int, List)
        +obtenir(Long)
        +creer(ArticleRequest)
        +modifier(Long, ArticleRequest)
        +supprimer(Long)
        +deposerImage(Long, MultipartFile)
    }
    class ArticleService {
        +lister(ArticleFilter, int, int, List)
        +obtenir(Long)
        +creer(ArticleRequest)
        +modifier(Long, ArticleRequest)
        +supprimer(Long)
        +definirImage(Long, MultipartFile)
    }
    class ArticleRepository {
        +findAll(Specification, Pageable)
        +findByIdAvecImage(Long)
    }
    class Article {
        +Long id
        +String libelle
        +BigDecimal prix
        +Integer stock
    }
    class ArticleMapper {
        +toResponse(Article)
        +toEntity(ArticleRequest)
        +appliquer(Article, ArticleRequest)
    }
    class ArticleRequest {
        <<record>>
        +String libelle
        +BigDecimal prix
        +Integer stock
    }
    class ArticleResponse {
        <<record>>
        +Long id
        +String libelle
        +BigDecimal prix
        +FichierResponse image
    }
    class PageResponse {
        <<record>>
        +List contenu
        +int page
        +long totalElements
    }

    ArticleController --> ArticleService
    ArticleController ..> ArticleRequest
    ArticleController ..> ArticleResponse
    ArticleController ..> PageResponse
    ArticleService --> ArticleRepository
    ArticleService --> ArticleMapper
    ArticleRepository --> Article
    ArticleMapper ..> Article
    ArticleMapper ..> ArticleResponse
    ArticleMapper ..> ArticleRequest
```

### 4.2 Rôle des couches

| Couche | Responsabilité | Interdits |
|---|---|---|
| Contrôleur | Routage, validation, permission, codes HTTP et `Location` | Logique métier, entité exposée, accès direct au repository |
| Service | Règles métier, transactions, orchestration, calculs | HTTP, `ResponseEntity` |
| Repository | Requêtes Spring Data, `Specification`, `Pageable`, `EntityGraph` | Règles métier |
| Mapper | Conversion entité ↔ DTO | Accès base |
| Specification | Prédicats JPA dynamiques | Pagination, tri |
| DTO | Contrat public (`record`) | Annotations JPA |
| Exception | Traduction exception → `ProblemDetail` | Logique métier |

---

## 5. DTO et contrats

### 5.1 DTO d'entrée (13 records)

| DTO | Domaine | Champs principaux |
|---|---|---|
| `ArticleRequest` | Article | `libelle`, `description`, `poids`, `prix`, `stock`, `categorie` |
| `ClientRequest` | Client | `nom`, `prenom`, `email`, `telephone`, `adresse`, `vip` (`Boolean`) |
| `CommandeRequest` | Commande | `clientId`, `lignes` (`LigneCommandeRequest`) |
| `LigneCommandeRequest` | Commande | `articleId`, `quantite` |
| `StatutCommandeRequest` | Commande | `statut` |
| `InscriptionRequest` | Auth | `nom`, `prenom`, `email`, `telephone`, `motDePasse`, `confirmationMotDePasse` |
| `ConnexionRequest` | Auth | `email`, `motDePasse` |
| `RafraichirTokenRequest` | Auth | `refreshToken` |
| `DeconnexionRequest` | Auth | `refreshToken` |
| `ChangementMotDePasseRequest` | Auth | `ancienMotDePasse`, `nouveauMotDePasse` |
| `UtilisateurCreateRequest` | Admin | `nom`, `prenom`, `email`, `telephone`, `motDePasse`, `roles`, `actif` |
| `UtilisateurUpdateRequest` | Admin | `nom`, `prenom`, `email`, `telephone`, `roles`, `actif` |
| `ReinitialisationMotDePasseRequest` | Admin | `nouveauMotDePasse` |

### 5.2 DTO de sortie (12 records)

| DTO | Contenu |
|---|---|
| `ArticleResponse` | Article + `image` (`FichierResponse` ou `null`) |
| `ClientResponse` | Client complet |
| `CommandeSummaryResponse` | Entête sans lignes (liste) |
| `CommandeResponse` | Entête + `clientEmail` + `lignes` |
| `LigneCommandeResponse` | `articleId`, `articleLibelle`, `quantite`, `prixUnitaire`, `sousTotal` |
| `FichierResponse` | Métadonnées + `urlContenu` + `urlTelechargement` |
| `AuthResponse` | `accessToken`, `refreshToken`, `tokenType`, `expiresIn`, `utilisateur` |
| `UtilisateurResponse` | Compte + rôles + permissions, sans secret |
| `RoleResponse` | Rôle + permissions |
| `PermissionResponse` | Permission |
| `PageResponse<T>` | `contenu`, `page`, `taille`, `totalElements`, `totalPages`, `premiere`, `derniere`, `nombreElements`, `vide` |
| `ApiInfoResponse` | Accueil (`nom`, `version`, `description`, `documentation`, `sante`) |

### 5.3 Filtres de liste (5 objets)

`ArticleFilter` (recherche, catégorie, prixMin/Max, stockMin/Max, enStock), `ClientFilter`
(recherche, vip), `CommandeFilter` (recherche, statut, clientId, dateDebut, dateFin),
`FichierFilter` (recherche, typeContenu), `UtilisateurFilter` (recherche, role, actif).

---

## 6. Interprétation du modèle

1. **Le domaine est volontairement simple et fortement contraint** : les cardinalités et les
   invariants (prix historisé, stock, unicité d'email, une image par article) sont portés par le
   service, pas seulement par la base. C'est ce qui permet des messages d'erreur métier clairs
   (400) au lieu de laisser remonter des violations SQL (409 génériques).
2. **La sécurité est un modèle RBAC à deux niveaux** : rôles pour l'usage, permissions pour le
   contrôle fin. Les rôles ne sont jamais codés en dur dans les contrôleurs ; seules les
   permissions le sont (`hasAuthority`).
3. **Le choix de `BaseEntity`** évite la duplication de l'audit et du verrouillage optimiste sur
   les 9 entités. Le `@Version` est le seul mécanisme de concurrence : pas de verrou pessimiste,
   ce qui convient à une API de lecture majoritaire.
4. **Le fichier est une entité de première classe**, pas un champ BLOB : métadonnées en base,
   contenu sur disque, ce qui garde la base légère et permet le streaming.
5. **Les DTO sont le contrat public** : le modèle interne peut évoluer (renommage, ajout de
   colonne) sans casser les clients tant que les records restent stables.

### Limites du modèle

- Pas d'héritage de types d'articles (un seul type, avec une catégorie).
- Pas de gestion de stock multi-entrepôt.
- Pas de TVA ni de remise sur les lignes.
- Pas d'historique des changements de statut (seul le statut courant est stocké).
- Pas de devise : les montants sont supposés en francs CFA (XAF) par convention d'affichage.

Ces limites sont des choix de périmètre, pas des oublis ; elles sont reprises dans
[`../roadmap.md`](../roadmap.md).
