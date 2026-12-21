# Gestion normalisée des erreurs (RFC 9457) et traçabilité

> Toutes les erreurs de l'API — métier, validation, protocole HTTP, sécurité ou technique —
> partagent un **format JSON unique** dérivé de `ProblemDetail` (RFC 9457), avec un code
> fonctionnel stable, un horodatage et un identifiant de requête corrélable dans les journaux.
> Dernière mise à jour : 20 décembre 2026.

---

## 1. Format de réponse

Type de contenu : `application/problem+json` (suffixe `+json`).

```json
{
  "type": "about:blank",
  "title": "Ressource introuvable",
  "status": 404,
  "detail": "Article introuvable : 99999999",
  "instance": "/api/v1/articles/99999999",
  "code": "RESSOURCE_INTROUVABLE",
  "timestamp": "2026-12-20T15:42:10.123456Z",
  "requestId": "trace-test-0001"
}
```

| Champ | Origine | Rôle |
|---|---|---|
| `type` | `about:blank` (toujours présent) | URI de type de problème (RFC 9457) |
| `title` | titre court lisible | Résumé du type d'erreur |
| `status` | code HTTP | 400, 401, 403, 404, 405, 409, 413, 415, 500 |
| `detail` | message destiné à l'utilisateur | Explication précise, **sans fuite technique** |
| `instance` | `requete.getRequestURI()` | Chemin appelé |
| `code` | **code fonctionnel stable** | À utiliser par les clients (programmation par code, pas par texte) |
| `timestamp` | `Instant.now()` | Horodatage serveur (UTC, ISO-8601) |
| `requestId` | MDC `traceId` issu de `RequestIdFilter` | Corrélation avec les logs et l'en-tête `X-Request-Id` |
| `erreurs` | **uniquement** pour les erreurs de validation | Objet `champ → message` (plusieurs contraintes concaténées par ` ; `) |

### Deux corrections importantes (Spring 7 / Jackson 3)

1. **Champ `type` omis** : dans Spring 7, `ProblemDetail.getType()` vaut `null` par défaut et
   Jackson 3 omet les propriétés nulles. Le gestionnaire pose donc explicitement
   `probleme.setType(URI.create("about:blank"))` pour que `type` soit toujours présent, à
   l'identique de `SecurityErrorWriter`.
2. **En-tête `Allow` sur 405** : un `@ExceptionHandler` court-circuite le
   `DefaultHandlerExceptionResolver` qui ajoutait `Allow`. Le handler
   `gererMethodeNonSupporte` reçoit désormais `HttpServletResponse` et pose
   `Allow: <méthodes>` (RFC 9110) en plus de la propriété JSON `methodesAutorisees`.

---

## 2. Catalogue des codes fonctionnels

### 2.1 Erreurs métier et fonctionnelles (gérées par `GlobalExceptionHandler`)

| Exception | HTTP | `code` | `title` | `erreurs` | Exemple de déclencheur |
|---|---:|---|---|---|---|
| `ResourceNotFoundException` | 404 | `RESSOURCE_INTROUVABLE` | Ressource introuvable | non | Article/client/commande/fichier/utilisateur/rôle inexistant ; image absente |
| `DuplicateResourceException` | 409 | `RESSOURCE_EN_DOUBLE` | Ressource en double | non | Email client déjà utilisé ; email utilisateur déjà pris (casse ignorée) |
| `InvalidSortException` | 400 | `TRI_INVALIDE` | Paramètre de tri invalide | non | `sort=inconnu,asc`, direction invalide, format à plus de 2 parties |
| `BusinessException` | 400 | `REGLE_METIER_NON_RESPECTEE` | Règle métier non respectée | non | Stock insuffisant, transition interdite, suppression d'un article commandé, fichier utilisé comme image, mot de passe inchangé, auto-suppression de l'admin… |
| `InvalidFileException` (hérite de `BusinessException`) | 400 | `REGLE_METIER_NON_RESPECTEE` | Règle métier non respectée | non | Fichier vide, > 5 Mo côté service, type non reconnu/non autorisé |
| `AuthenticationFailedException` | 401 | `AUTHENTIFICATION_ECHOUEE` | Échec de l'authentification | non | Mauvais identifiants, compte désactivé, refresh token invalide/expiré/réutilisé |
| `AccessDeniedException` | 403 | `ACCES_REFUSE` | Accès refusé | non | `@PreAuthorize` non satisfait (ex. `LECTEUR` qui crée un article) |

### 2.2 Erreurs de validation et de requête (400 / 413)

| Exception | HTTP | `code` | Cas |
|---|---:|---|---|
| `MethodArgumentNotValidException` | 400 | `VALIDATION_ECHOUEE` | `@Valid` sur un `@RequestBody` (erreurs par champ + `_global`) |
| `BindException` | 400 | `VALIDATION_ECHOUEE` | Liaison d'un objet filtre (`@ModelAttribute`) incorrecte |
| `ConstraintViolationException` | 400 | `VALIDATION_ECHOUEE` | Contraintes sur des paramètres simples |
| `HandlerMethodValidationException` | 400 | `VALIDATION_ECHOUEE` | Validation intégrée des paramètres de contrôleur (Spring 6.1+/7) |
| `MethodArgumentTypeMismatchException` | 400 | `PARAMETRE_INVALIDE` | `GET /api/v1/articles/abc` (id non numérique) |
| `MissingServletRequestParameterException` | 400 | `PARAMETRE_MANQUANT` | Paramètre de requête obligatoire absent |
| `MissingServletRequestPartException` | 400 | `PARTIE_MANQUANTE` | Partie multipart `fichier` absente |
| `HttpMessageNotReadableException` | 400 | `CORPS_REQUETE_INVALIDE` | JSON mal formé, corps absent, type de valeur incorrect, énumération inconnue |
| `MaxUploadSizeExceededException` | 413 | `FICHIER_TROP_VOLUMINEUX` | Fichier dépassant la limite multipart (rejet du conteneur) |
| `MultipartException` | 400 | `MULTIPART_INVALIDE` | Requête multipart mal formée (frontière absente, flux interrompu) |

### 2.3 Erreurs de protocole HTTP

| Exception | HTTP | `code` | Cas |
|---|---:|---|---|
| `HttpRequestMethodNotSupportedException` | 405 | `METHODE_NON_SUPPORTEE` | `PATCH /api/v1/articles/1`. En-tête `Allow` + propriété `methodesAutorisees` |
| `HttpMediaTypeNotSupportedException` | 415 | `TYPE_MEDIA_NON_SUPPORTE` | Corps XML envoyé à un endpoint JSON |
| `NoResourceFoundException` | 404 | `RESSOURCE_INTROUVABLE` | Chemin inconnu (`/api/v1/chemin-inexistant`) ou ressource statique absente |

### 2.4 Conflits et erreurs techniques

| Exception | HTTP | `code` | Notes |
|---|---:|---|---|
| `DataIntegrityViolationException` | 409 | `CONFLIT_DONNEES` | Filet de sécurité base de données (contrainte unique, FK…). Message interne **non divulgué**, journalisé en `WARN`. |
| `OptimisticLockingFailureException` | 409 | `CONFLIT_CONCURRENCE` | Deux transactions modifient la même ligne (`@Version`). Detail invite à recharger les données. |
| `StorageException` | 500 | `ERREUR_STOCKAGE` | Fichier physique absent, écriture impossible, etc. Chemin interne **non divulgué**. |
| `Exception` (fourre-tout) | 500 | `ERREUR_INTERNE` | Message générique + invitation à communiquer l'identifiant de requête. Stack trace journalisée avec `requestId`. |

### 2.5 Erreurs de sécurité (émises par les filtres, avant le contrôleur)

Les rejets de la chaîne Spring Security ne passent pas par `@RestControllerAdvice` : ils sont
écrits par `SecurityErrorWriter` avec le **même format** :

| Situation | Handler | HTTP | `code` | `title` |
|---|---|---:|---|---|
| Requête sans JWT valide sur un endpoint protégé | `RestAuthenticationEntryPoint` | 401 | `NON_AUTHENTIFIE` | Authentification requise |
| Jeton valide mais compte désactivé / supprimé | `JwtAuthenticationFilter` (contexte vidé) → `RestAuthenticationEntryPoint` | 401 | `NON_AUTHENTIFIE` | Authentification requise |
| Rôle/permission insuffisant intercepté par le filtre | `RestAccessDeniedHandler` | 403 | `ACCES_REFUSE` | Accès refusé |
| Origine CORS non autorisée | Spring CORS | 403 | (corps vide) | — |

Détail du flux 401/403 : [`securite.md`](securite.md).

---

## 3. En-tête `X-Request-Id` et MDC

`RequestIdFilter` (`@Order(Ordered.HIGHEST_PRECEDENCE)`, `OncePerRequestFilter`) s'exécute avant
tous les autres filtres :

1. Lit l'en-tête `X-Request-Id` de la requête.
2. S'il est absent ou ne respecte pas `^[A-Za-z0-9-]{8,64}$`, génère un UUID.
3. Place la valeur dans le MDC SLF4J sous la clé `traceId` (affichée `[traceId]` dans chaque
   ligne de log grâce à `logging.pattern.console`).
4. Renvoie la valeur dans l'en-tête `X-Request-Id` de **toutes** les réponses (succès, erreurs
   MVC, erreurs de sécurité 401/403).
5. Retire la clé du MDC dans un `finally` (pas de fuite entre requêtes sur un thread réutilisé).

La même valeur se retrouve dans `requestId` du corps `ProblemDetail` et dans le message des
logs 500 / 409 / 413. En CORS, `X-Request-Id` est autorisé en entrée et exposé en sortie
(`exposedHeaders`), au même titre que `Content-Disposition` et `Location`.

---

## 4. Absence de fuite technique

- `server.error.include-*` désactivé (pas de stacktrace, message, exception).
- `detail` des 500 est **fixe** (aucun message d'exception interne).
- Les exceptions inattendues sont journalisées en `ERROR` avec la pile complète et `requestId` ;
  le client ne reçoit que le code `ERREUR_INTERNE` et l'invitation à communiquer le `requestId`.
- `StorageException` : chemin disque jamais renvoyé (`detail` générique).
- `DataIntegrityViolationException` : message SQL jamais renvoyé.
- `HttpMessageNotReadableException` : cause détaillée en `DEBUG` seulement ; `detail` générique.
- Le test `ErreursIntegrationTest.structure_problemdetail_et_absence_de_fuite_technique` vérifie
  l'ensemble **exact** des champs (`type, title, status, detail, instance, code, timestamp,
  requestId`) et l'absence de `trace`, `exception`, `stackTrace`, `errors`, `message`, `path`, `error`.

---

## 5. Le cas particulier du 413 et du 400 sur la taille des fichiers

Deux barrières distinctes existent :

1. **Conteneur / multipart** : `spring.servlet.multipart.max-file-size=5MB` et
   `max-request-size=6MB`. Au-delà, Tomcat/Spring lève `MaxUploadSizeExceededException` →
   **413 `FICHIER_TROP_VOLUMINEUX`** (handler `gererFichierTropVolumineux`).
   En test `MockMvc`, la requête n'est pas analysée par le conteneur : ce handler est vérifié par
   appel direct dans `ErreursIntegrationTest.gestionnaires_directs_413_409_et_500_sans_fuite`.
2. **Service** : `FichierService.enregistrerEntite` vérifie aussi
   `fichier.getSize() > app.storage.taille-max` → `InvalidFileException` →
   **400 `REGLE_METIER_NON_RESPECTEE`** (« Le fichier dépasse la taille maximale autorisée de 5 Mo. »).
   C'est ce que voit `MockMvc` avec un fichier de 5 Mo + 1 octet
   (`FichierIntegrationTest.uploads_invalides_refuses`).

Dans la vraie chaîne HTTP, un fichier > 5 Mo est donc rejeté en 413 par le conteneur avant
d'atteindre le service ; la vérification du service reste un filet de sécurité (appels internes,
configuration différente).

---

## 6. Exemples de réponses

### Validation de corps (400)

```json
{
  "type": "about:blank",
  "title": "Données invalides",
  "status": 400,
  "detail": "Un ou plusieurs champs de la requête sont invalides.",
  "instance": "/api/v1/utilisateurs",
  "code": "VALIDATION_ECHOUEE",
  "timestamp": "2026-12-20T15:42:10Z",
  "requestId": "trace-test-0002",
  "erreurs": {
    "email": "L'adresse e-mail est invalide",
    "motDePasse": "Le mot de passe doit contenir entre 8 et 72 caractères ; Le mot de passe doit contenir au moins une minuscule, une majuscule et un chiffre"
  }
}
```

### Méthode non supportée (405)

En-tête HTTP : `Allow: GET, PUT, DELETE` (ordre fourni par Spring) — présence vérifiée par
`ArticleIntegrationTest` et `ErreursIntegrationTest`.

```json
{
  "type": "about:blank",
  "title": "Méthode HTTP non supportée",
  "status": 405,
  "detail": "La méthode HTTP PATCH n'est pas supportée pour cette ressource.",
  "instance": "/api/v1/articles/1",
  "code": "METHODE_NON_SUPPORTEE",
  "timestamp": "2026-12-20T15:42:10Z",
  "requestId": "trace-test-0003",
  "methodesAutorisees": ["GET", "PUT", "DELETE"]
}
```

### 401 sans jeton

```json
{
  "type": "about:blank",
  "title": "Authentification requise",
  "status": 401,
  "detail": "Authentification requise : fournissez un jeton JWT valide dans l'en-tête Authorization.",
  "instance": "/api/v1/articles",
  "code": "NON_AUTHENTIFIE",
  "timestamp": "2026-12-20T15:42:10Z",
  "requestId": "trace-test-0004"
}
```

---

## 7. Côté client : bonnes pratiques

- Brancher la logique sur `code` (stable), afficher `detail` à l'utilisateur, journaliser
  `requestId` pour le support.
- Pour les formulaires, exploiter la carte `erreurs` (clé = nom du champ DTO).
- Sur 401 `NON_AUTHENTIFIE`, tenter un `POST /api/v1/auth/rafraichir` une seule fois puis
  rejouer la requête ; en cas d'échec, rediriger vers la connexion.
- Sur 409 `CONFLIT_CONCURRENCE`, recharger la ressource avant de réessayer.
- Sur 429/503 (non émis actuellement), prévoir un retrait exponentiel.

---

## 8. Couverture par les tests

`ErreursIntegrationTest` (7 tests) couvre : 404 chemin inconnu (authentifié) et 401 (sans jeton),
405 + `Allow` + `methodesAutorisees`, 415, JSON invalide / type incorrect / énumération inconnue /
corps absent, identifiant non numérique, énumération de filtre invalide, date invalide, nombre
invalide, structure exacte du `ProblemDetail`, `X-Request-Id` généré / respecté / remplacé,
corrélation 401/403, et les handlers directs 413, 409 intégrité, 409 concurrence, 500 stockage,
500 inattendu. Voir [`tests-et-qualite.md`](tests-et-qualite.md).
