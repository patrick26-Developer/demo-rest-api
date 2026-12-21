# Diagrammes de séquence

> Tous les scénarios d'interaction du système : authentification, CRUD, fichiers, commandes,
> administration, erreurs et démarrage. Chaque diagramme est suivi d'une interprétation courte.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Index des scénarios

| # | Scénario | Domaine | Type |
|---|---|---|---|
| S01 | Connexion et émission des jetons | Auth | Succès |
| S02 | Requête authentifiée générique | Transverse | Succès |
| S03 | Inscription publique | Auth | Succès |
| S04 | Rafraîchissement avec rotation | Auth | Succès |
| S05 | Réutilisation d'un refresh token | Auth | Sécurité |
| S06 | Déconnexion | Auth | Succès |
| S07 | Changement de mot de passe | Auth | Succès |
| S08 | Création d'article | Articles | Succès |
| S09 | Liste filtrée, triée, paginée | Articles | Succès |
| S10 | Modification d'article | Articles | Succès |
| S11 | Suppression d'article | Articles | Succès + refus |
| S12 | Upload / remplacement d'image d'article | Articles | Succès |
| S13 | CRUD client (création, modification, suppression) | Clients | Succès + refus |
| S14 | Création de commande | Commandes | Succès |
| S15 | Modification d'une commande en attente | Commandes | Succès |
| S16 | Changement de statut | Commandes | Succès + refus |
| S17 | Suppression de commande | Commandes | Succès + refus |
| S18 | Upload de fichier | Fichiers | Succès |
| S19 | Affichage inline / téléchargement | Fichiers | Succès |
| S20 | Suppression de fichier | Fichiers | Succès + refus |
| S21 | Création d'utilisateur et effet immédiat d'un rôle | Administration | Succès |
| S22 | Réinitialisation, désactivation, suppression | Administration | Succès + garde-fous |
| S23 | Erreur de validation 400 | Erreurs | Alternatif |
| S24 | 401 et 403 de la chaîne de sécurité | Erreurs | Alternatif |
| S25 | 405, 415, 413, 409 et 500 | Erreurs | Alternatif |
| S26 | Démarrage : Flyway, validation, seed | Système | Succès |

---

## S01 — Connexion et émission des jetons

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant F as RequestIdFilter
    participant S as SecurityFilterChain
    participant A as AuthController
    participant V as AuthService
    participant U as UtilisateurRepository
    participant P as PasswordEncoder
    participant J as JwtService
    participant R as RefreshTokenService
    participant D as PostgreSQL

    C->>F: POST /api/v1/auth/connexion
    F->>F: X-Request-Id + MDC traceId
    F->>S: requête
    S->>A: route publique
    A->>A: @Valid ConnexionRequest
    A->>V: connecter(requete)
    V->>U: findByEmailAvecDroits(email)
    U->>D: SELECT utilisateur + rôles + permissions
    D-->>U: lignes
    U-->>V: Utilisateur
    V->>P: matches(motDePasse, hash BCrypt)
    P-->>V: true
    V->>J: genererAccessToken(utilisateur)
    J-->>V: JWT HS512 (15 min)
    V->>R: creer(utilisateur)
    R->>R: 64 octets aléatoires + SHA-256
    R->>D: INSERT refresh_tokens
    V-->>A: AuthResponse
    A-->>C: 200 + accessToken + refreshToken
```

**Interprétation** : la connexion est le seul scénario qui crée un refresh token. Le mot de passe
n'est jamais stocké ni journalisé en clair ; seul son hash BCrypt est comparé. Le refresh token en
clair n'existe que dans la réponse, la base ne contient que son condensé SHA-256.

---

## S02 — Requête authentifiée générique

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant F as RequestIdFilter
    participant J as JwtAuthenticationFilter
    participant U as CustomUserDetailsService
    participant D as PostgreSQL
    participant Ctl as Contrôleur
    participant S as Service
    participant R as Repository
    participant M as Mapper
    participant E as GlobalExceptionHandler

    C->>F: GET /api/v1/articles?...
    F->>F: X-Request-Id + MDC
    F->>J: Authorization: Bearer <JWT>
    J->>J: vérifie signature, iss, exp
    J->>U: loadUserByUsername(sub)
    U->>D: SELECT utilisateur + droits
    D-->>U: utilisateur actif
    U-->>J: UserPrincipal
    J->>J: SecurityContext = ROLE_* + permissions
    J->>Ctl: requête authentifiée
    Ctl->>Ctl: @PreAuthorize(hasAuthority(...))
    Ctl->>S: appel métier
    S->>R: requête JPA
    R->>D: SELECT / COUNT
    D-->>R: entités
    R-->>S: Page ou entité
    S->>M: toResponse(...)
    M-->>S: DTO record
    S-->>Ctl: DTO
    Ctl-->>C: 200 JSON + X-Request-Id
    Ctl-->>E: exception éventuelle
    E-->>C: ProblemDetail RFC 9457
```

**Interprétation** : chaque requête recharge l'utilisateur, ses rôles et ses permissions depuis la
base. C'est ce qui garantit qu'une désactivation ou un changement de rôle s'applique immédiatement,
sans attendre l'expiration du JWT. Le coût est une requête supplémentaire par appel, acceptable
pour ce périmètre.

---

## S03 — Inscription publique

```mermaid
sequenceDiagram
    autonumber
    actor C as Visiteur
    participant A as AuthController
    participant V as AuthService
    participant U as UtilisateurRepository
    participant R as RoleRepository
    participant P as PasswordEncoder
    participant J as JwtService
    participant RT as RefreshTokenService
    participant D as PostgreSQL

    C->>A: POST /api/v1/auth/inscription
    A->>A: @Valid InscriptionRequest
    A->>V: inscrire(requete)
    V->>V: motDePasse == confirmation ?
    alt confirmation différente
        V-->>A: BusinessException
        A-->>C: 400 REGLE_METIER_NON_RESPECTEE
    end
    V->>U: existsByEmailIgnoreCase(email)
    U->>D: SELECT count
    alt email déjà pris
        V-->>A: DuplicateResourceException
        A-->>C: 409 RESSOURCE_EN_DOUBLE
    end
    V->>R: findByNom(LECTEUR)
    R->>D: SELECT role
    D-->>R: rôle LECTEUR
    V->>P: encode(motDePasse)
    P-->>V: hash BCrypt
    V->>U: saveAndFlush(utilisateur)
    U->>D: INSERT utilisateurs + utilisateur_roles
    V->>J: genererAccessToken(utilisateur)
    V->>RT: creer(utilisateur)
    RT->>D: INSERT refresh_tokens
    V-->>A: AuthResponse
    A-->>C: 201 + jetons (sans Location)
```

**Interprétation** : l'inscription impose toujours le rôle `LECTEUR` ; aucun champ ne permet de
demander un autre rôle. L'email est normalisé en minuscules et son unicité est vérifiée avant
l'insertion, avec la contrainte unique comme filet de sécurité (409).

---

## S04 — Rafraîchissement avec rotation

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant A as AuthController
    participant V as AuthService
    participant R as RefreshTokenService
    participant RT as RefreshTokenRepository
    participant U as UtilisateurRepository
    participant J as JwtService
    participant D as PostgreSQL

    C->>A: POST /api/v1/auth/rafraichir {refreshToken}
    A->>V: rafraichir(jeton)
    V->>R: rafraichir(jeton)
    R->>R: SHA-256(jeton)
    R->>RT: findByTokenHash(hash)
    RT->>D: SELECT refresh_tokens
    D-->>RT: jeton trouvé
    alt jeton inconnu, expiré ou révoqué
        R-->>V: AuthenticationFailedException
        V-->>A: 401
        A-->>C: 401 AUTHENTIFICATION_ECHOUEE
    end
    R->>U: charge l'utilisateur
    U->>D: SELECT utilisateur + droits
    alt compte désactivé
        R->>RT: revoquerTousParUtilisateur(id)
        R-->>V: AuthenticationFailedException
    end
    R->>RT: ancien.revoque = true
    R->>RT: save(nouveau jeton + SHA-256)
    R->>J: genererAccessToken(utilisateur)
    R-->>V: AuthResponse (rotation)
    V-->>A: AuthResponse
    A-->>C: 200 + nouveaux jetons
```

**Interprétation** : un refresh token ne sert **qu'une fois**. La rotation révoque l'ancien et en
émet un nouveau dans la même transaction. `@Transactional(noRollbackFor =
AuthenticationFailedException.class)` garantit que la révocation est validée même si un 401 est
levé ensuite.

---

## S05 — Réutilisation d'un refresh token

```mermaid
sequenceDiagram
    autonumber
    actor C as Client (ou attaquant)
    participant A as AuthController
    participant V as AuthService
    participant R as RefreshTokenService
    participant RT as RefreshTokenRepository
    participant D as PostgreSQL

    C->>A: POST /auth/rafraichir {ancien jeton déjà utilisé}
    A->>V: rafraichir(jeton)
    V->>R: rafraichir(jeton)
    R->>RT: findByTokenHash(SHA-256)
    RT->>D: SELECT
    D-->>RT: jeton avec revoque = true
    R->>RT: revoquerTousParUtilisateur(utilisateurId)
    RT->>D: UPDATE refresh_tokens SET revoque = true
    R-->>V: AuthenticationFailedException
    V-->>A: exception (transaction validée)
    A-->>C: 401 AUTHENTIFICATION_ECHOUEE
    Note over C,D: Toutes les sessions de l'utilisateur sont révoquées
```

**Interprétation** : c'est la contre-mesure en cas de vol de jeton. Si un ancien refresh token est
présenté, le système suppose une compromission et révoque **toutes** les sessions de l'utilisateur.
L'utilisateur devra se reconnecter.

---

## S06 — Déconnexion

```mermaid
sequenceDiagram
    autonumber
    actor C as Utilisateur
    participant J as JwtAuthenticationFilter
    participant A as AuthController
    participant V as AuthService
    participant R as RefreshTokenService
    participant RT as RefreshTokenRepository
    participant D as PostgreSQL

    C->>J: POST /auth/deconnexion + JWT + refreshToken
    J->>J: authentifie (JWT valide)
    J->>A: requête
    A->>V: deconnecter(refreshToken)
    V->>R: revoquer(jeton)
    R->>RT: findByTokenHash(SHA-256)
    alt jeton connu
        R->>D: UPDATE revoque = true
    else jeton inconnu
        R->>R: ignore silencieusement
    end
    V-->>A: fin
    A-->>C: 204
    Note over C,A: L'access token reste valide jusqu'à son expiration (≤ 15 min)
```

**Interprétation** : la déconnexion est volontairement silencieuse sur un jeton inconnu (pas de
fuite d'information). Le JWT d'accès reste valide jusqu'à son expiration : c'est le compromis
stateless assumé, documenté dans `securite.md`.

---

## S07 — Changement de mot de passe

```mermaid
sequenceDiagram
    autonumber
    actor C as Utilisateur
    participant A as AuthController
    participant V as AuthService
    participant U as UtilisateurRepository
    participant P as PasswordEncoder
    participant R as RefreshTokenService
    participant D as PostgreSQL

    C->>A: PUT /auth/mot-de-passe {ancien, nouveau}
    A->>A: @Valid ChangementMotDePasseRequest
    A->>V: changerMotDePasse(requete)
    V->>U: findByIdAvecDroits(utilisateurCourant)
    U->>D: SELECT utilisateur
    V->>P: matches(ancien, hash)
    alt ancien incorrect
        V-->>A: BusinessException
        A-->>C: 400 REGLE_METIER_NON_RESPECTEE
    end
    V->>V: nouveau == ancien ?
    alt identique
        V-->>A: BusinessException
        A-->>C: 400
    end
    V->>P: encode(nouveau)
    V->>U: saveAndFlush(utilisateur)
    U->>D: UPDATE mot_de_passe
    V->>R: revoquerTous(utilisateurId)
    R->>D: UPDATE refresh_tokens
    V-->>A: fin
    A-->>C: 204
```

**Interprétation** : le changement de mot de passe révoque toutes les sessions. L'utilisateur doit
se reconnecter sur tous ses appareils ; c'est une mesure de sécurité standard après compromission
présumée.

---

## S08 — Création d'article

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as ArticleController
    participant S as ArticleService
    participant R as ArticleRepository
    participant M as ArticleMapper
    participant D as PostgreSQL

    C->>Ctl: POST /api/v1/articles (JSON)
    Ctl->>Ctl: @PreAuthorize(ARTICLE_CREATE)
    Ctl->>Ctl: @Valid ArticleRequest
    Ctl->>S: creer(requete)
    S->>M: toEntity(requete)
    M-->>S: Article
    S->>R: saveAndFlush(article)
    R->>D: INSERT article (audit + version)
    D-->>R: id généré
    R-->>S: Article persisté
    S->>M: toResponse(article)
    M-->>S: ArticleResponse
    S-->>Ctl: ArticleResponse
    Ctl-->>C: 201 + Location: /api/v1/articles/{id}
```

**Interprétation** : la création ne fait aucune vérification d'unicité (le libellé n'est pas
unique). La transaction couvre l'insertion et la construction de la réponse ; le `Location` est
calculé à partir de l'id généré.

---

## S09 — Liste filtrée, triée et paginée

```mermaid
sequenceDiagram
    autonumber
    actor C as Lecteur
    participant Ctl as ArticleController
    participant S as ArticleService
    participant P as PageUtils
    participant Sp as ArticleSpecifications
    participant R as ArticleRepository
    participant D as PostgreSQL

    C->>Ctl: GET /articles?categorie=...&sort=prix,desc&page=0&size=5
    Ctl->>Ctl: lie ArticleFilter, page, size, sort
    Ctl->>S: lister(filtre, page, size, tris)
    S->>P: construire(page, size, tris, liste blanche)
    alt tri invalide
        P-->>S: InvalidSortException
        S-->>Ctl: 400 TRI_INVALIDE
    end
    P-->>S: Pageable
    S->>Sp: avecFiltre(filtre)
    Sp-->>S: Specification
    S->>R: findAll(spec, pageable)
    R->>D: SELECT COUNT + SELECT page
    D-->>R: total + lignes
    R-->>S: Page<Article>
    S->>S: PageResponse.depuis(page, mapper)
    S-->>Ctl: PageResponse<ArticleResponse>
    Ctl-->>C: 200 JSON
```

**Interprétation** : le tri est validé **avant** d'atteindre Hibernate. Sans liste blanche, un
champ inconnu provoquerait une erreur 500 et exposerait le modèle interne. La recherche échappe
`%`, `_` et `\`, donc un `%` saisi par l'utilisateur n'est pas un joker.

---

## S10 — Modification d'article

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as ArticleController
    participant S as ArticleService
    participant R as ArticleRepository
    participant M as ArticleMapper
    participant D as PostgreSQL

    C->>Ctl: PUT /articles/{id} (JSON)
    Ctl->>Ctl: @PreAuthorize(ARTICLE_UPDATE) + @Valid
    Ctl->>S: modifier(id, requete)
    S->>R: findByIdAvecImage(id)
    alt article absent
        S-->>Ctl: ResourceNotFoundException
        Ctl-->>C: 404 RESSOURCE_INTROUVABLE
    end
    S->>M: appliquer(article, requete)
    M-->>S: article modifié
    S->>R: saveAndFlush(article)
    R->>D: UPDATE article (version + 1)
    alt version obsolète
        R-->>S: OptimisticLockingFailureException
        S-->>Ctl: 409 CONFLIT_CONCURRENCE
    end
    S->>M: toResponse(article)
    S-->>Ctl: ArticleResponse
    Ctl-->>C: 200
```

**Interprétation** : le mapper `appliquer` conserve l'identité et l'image ; seuls les champs
modifiables sont remplacés. Le `@Version` protège contre deux modifications concurrentes.

---

## S11 — Suppression d'article

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as ArticleController
    participant S as ArticleService
    participant AR as ArticleRepository
    participant CR as CommandeRepository
    participant FS as FichierService
    participant D as PostgreSQL
    participant FSys as Disque

    C->>Ctl: DELETE /articles/{id}
    Ctl->>Ctl: @PreAuthorize(ARTICLE_DELETE)
    Ctl->>S: supprimer(id)
    S->>AR: findByIdAvecImage(id)
    alt article absent
        S-->>Ctl: 404
    end
    S->>CR: existsByLignesArticleId(id)
    alt article utilisé dans une commande
        S-->>Ctl: BusinessException
        Ctl-->>C: 400 REGLE_METIER_NON_RESPECTEE
    end
    S->>AR: delete(article)
    S->>FS: supprimerApresCommit(image)
    S-->>Ctl: fin de transaction
    Note over S,D: COMMIT
    FS->>D: DELETE fichiers (après commit)
    FS->>FSys: suppression physique (après commit)
    Ctl-->>C: 204
```

**Interprétation** : l'ordre est important. Le fichier physique n'est supprimé qu'après le commit
SQL, via `TransactionSynchronization.afterCommit`. Si la transaction est annulée, l'image reste sur
le disque et les métadonnées aussi : pas de perte silencieuse.

---

## S12 — Upload ou remplacement de l'image d'un article

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as ArticleController
    participant S as ArticleService
    participant FS as FichierService
    participant AR as ArticleRepository
    participant D as PostgreSQL
    participant FSys as Disque

    C->>Ctl: POST /articles/{id}/image (multipart)
    Ctl->>Ctl: @PreAuthorize(ARTICLE_UPDATE)
    Ctl->>S: definirImage(id, fichier)
    S->>AR: findByIdAvecImage(id)
    alt article absent
        S-->>Ctl: 404
    end
    S->>FS: enregistrerEntite(fichier)
    FS->>FS: magic bytes + taille + nom nettoyé
    FS->>FSys: écriture <UUID>.<ext>
    FS->>D: INSERT fichiers
    S->>S: article.image = nouveau
    S->>AR: saveAndFlush(article)
    alt ancienne image présente
        S->>FS: supprimerApresCommit(ancienne)
    end
    S-->>Ctl: ArticleResponse
    Ctl-->>C: 200 + image
    Note over S,D: COMMIT puis suppression de l'ancienne image
```

**Interprétation** : le remplacement est atomique du point de vue de l'article : il pointe sur la
nouvelle image dès le commit. L'ancienne image n'est supprimée qu'après commit, ce qui évite de la
perdre si l'opération échoue.

---

## S13 — CRUD client

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as ClientController
    participant S as ClientService
    participant R as ClientRepository
    participant CR as CommandeRepository
    participant M as ClientMapper
    participant D as PostgreSQL

    alt Création
        C->>Ctl: POST /clients
        Ctl->>S: creer(requete)
        S->>R: existsByEmailIgnoreCase(email)
        alt email déjà pris
            S-->>Ctl: 409 RESSOURCE_EN_DOUBLE
        end
        S->>M: toEntity(requete)
        S->>R: saveAndFlush(client)
        R->>D: INSERT clients
        Ctl-->>C: 201 + Location
    else Modification
        C->>Ctl: PUT /clients/{id}
        Ctl->>S: modifier(id, requete)
        S->>R: findById(id)
        alt email d'un autre client
            S-->>Ctl: 409
        end
        S->>M: appliquer(client, requete)
        S->>R: saveAndFlush(client)
        R->>D: UPDATE clients
        Ctl-->>C: 200
    else Suppression
        C->>Ctl: DELETE /clients/{id}
        Ctl->>S: supprimer(id)
        S->>R: findById(id)
        S->>CR: existsByClientId(id)
        alt client avec commandes
            S-->>Ctl: 400 REGLE_METIER_NON_RESPECTEE
        end
        S->>R: delete(client)
        R->>D: DELETE clients
        Ctl-->>C: 204
    end
```

**Interprétation** : l'email est l'identifiant fonctionnel du client ; il est normalisé et unique.
La suppression est bloquée dès qu'une commande référence le client, pour préserver l'historique.

---

## S14 — Création de commande

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as CommandeController
    participant S as CommandeService
    participant CR as ClientRepository
    participant AR as ArticleRepository
    participant Co as Commande
    participant R as CommandeRepository
    participant D as PostgreSQL

    C->>Ctl: POST /commandes {clientId, lignes}
    Ctl->>Ctl: @Valid CommandeRequest
    Ctl->>S: creer(requete)
    S->>CR: findById(clientId)
    alt client absent
        S-->>Ctl: 404
    end
    loop chaque ligne
        S->>AR: findById(articleId)
        alt article absent
            S-->>Ctl: 404
        end
        S->>S: doublon ? stock suffisant ?
        alt stock insuffisant
            S-->>Ctl: 400 (demandé / disponible)
        end
        S->>S: article.stock -= quantite
        S->>Co: ajouterLigne(article, quantite, prix courant)
    end
    S->>Co: recalculerMontantTotal()
    S->>R: saveAndFlush(commande)
    R->>D: INSERT commandes + ligne_commandes + UPDATE article.stock
    S->>S: reference = CMD-AAAA-NNNNNN
    S->>R: saveAndFlush(commande)
    S-->>Ctl: CommandeResponse
    Ctl-->>C: 201 + Location
```

**Interprétation** : le prix unitaire est copié au moment de la commande ; une hausse ultérieure du
catalogue ne réécrit pas l'historique. Le stock est décrémenté dans la même transaction que
l'insertion, ce qui garantit la cohérence.

---

## S15 — Modification d'une commande en attente

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as CommandeController
    participant S as CommandeService
    participant R as CommandeRepository
    participant AR as ArticleRepository
    participant D as PostgreSQL

    C->>Ctl: PUT /commandes/{id}
    Ctl->>S: modifier(id, requete)
    S->>R: findDetailleeParId(id)
    alt commande absente
        S-->>Ctl: 404
    end
    alt statut != EN_ATTENTE
        S-->>Ctl: 400 REGLE_METIER_NON_RESPECTEE
    end
    loop anciennes lignes
        S->>AR: restaurer le stock
    end
    S->>S: reconstruire les lignes (mêmes contrôles qu'à la création)
    S->>S: recalculerMontantTotal()
    S->>R: saveAndFlush(commande)
    R->>D: UPDATE commandes + lignes + stocks
    S-->>Ctl: CommandeResponse
    Ctl-->>C: 200
```

**Interprétation** : la modification est une reconstruction complète des lignes. Le stock des
anciennes lignes est d'abord restauré, puis les nouvelles lignes sont validées et décrémentées. La
référence de la commande ne change jamais.

---

## S16 — Changement de statut

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as CommandeController
    participant S as CommandeService
    participant R as CommandeRepository
    participant AR as ArticleRepository
    participant D as PostgreSQL

    C->>Ctl: PATCH /commandes/{id}/statut {statut}
    Ctl->>S: changerStatut(id, statut)
    S->>R: findDetailleeParId(id)
    alt commande absente
        S-->>Ctl: 404
    end
    alt statut identique
        S-->>Ctl: 400
    end
    S->>S: transition autorisée ?
    alt transition interdite
        S-->>Ctl: 400 REGLE_METIER_NON_RESPECTEE
    end
    alt nouveau statut = ANNULEE
        loop chaque ligne
            S->>AR: article.stock += quantite
        end
    end
    S->>R: saveAndFlush(commande)
    R->>D: UPDATE commandes (+ stocks si annulation)
    S-->>Ctl: CommandeResponse
    Ctl-->>C: 200
```

**Interprétation** : la machine à états est la seule autorité sur les transitions. L'annulation est
la seule transition qui modifie le stock ; les autres ne touchent qu'au statut.

---

## S17 — Suppression de commande

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as CommandeController
    participant S as CommandeService
    participant R as CommandeRepository
    participant AR as ArticleRepository
    participant D as PostgreSQL

    C->>Ctl: DELETE /commandes/{id}
    Ctl->>S: supprimer(id)
    S->>R: findDetailleeParId(id)
    alt commande absente
        S-->>Ctl: 404
    end
    alt statut = EN_ATTENTE
        loop chaque ligne
            S->>AR: restaurer le stock
        end
    else statut != ANNULEE
        S-->>Ctl: 400 (suppression interdite)
    end
    S->>R: delete(commande)
    R->>D: DELETE ligne_commandes puis commandes
    S-->>Ctl: fin
    Ctl-->>C: 204
```

**Interprétation** : une commande `ANNULEE` a déjà restauré son stock ; on peut la supprimer sans
double restauration. Une commande `EN_ATTENTE` restaure son stock avant suppression. Les autres
statuts sont protégés pour ne pas perdre l'historique d'engagement.

---

## S18 — Upload de fichier

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as FichierController
    participant S as FichierService
    participant FS as Disque
    participant R as FichierRepository
    participant D as PostgreSQL

    C->>Ctl: POST /fichiers (multipart, partie fichier)
    Ctl->>Ctl: @PreAuthorize(FICHIER_UPLOAD)
    Ctl->>S: enregistrerEntite(fichier)
    S->>S: vide ? taille > 5 Mo ?
    alt invalide
        S-->>Ctl: InvalidFileException
        Ctl-->>C: 400 REGLE_METIER_NON_RESPECTEE
    end
    S->>S: lire les octets
    S->>S: détecter le type (magic bytes)
    alt type inconnu ou non autorisé
        S-->>Ctl: InvalidFileException
        Ctl-->>C: 400
    end
    S->>S: nom nettoyé + UUID + extension
    S->>FS: écriture du fichier
    alt échec d'écriture
        S-->>Ctl: StorageException
        Ctl-->>C: 500 ERREUR_STOCKAGE
    end
    S->>S: SHA-256 + auteur
    S->>R: saveAndFlush(fichier)
    alt échec base
        R-->>S: exception
        S->>FS: suppression de compensation
        S-->>Ctl: exception
    end
    S-->>Ctl: FichierResponse
    Ctl-->>C: 201 + Location
```

**Interprétation** : le type déclaré et l'extension sont ignorés. Un fichier HTML renommé `.png`
est refusé. Le nom physique ne contient aucune donnée client, ce qui élimine la traversée de
chemin et l'écrasement.

---

## S19 — Affichage inline et téléchargement

```mermaid
sequenceDiagram
    autonumber
    actor C as Lecteur
    participant Ctl as FichierController
    participant S as FichierService
    participant R as FichierRepository
    participant FS as Disque
    participant U as ReponseFichierUtils

    alt Affichage
        C->>Ctl: GET /fichiers/{id}/contenu
        Ctl->>S: construireContenu(id)
    else Téléchargement
        C->>Ctl: GET /fichiers/{id}/telecharger
        Ctl->>S: construireContenu(id)
    end
    S->>R: findById(id)
    alt métadonnées absentes
        S-->>Ctl: 404
    end
    S->>FS: lecture du fichier physique
    alt fichier absent
        S-->>Ctl: StorageException
        Ctl-->>C: 500 ERREUR_STOCKAGE
    end
    S-->>Ctl: ContenuFichier (Resource + Fichier)
    Ctl->>U: construireReponse(contenu, pieceJointe)
    U-->>Ctl: ResponseEntity<Resource>
    Ctl-->>C: 200 + Content-Type + Content-Length + Content-Disposition + Cache-Control
```

**Interprétation** : le contenu est protégé par `FICHIER_READ` ; aucune URL publique anonyme. Le
nom de fichier est encodé UTF-8 (RFC 5987) et `Cache-Control: private, no-cache` évite la mise en
cache par un proxy partagé.

---

## S20 — Suppression de fichier

```mermaid
sequenceDiagram
    autonumber
    actor C as Gestionnaire
    participant Ctl as FichierController
    participant S as FichierService
    participant R as FichierRepository
    participant AR as ArticleRepository
    participant D as PostgreSQL
    participant FS as Disque

    C->>Ctl: DELETE /fichiers/{id}
    Ctl->>Ctl: @PreAuthorize(FICHIER_DELETE)
    Ctl->>S: supprimer(id)
    S->>R: findById(id)
    alt absent
        S-->>Ctl: 404
    end
    S->>AR: existsByImageId(id)
    alt utilisé comme image d'article
        S-->>Ctl: 400 REGLE_METIER_NON_RESPECTEE
    end
    S->>R: delete(fichier)
    S->>S: planifier la suppression physique après commit
    S-->>Ctl: fin
    Note over S,D: COMMIT
    S->>FS: suppression du fichier
    Ctl-->>C: 204
```

**Interprétation** : un fichier référencé comme image d'article est protégé. Il faut d'abord
détacher ou remplacer l'image. La suppression physique après commit évite les fichiers orphelins
en cas de rollback.

---

## S21 — Création d'utilisateur et effet immédiat d'un rôle

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant Ctl as UtilisateurController
    participant S as UtilisateurService
    participant U as UtilisateurRepository
    participant RT as RefreshTokenService
    participant J as JwtAuthenticationFilter
    participant D as PostgreSQL

    A->>Ctl: POST /utilisateurs (rôles LECTEUR)
    Ctl->>S: creer(requete)
    S->>U: existsByEmailIgnoreCase
    alt email pris
        S-->>Ctl: 409
    end
    S->>S: valider rôles + BCrypt
    S->>U: saveAndFlush(utilisateur)
    U->>D: INSERT utilisateurs + utilisateur_roles
    Ctl-->>A: 201 + Location

    Note over A,D: Le nouvel utilisateur se connecte et obtient un JWT LECTEUR
    A->>Ctl: PUT /utilisateurs/{id} (rôle GESTIONNAIRE)
    Ctl->>S: modifier(id, requete)
    S->>U: findByIdAvecDroits(id)
    S->>S: valider garde-fous + rôles
    S->>U: saveAndFlush(utilisateur)
    U->>D: UPDATE utilisateur_roles
    Ctl-->>A: 200

    Note over A,D: L'ancien JWT du nouvel utilisateur est rejoué
    A->>J: GET /articles avec l'ancien JWT
    J->>U: loadUserByUsername(email)
    U->>D: SELECT rôles + permissions à jour
    J->>J: nouvelles autorités GESTIONNAIRE
    J-->>A: 200 (création d'article autorisée)
```

**Interprétation** : aucun nouveau jeton n'est nécessaire. Le filtre recharge les droits à chaque
requête, donc la promotion est effective immédiatement. C'est un choix de sécurité fort, vérifié
par `UtilisateurIntegrationTest`.

---

## S22 — Réinitialisation, désactivation et suppression d'utilisateur

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant Ctl as UtilisateurController
    participant S as UtilisateurService
    participant U as UtilisateurRepository
    participant RT as RefreshTokenService
    participant D as PostgreSQL

    alt Réinitialisation du mot de passe
        A->>Ctl: PUT /utilisateurs/{id}/mot-de-passe
        Ctl->>S: reinitialiserMotDePasse(id, requete)
        S->>U: findByIdAvecDroits(id)
        S->>S: BCrypt(nouveau)
        S->>U: saveAndFlush
        S->>RT: revoquerTous(id)
        RT->>D: UPDATE refresh_tokens
        Ctl-->>A: 204
    else Désactivation
        A->>Ctl: PUT /utilisateurs/{id} {actif:false}
        Ctl->>S: modifier(id, requete)
        S->>S: garde-fous (soi-même, dernier admin)
        S->>U: saveAndFlush(actif=false)
        S->>RT: revoquerTous(id)
        RT->>D: UPDATE refresh_tokens
        Ctl-->>A: 200
    else Suppression
        A->>Ctl: DELETE /utilisateurs/{id}
        Ctl->>S: supprimer(id)
        S->>U: findByIdAvecDroits(id)
        S->>S: garde-fous (soi-même, dernier admin)
        S->>RT: revoquerTous(id)
        S->>U: delete(utilisateur)
        U->>D: DELETE utilisateurs (cascade refresh_tokens)
        Ctl-->>A: 204
    end
```

**Interprétation** : les trois opérations révoquent les sessions. Les garde-fous empêchent
l'auto-suppression, l'auto-désactivation, le retrait de son propre rôle `ADMIN` et la disparition
du dernier administrateur actif.

---

## S23 — Erreur de validation 400

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant D as DispatcherServlet
    participant V as Validation Jakarta
    participant E as GlobalExceptionHandler
    participant L as Logs

    C->>D: POST /api/v1/articles (JSON invalide)
    D->>V: @Valid ArticleRequest
    V-->>D: violations (libelle, prix, stock...)
    D->>E: MethodArgumentNotValidException
    E->>E: regrouper les erreurs par champ
    E->>L: log DEBUG + requestId
    E-->>C: 400 application/problem+json
    Note over C,E: {type, title, status, detail, instance, code, timestamp, requestId, erreurs}
```

**Interprétation** : le corps de la requête n'atteint jamais le service. La carte `erreurs` permet
au front d'afficher les messages par champ. Le `requestId` permet de retrouver la requête dans les
logs, même si le détail renvoyé est générique.

---

## S24 — 401 et 403 de la chaîne de sécurité

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant J as JwtAuthenticationFilter
    participant S as SecurityFilterChain
    participant EP as RestAuthenticationEntryPoint
    participant AD as RestAccessDeniedHandler
    participant W as SecurityErrorWriter
    participant Ctl as Contrôleur

    alt Aucun jeton ou jeton invalide
        C->>J: GET /api/v1/articles (sans Authorization)
        J->>J: pas de contexte d'authentification
        J->>S: poursuit
        S->>EP: accès refusé (non authentifié)
        EP->>W: écrire 401
        W-->>C: 401 NON_AUTHENTIFIE (ProblemDetail)
    else Permission insuffisante (filtre)
        C->>J: GET /api/v1/utilisateurs (JWT LECTEUR)
        J->>S: authentifié, autorités LECTEUR
        S->>AD: accès refusé (règle d'URL)
        AD->>W: écrire 403
        W-->>C: 403 ACCES_REFUSE (ProblemDetail)
    else Permission insuffisante (@PreAuthorize)
        C->>J: POST /api/v1/articles (JWT LECTEUR)
        J->>Ctl: authentifié
        Ctl->>Ctl: @PreAuthorize(ARTICLE_CREATE) échoue
        Ctl-->>C: 403 ACCES_REFUSE (GlobalExceptionHandler)
    end
```

**Interprétation** : les trois chemins produisent le **même format** JSON et le même code
`ACCES_REFUSE` ou `NON_AUTHENTIFIE`. Le client n'a pas à distinguer un refus de filtre d'un refus
de méthode.

---

## S25 — 405, 415, 413, 409 et 500

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant D as DispatcherServlet
    participant E as GlobalExceptionHandler
    participant DB as PostgreSQL
    participant FS as Disque

    alt Méthode non supportée
        C->>D: PATCH /api/v1/articles/1
        D->>E: HttpRequestMethodNotSupportedException
        E->>E: pose l'en-tête Allow
        E-->>C: 405 METHODE_NON_SUPPORTEE + Allow
    else Type de média non supporté
        C->>D: POST /articles (Content-Type: application/xml)
        D->>E: HttpMediaTypeNotSupportedException
        E-->>C: 415 TYPE_MEDIA_NON_SUPPORTE
    else Fichier trop volumineux
        C->>D: POST /fichiers (> 5 Mo)
        D->>E: MaxUploadSizeExceededException
        E-->>C: 413 FICHIER_TROP_VOLUMINEUX
    else Conflit d'intégrité
        C->>DB: INSERT email en double
        DB-->>E: DataIntegrityViolationException
        E->>E: log WARN sans SQL
        E-->>C: 409 CONFLIT_DONNEES
    else Erreur inattendue
        C->>D: requête valide
        D->>E: Exception
        E->>E: log ERROR + pile + requestId
        E-->>C: 500 ERREUR_INTERNE (message générique)
    end
```

**Interprétation** : chaque famille d'erreur a un handler dédié, mais un format unique. Les
messages techniques (SQL, chemin disque, pile) restent dans les logs serveur, jamais dans la
réponse.

---

## S26 — Démarrage : Flyway, validation Hibernate, seed

```mermaid
sequenceDiagram
    autonumber
    participant M as main()
    participant Sp as Spring Boot
    participant F as Flyway
    participant H as Hibernate
    participant S as DataSeeder
    participant SV as Services métier
    participant D as PostgreSQL

    M->>Sp: SpringApplication.run()
    Sp->>F: migration
    F->>D: SELECT flyway_schema_history
    alt base vierge
        F->>D: exécute V1__schema_initial.sql
    else base existante sans historique
        F->>D: baseline version 0 puis V1
    else déjà migrée
        F->>F: valide les checksums
    end
    Sp->>H: création de l'EntityManagerFactory
    H->>D: validation du schéma (ddl-auto=validate)
    alt écart de schéma
        H-->>Sp: SchemaManagementException (démarrage interrompu)
    end
    Sp->>S: CommandLineRunner.run()
    S->>D: permissions, rôles, comptes (création si absents)
    S->>SV: articles, clients, commandes de démonstration
    SV->>D: INSERT + règles métier (stock, prix, références)
    S-->>Sp: seed terminé (idempotent)
    Sp-->>M: application prête sur le port 8080
```

**Interprétation** : l'ordre est non négociable : Flyway migre, Hibernate valide, le seed enrichit.
Un écart de schéma empêche le démarrage, ce qui vaut mieux qu'une application qui tourne avec un
modèle incohérent. Le seed est conditionnel (`app.seed.enabled`) et idempotent.

---

## 11. Synthèse des interactions

| Type de scénario | Diagrammes | Point commun |
|---|---|---|
| Authentification | S01, S03, S04, S05, S06, S07 | Le refresh token est toujours haché et révocable |
| Requête protégée | S02, S21, S24 | Les droits sont rechargés en base à chaque requête |
| CRUD | S08 à S17 | Contrôleur → service transactionnel → repository → mapper |
| Fichiers | S12, S18, S19, S20 | Type réel, UUID, compensation, suppression après commit |
| Erreurs | S23, S24, S25 | Format RFC 9457 unique, `requestId` corrélé |
| Système | S26 | Flyway → validation → seed |

Les variantes de succès et d'échec sont volontairement représentées dans le même diagramme lorsque
le chemin diffère seulement par une décision (`alt`), afin de garder une vue d'ensemble.
