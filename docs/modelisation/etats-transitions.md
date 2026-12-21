# Diagrammes d'états-transitions

> Cycles de vie des objets à état du système : commande, refresh token, compte utilisateur,
> jeton d'accès JWT, fichier et article/image. Chaque machine est dérivée du code (`StatutCommande`,
> `CommandeService`, `RefreshTokenService`, `UtilisateurService`, `FichierService`,
> `JwtAuthenticationFilter`) et reliée aux tests qui la vérifient.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Index

| # | Objet | États | États terminaux | Source de vérité |
|---|---|---|---|---|
| E01 | Commande | 6 | `LIVREE`, `ANNULEE` | `StatutCommande`, `CommandeService.transitions()` |
| E02 | Refresh token | 7 (dont 3 révoqués) | Révoqué / expiré / compromis | `RefreshTokenService` |
| E03 | Compte utilisateur | 3 | Supprimé | `UtilisateurService` |
| E04 | Jeton d'accès JWT | 5 (dont 3 rejetés) | Expiré / invalide / inopérant | `JwtService`, `JwtAuthenticationFilter` |
| E05 | Fichier (disque + métadonnées) | 6 | Supprimé / compensé | `FichierService` |
| E06 | Article et son image | 4 | Supprimé | `ArticleService`, `Article` |

Une machine à états décrit **ce qui peut arriver** à un objet et **par quel événement**. Les
événements non listés dans une table de transitions sont refusés par le service (400) ou ignorés
(404, 401), jamais appliqués silencieusement.

---

## 2. E01 — Cycle de vie d'une commande

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : POST /commandes<br/>stock décrémenté, prix historisés

    EN_ATTENTE --> CONFIRMEE : PATCH statut CONFIRMEE
    EN_ATTENTE --> ANNULEE : PATCH statut ANNULEE<br/>/ restaurer le stock
    EN_ATTENTE --> [*] : DELETE /commandes/{id}<br/>/ restaurer le stock

    CONFIRMEE --> EN_PREPARATION : PATCH statut EN_PREPARATION
    CONFIRMEE --> ANNULEE : PATCH statut ANNULEE<br/>/ restaurer le stock

    EN_PREPARATION --> EXPEDIEE : PATCH statut EXPEDIEE
    EN_PREPARATION --> ANNULEE : PATCH statut ANNULEE<br/>/ restaurer le stock

    EXPEDIEE --> LIVREE : PATCH statut LIVREE

    LIVREE --> [*] : suppression interdite
    ANNULEE --> [*] : DELETE /commandes/{id}<br/>stock déjà restauré

    note right of EN_ATTENTE
        Seul état modifiable (PUT)
        et seul état avec suppression
        qui restaure le stock
    end note
    note right of LIVREE
        État terminal métier :
        aucune transition sortante
        et suppression refusée
    end note
    note right of ANNULEE
        État terminal métier :
        aucune transition sortante
        suppression autorisée
    end note
```

### 2.1 Transitions autorisées

| État courant | État cible | Événement | Garde / effet | Endpoint |
|---|---|---|---|---|
| — | `EN_ATTENTE` | Création | Client et articles existants, lignes non vides, pas de doublon d'article, stock suffisant ; stock décrémenté ; prix copiés ; référence générée | `POST /api/v1/commandes` |
| `EN_ATTENTE` | `CONFIRMEE` | Changement de statut | Transition dans la table | `PATCH /api/v1/commandes/{id}/statut` |
| `EN_ATTENTE` | `ANNULEE` | Changement de statut | Stock restauré pour chaque ligne | idem |
| `CONFIRMEE` | `EN_PREPARATION` | Changement de statut | Transition dans la table | idem |
| `CONFIRMEE` | `ANNULEE` | Changement de statut | Stock restauré | idem |
| `EN_PREPARATION` | `EXPEDIEE` | Changement de statut | Transition dans la table | idem |
| `EN_PREPARATION` | `ANNULEE` | Changement de statut | Stock restauré | idem |
| `EXPEDIEE` | `LIVREE` | Changement de statut | Transition dans la table | idem |
| `LIVREE`, `ANNULEE` | — | Changement de statut | Refusé : « statut terminal, aucune transition » | idem |
| `EN_ATTENTE` | (inchangé) | Modification | Stock des anciennes lignes restauré, nouvelles lignes reconstruites et contrôlées, montant recalculé ; référence inchangée | `PUT /api/v1/commandes/{id}` |
| `EN_ATTENTE` | supprimée | Suppression | Stock restauré puis suppression | `DELETE /api/v1/commandes/{id}` |
| `ANNULEE` | supprimée | Suppression | Stock déjà restauré, aucune double restauration | idem |
| `CONFIRMEE`, `EN_PREPARATION`, `EXPEDIEE`, `LIVREE` | — | Suppression | Refusée : « seule une commande EN_ATTENTE ou ANNULEE peut être supprimée » | idem |

### 2.2 Transitions interdites (exemples testés)

| Tentative | Résultat | Preuve |
|---|---|---|
| `EN_ATTENTE → LIVREE` | 400 `REGLE_METIER_NON_RESPECTEE` | `CommandeIntegrationTest.changement_de_statut_respecte_la_machine_a_etats` |
| `EN_ATTENTE → EN_ATTENTE` (identique) | 400 « déjà au statut » | `CommandeIntegrationTest` |
| `EXPEDIEE → ANNULEE` | 400 (transition absente de la table) | `CommandeIntegrationTest` |
| Modifier une commande `CONFIRMEE` | 400 | `CommandeIntegrationTest` |
| Supprimer une commande `CONFIRMEE` | 400 | `CommandeIntegrationTest` |
| Statut inconnu (`TERMINEE`) | 400 `CORPS_REQUETE_INVALIDE` | `CommandeIntegrationTest` |

### 2.3 Effets sur le stock

| Opération | Effet stock | Transaction |
|---|---|---|
| Création | − quantité de chaque ligne | Une seule transaction ; rollback si une ligne échoue |
| Modification (`EN_ATTENTE`) | + anciennes quantités puis − nouvelles quantités | Même transaction, `flush` final |
| Annulation (`→ ANNULEE`) | + quantités de toutes les lignes | Même transaction que le changement de statut |
| Suppression (`EN_ATTENTE`) | + quantités de toutes les lignes | Avant `delete` |
| Suppression (`ANNULEE`) | Aucun (déjà restauré à l'annulation) | — |
| Autres transitions | Aucun | — |

### 2.4 Interprétation

La machine à états est **stricte et volontairement pauvre** : un seul chemin nominal
(`EN_ATTENTE → CONFIRMEE → EN_PREPARATION → EXPEDIEE → LIVREE`), une sortie latérale
(`ANNULEE`) possible avant l'expédition uniquement. Cette contrainte empêche de « rétrograder »
une commande livrée ou d'annuler une commande déjà expédiée, ce qui protège l'historique
commercial et la cohérence du stock. Toutes les transitions passent par `changerStatut`, point
unique de contrôle. Le stock est le seul effet de bord, et il est toujours compensé selon le
chemin emprunté.

---

## 3. E02 — Cycle de vie d'un refresh token

```mermaid
stateDiagram-v2
    [*] --> ACTIF : connexion / inscription / rotation<br/>64 octets aléatoires, SHA-256 stocké

    ACTIF --> CONSOMME : rafraîchir() valide<br/>revoque = true + nouveau jeton émis
    ACTIF --> REVOQUE : déconnexion<br/>revoque = true
    ACTIF --> EXPIRE : dateExpiration dépassée
    ACTIF --> REVOQUE_SECURITE : changement mot de passe,<br/>réinitialisation admin,<br/>désactivation ou suppression du compte

    EXPIRE --> EXPIRE_REJETE : présenté à nouveau<br/>marqué revoqué, 401
    EXPIRE_REJETE --> CONSOMME : re-présenté<br/>(revoque = true)

    CONSOMME --> COMPROMISSION : réutilisation détectée<br/>révocation de TOUTES les sessions
    REVOQUE --> COMPROMISSION : jeton révoqué re-présenté<br/>révocation de TOUTES les sessions
    REVOQUE_SECURITE --> COMPROMISSION : re-présenté

    COMPROMISSION --> [*] : 401 AUTHENTIFICATION_ECHOUEE
    REVOQUE --> [*] : déconnexion idempotente
    REVOQUE_SECURITE --> [*] : 401
```

### 3.1 États et signification

| État | `revoque` | Signification | Peut être utilisé pour rafraîchir ? |
|---|---|---|---|
| `ACTIF` | `false` | Session valide, non expirée | Oui (une seule fois) |
| `CONSOMME` | `true` | Jeton déjà utilisé pour une rotation | Non → déclenche la compromission |
| `REVOQUE` | `true` | Déconnecté volontairement | Non → déclenche la compromission |
| `EXPIRE` | `false` puis `true` | Durée de vie dépassée (7 jours par défaut) | Non ; marqué révoqué à la première présentation |
| `REVOQUE_SECURITE` | `true` | Révocation globale (mot de passe, compte) | Non |
| `COMPROMISSION` | `true` (tous) | Réutilisation d'un jeton révoqué : toutes les sessions de l'utilisateur sont révoquées | Non, 401 pour tous ses jetons |

### 3.2 Détail de la vérification (`RefreshTokenService.rafraichir`)

| Ordre | Vérification | Résultat si échec |
|---|---|---|
| 1 | SHA-256 du jeton puis `findByTokenHash` | 401 `AUTHENTIFICATION_ECHOUEE` (jeton inconnu) |
| 2 | `jeton.isRevoque()` | `revoquerTousParUtilisateur` puis 401 |
| 3 | `dateExpiration.isBefore(now)` | `revoque = true`, `save`, puis 401 |
| 4 | `utilisateur.isActif()` | `revoquerTousParUtilisateur` puis 401 |
| 5 | Rotation | Ancien `revoque = true`, nouveau jeton émis, 200 `AuthResponse` |

### 3.3 Points de révocation

| Déclencheur | Portée | Endpoint / code |
|---|---|---|
| Déconnexion | Un seul jeton (celui fourni) | `POST /api/v1/auth/deconnexion` |
| Rafraîchissement | L'ancien jeton (rotation) | `POST /api/v1/auth/rafraichir` |
| Réutilisation d'un jeton révoqué | Tous les jetons de l'utilisateur | `POST /api/v1/auth/rafraichir` → 401 |
| Changement de mot de passe | Tous les jetons de l'utilisateur | `PUT /api/v1/auth/mot-de-passe` |
| Réinitialisation par admin | Tous les jetons de la cible | `PUT /api/v1/utilisateurs/{id}/mot-de-passe` |
| Désactivation (`actif = false`) | Tous les jetons de la cible | `PUT /api/v1/utilisateurs/{id}` |
| Suppression du compte | Tous les jetons puis cascade SQL | `DELETE /api/v1/utilisateurs/{id}` |

### 3.4 Interprétation

Le refresh token est **opaque, haché et à usage unique**. La rotation transforme chaque
rafraîchissement en un couple « consommer / émettre ». La détection de réutilisation est
volontairement large : **tout** jeton révoqué re-présenté (y compris après une simple
déconnexion ou une expiration) révoque toutes les sessions de l'utilisateur. Le compromis est un
léger risque de déni de service si un client rejoue un vieux jeton, jugé acceptable face au
risque de vol. La transaction utilise `noRollbackFor = AuthenticationFailedException.class`
pour que les révocations soient validées même quand un 401 est levé. Il n'existe pas encore de
purge des jetons expirés (voir [`../roadmap.md`](../roadmap.md)).

---

## 4. E03 — Cycle de vie d'un compte utilisateur

```mermaid
stateDiagram-v2
    [*] --> ACTIF : inscription publique (rôle LECTEUR)<br/>ou création admin avec actif = true
    [*] --> DESACTIVE : création admin avec actif = false

    ACTIF --> DESACTIVE : PUT /utilisateurs/{id}<br/>actif = false<br/>/ révocation de tous les jetons
    DESACTIVE --> ACTIF : PUT /utilisateurs/{id}<br/>actif = true

    ACTIF --> SUPPRIME : DELETE /utilisateurs/{id}<br/>/ révocation + suppression
    DESACTIVE --> SUPPRIME : DELETE /utilisateurs/{id}

    note right of ACTIF
        Connexion possible.
        Chaque requête recharge
        actif + rôles + permissions.
    end note
    note right of DESACTIVE
        Connexion refusée (401 générique).
        Le JWT encore valide devient
        inopérant au filtre suivant.
    end note
    note right of SUPPRIME
        Définitif : cascade sur
        refresh_tokens et utilisateur_roles.
    end note
```

### 4.1 Transitions et garde-fous

| Événement | De → vers | Garde | Effet annexe |
|---|---|---|---|
| Inscription | — → `ACTIF` | Email unique, mot de passe robuste, confirmation identique | Rôle `LECTEUR`, jetons émis |
| Création admin | — → `ACTIF` / `DESACTIVE` | Email unique, rôles valides, mot de passe robuste | Jetons non émis |
| Modification admin | `ACTIF` → `ACTIF` | Rôles valides ; si admin actif : rester actif et admin | Changement de rôle effectif immédiatement |
| Désactivation | `ACTIF` → `DESACTIVE` | Impossible sur soi-même ; impossible si dernier admin actif | Tous les refresh tokens révoqués |
| Réactivation | `DESACTIVE` → `ACTIF` | — | Aucun jeton réémis |
| Suppression | `ACTIF`/`DESACTIVE` → `SUPPRIME` | Impossible sur soi-même ; impossible si dernier admin actif | Révocation puis suppression, cascade SQL |

### 4.2 Garde-fous « dernier administrateur »

| Situation | Résultat |
|---|---|
| Un admin actif se désactive (`actif = false`) | 400 « Vous ne pouvez pas désactiver votre propre compte ni vous retirer le rôle ADMIN. » |
| Un admin actif se retire le rôle `ADMIN` | 400 (même message) |
| Un admin tente de désactiver ou retirer `ADMIN` au dernier admin actif | 400 « Impossible : il doit rester au moins un administrateur actif. » |
| Un admin tente de se supprimer | 400 « auto-suppression interdite » |
| Un admin tente de supprimer le dernier admin actif | 400 « Impossible de supprimer le dernier administrateur actif. » |

### 4.3 Interprétation

L'état `DESACTIVE` est **réversible**, `SUPPRIME` ne l'est pas. La désactivation coupe l'accès
immédiatement à deux niveaux : les refresh tokens sont révoqués, et le filtre JWT vérifie
`UserPrincipal.isEnabled()` à chaque requête, ce qui rend inopérant un access token encore
valide. Un compte réactivé retrouve ses rôles ; l'utilisateur doit simplement se reconnecter.
La protection du dernier administrateur actif évite de verrouiller définitivement
l'administration de l'instance.

---

## 5. E04 — Cycle de vie d'un jeton d'accès JWT

```mermaid
stateDiagram-v2
    [*] --> EMIS : connexion, inscription,<br/>rafraîchissement
    EMIS --> VALIDE : signature HS512, iss et exp vérifiés<br/>+ compte actif
    EMIS --> INVALIDE : signature altérée,<br/>mauvais issuer, malformé
    VALIDE --> VALIDE : chaque requête<br/>(droits rechargés en base)
    VALIDE --> EXPIRE : exp dépassée (15 min)
    VALIDE --> INOPERANT : compte désactivé ou supprimé<br/>entre-temps
    EXPIRE --> [*] : 401 NON_AUTHENTIFIE
    INVALIDE --> [*] : 401 NON_AUTHENTIFIE
    INOPERANT --> [*] : 401 NON_AUTHENTIFIE
    note right of VALIDE
        Sans état côté serveur :
        aucune liste noire.
        Une déconnexion ne
        l'invalide pas.
    end note
```

### 5.1 Vérifications à chaque requête

| Ordre | Contrôle | Code / composant | Si échec |
|---|---|---|---|
| 1 | En-tête `Authorization: Bearer <jeton>` présent | `JwtAuthenticationFilter` | Requête non authentifiée → 401 sur route protégée |
| 2 | Signature, `iss`, `exp` | `JwtService.extraireSujet` | Jeton ignoré (debug), puis 401 |
| 3 | Utilisateur existant en base (par email) | `CustomUserDetailsService` | Contexte vidé → 401 |
| 4 | Compte actif (`isEnabled`) | `JwtAuthenticationFilter` | Contexte vidé → 401 |
| 5 | Rôles et permissions à jour | `UserPrincipal.depuis` | Autorités rechargées immédiatement |
| 6 | Permission requise (`hasAuthority`) | `@PreAuthorize` | 403 `ACCES_REFUSE` |

### 5.2 Contenu du jeton

| Claim | Source | Sensible ? |
|---|---|---|
| `iss` | `app.jwt.issuer` | Non |
| `sub` | Email de l'utilisateur | Non (identifiant de connexion) |
| `uid` | Id numérique | Non |
| `roles` | Noms de rôles triés | Non |
| `iat`, `exp` | Émission + 15 min | Non |
| `jti` | UUID aléatoire | Non |

Aucun mot de passe, aucun hash, aucune permission nominative n'est placé dans le jeton : les
permissions sont rechargées depuis la base.

### 5.3 Interprétation

Le JWT est **stateless** : sa validité cryptographique est de 15 minutes, mais son efficacité
réelle dépend de l'état du compte relu à chaque requête. Une déconnexion ne l'invalide pas
immédiatement : il faut soit attendre `exp`, soit utiliser le refresh token (révoqué) pour que le
client cesse de renouveler. En cas de compromission d'un access token, la désactivation du compte
ou le changement de mot de passe coupe l'accès au prochain appel. Le `jti` est prévu pour une
future liste noire ([`../roadmap.md`](../roadmap.md)).

---

## 6. E05 — Cycle de vie d'un fichier

```mermaid
stateDiagram-v2
    [*] --> ECRIT : POST /fichiers ou image article<br/>UUID + extension détectée écrits sur disque

    ECRIT --> ENREGISTRE : INSERT fichiers réussi<br/>métadonnées + SHA-256
    ECRIT --> COMPENSE : échec de l'INSERT<br/>suppression physique de compensation

    ENREGISTRE --> IMAGE_ARTICLE : POST /articles/{id}/image<br/>ou remplacement
    IMAGE_ARTICLE --> ENREGISTRE : DELETE /articles/{id}/image<br/>ou remplacement par une autre image
    IMAGE_ARTICLE --> SUPPRIME_APRES_COMMIT : DELETE /articles/{id}
    ENREGISTRE --> SUPPRIME_APRES_COMMIT : DELETE /fichiers/{id}<br/>(refusé si utilisé comme image)

    SUPPRIME_APRES_COMMIT --> SUPPRIME : COMMIT puis<br/>suppression physique afterCommit
    COMPENSE --> [*]
    SUPPRIME --> [*]

    note right of IMAGE_ARTICLE
        Un fichier ne peut être
        l'image que d'un seul article
        (contrainte UNIQUE sur image_id).
        Suppression directe refusée : 400.
    end note
    note left of ECRIT
        Si le processus s'arrête entre
        l'écriture et l'INSERT, un
        fichier orphelin peut rester
        sur le disque (pas de balayage).
    end note
```

### 6.1 États et transitions

| État | Disque | Table `fichiers` | Référencé par un article |
|---|---|---|---|
| `ECRIT` | Oui | Non encore | Non |
| `ENREGISTRE` | Oui | Oui | Non |
| `IMAGE_ARTICLE` | Oui | Oui | Oui (`article.image_id`) |
| `SUPPRIME_APRES_COMMIT` | Oui (jusqu'au commit) | Supprimé en transaction | Non |
| `SUPPRIME` | Non | Non | Non |
| `COMPENSE` | Non | Non | Non |

### 6.2 Règles associées

| Événement | Contrôle | Effet | Code si refus |
|---|---|---|---|
| Upload | Non vide, ≤ 5 Mo, type réel JPEG/PNG/GIF/WEBP, nom nettoyé | Écriture `<UUID>.<ext>`, SHA-256, INSERT | 400 `REGLE_METIER_NON_RESPECTEE`, 413 `FICHIER_TROP_VOLUMINEUX`, 500 `ERREUR_STOCKAGE` |
| Association à un article | Article existant, upload valide | `article.image = fichier` | 404, 400 |
| Remplacement | Ancienne image éventuelle | Nouvelle associée ; ancienne supprimée après commit | 400 / 413 |
| Détachement (`DELETE /articles/{id}/image`) | Article existant, image présente | `article.image = null`, suppression après commit | 404 |
| Suppression directe | Fichier non utilisé comme image | DELETE métadonnées puis physique après commit | 400 si image d'article |
| Lecture (`contenu`, `telecharger`) | Métadonnées et fichier physique présents | Flux `Resource` | 404, 500 `ERREUR_STOCKAGE` |
| Suppression de l'article | Article non commandé | Article supprimé, image supprimée après commit | 400 si commandé |

### 6.3 Interprétation

Le fichier vit sur **deux supports** (disque et base) qui ne peuvent pas être modifiés dans la
même transaction. L'ordre choisi — écrire le fichier puis insérer les métadonnées — est compensé
par une suppression physique si l'INSERT échoue. Dans l'autre sens (suppression), la base est
modifiée d'abord et le disque n'est touché **qu'après commit** via
`TransactionSynchronization.afterCommit`. Le seul cas non couvert est l'arrêt brutal du processus
entre l'écriture disque et l'INSERT (fichier orphelin) ou après le commit et avant la suppression
physique (fichier orphelin aussi) : ces cas sont documentés comme limite et candidats à une tâche
de nettoyage.

---

## 7. E06 — Cycle de vie d'un article et de son image

```mermaid
stateDiagram-v2
    [*] --> SANS_IMAGE : POST /articles
    SANS_IMAGE --> AVEC_IMAGE : POST /articles/{id}/image
    AVEC_IMAGE --> AVEC_IMAGE : POST /articles/{id}/image<br/>/ ancienne image supprimée après commit
    AVEC_IMAGE --> SANS_IMAGE : DELETE /articles/{id}/image<br/>/ image supprimée après commit

    SANS_IMAGE --> SANS_IMAGE : PUT /articles/{id}<br/>champs modifiés, image conservée
    AVEC_IMAGE --> AVEC_IMAGE : PUT /articles/{id}<br/>champs modifiés, image conservée

    SANS_IMAGE --> SUPPRIME : DELETE /articles/{id}<br/>(si non commandé)
    AVEC_IMAGE --> SUPPRIME : DELETE /articles/{id}<br/>(si non commandé)<br/>/ image supprimée après commit
    SANS_IMAGE --> INDELIBLE : DELETE refusé<br/>(article présent dans une commande)
    AVEC_IMAGE --> INDELIBLE : DELETE refusé<br/>(article présent dans une commande)

    SUPPRIME --> [*]
    INDELIBLE --> [*]
```

> Lecture : le `PUT` est une transition réflexive sur `SANS_IMAGE` ou `AVEC_IMAGE` ; il ne
> modifie jamais l'image. `INDELIBLE` est l'état logique d'un article référencé par au moins une
> ligne de commande : toute tentative de suppression est refusée (400), l'article reste utilisable.

### 7.1 Transitions et invariants

| Événement | Condition | Résultat | Invariant préservé |
|---|---|---|---|
| Création | Validation `ArticleRequest` | Article sans image, `categorie` par défaut `AUTRE` | Prix ≥ 0, stock ≥ 0, poids ≥ 0 |
| Modification | Article existant | Champs remplacés, image et id conservés | `@Version` incrémenté |
| Ajout d'image | Article existant, fichier valide | Image associée (`image_id` unique) | Un fichier = une image d'article au plus |
| Remplacement d'image | Article avec image | Nouvelle associée, ancienne détachée puis supprimée après commit | Aucune fenêtre sans image après commit |
| Suppression d'image | Article avec image | `image_id = null`, fichier supprimé après commit | Le fichier redevient supprimable librement |
| Suppression d'article | Aucune ligne de commande ne référence l'article | Article supprimé, image éventuelle supprimée après commit | Historique des commandes intact |
| Suppression d'article commandé | `existsByLignesArticleId(id) = true` | 400 `REGLE_METIER_NON_RESPECTEE` | Prix historisés dans `ligne_commandes` préservés |
| Image bloquée | `DELETE /fichiers/{id}` sur `image_id` | 400 | Pas de pointeur d'article vers un fichier supprimé |

### 7.2 Interprétation

L'article est **indélébile dès qu'il entre dans une commande**, car les lignes de commande
conservent son identifiant et son prix historisé. L'image est un satellite : elle peut être
remplacée ou retirée sans toucher à l'article, et elle suit l'article dans la suppression. Le
choix de conserver l'image lors d'un `PUT` évite qu'une simple modification de libellé efface
la photo du produit. La suppression différée après commit garantit qu'un rollback ne laisse
jamais un article sans image alors que le fichier aurait déjà disparu du disque.

---

## 8. Synthèse transverse

| Machine | État initial | États terminaux | Transaction clé | Test principal |
|---|---|---|---|---|
| E01 Commande | `EN_ATTENTE` | `LIVREE`, `ANNULEE` (ou suppression) | `@Transactional` + `saveAndFlush` | `CommandeIntegrationTest` (7 tests) |
| E02 Refresh token | `ACTIF` | Révoqué / expiré / compromis | `noRollbackFor = AuthenticationFailedException` | `AuthSecuriteIntegrationTest` (15 tests) |
| E03 Compte | `ACTIF` (ou désactivé à la création) | `SUPPRIME` | `@Transactional` + révocation | `UtilisateurIntegrationTest` (9 tests) |
| E04 JWT | `EMIS` | `EXPIRE`, `INVALIDE`, `INOPERANT` | Sans état | `AuthSecuriteIntegrationTest` |
| E05 Fichier | `ECRIT` | `SUPPRIME`, `COMPENSE` | Compensation + `afterCommit` | `FichierIntegrationTest` (7 tests) |
| E06 Article/image | `SANS_IMAGE` | `SUPPRIME`, `INDELIBLE` | `@Transactional` + `afterCommit` | `ArticleIntegrationTest` (7 tests) + `FichierIntegrationTest` |

### 8.1 Ce qui ne change pas d'état

- Une **lecture** (`GET`) ne modifie jamais l'état d'une entité.
- Un **échec de validation** (400) ou d'autorisation (401/403) laisse l'objet dans son état
  précédent, grâce au rollback de la transaction.
- Un **changement de rôle** ne change pas l'état du compte : il change ses autorités effectives à
  la requête suivante (le JWT reste valide).
- Un **échec de connexion** ne désactive pas le compte (pas de verrouillage après N essais dans
  ce périmètre, voir [`../roadmap.md`](../roadmap.md)).

### 8.2 Limites connues

- Pas d'historique des transitions de statut de commande (seul le statut courant est stocké).
- Pas de purge automatique des refresh tokens expirés ou révoqués.
- Pas de liste noire de JWT : la fenêtre maximale d'un jeton volé est sa durée de vie (15 min).
- Pas de tâche de nettoyage des fichiers orphelins sur le disque.
- Pas de verrouillage de compte après échecs répétés de connexion.

Ces limites sont des choix de périmètre cohérents avec la cible « API de référence » ; elles sont
reprises dans [`interactions-et-frequences.md`](interactions-et-frequences.md) et
[`resultats-et-interpretations.md`](resultats-et-interpretations.md).
