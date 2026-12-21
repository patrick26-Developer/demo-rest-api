# Gestion des fichiers et des images

> Pipeline complet d'upload, de validation, de stockage et de restitution des images, ainsi que
> la gestion de l'image principale d'un article. Dernière mise à jour : 20 décembre 2026.

---

## 1. Principes

| Principe | Mise en œuvre |
|---|---|
| **Le type réel prime** | Détection par signature binaire (*magic bytes*) : JPEG `FF D8 FF`, PNG `89 50 4E 47 0D 0A 1A 0A`, GIF `GIF87a`/`GIF89a`, WEBP `RIFF....WEBP`. Le `Content-Type` déclaré et l'extension du nom sont **ignorés**. |
| **Aucun nom client sur le disque** | Nom physique `<UUID>.<ext>` ; le nom d'origine est seulement une métadonnée nettoyée. |
| **Anti-traversée de chemin** | `Path.resolve(...).normalize()` puis vérification `startsWith(repertoire)` ; tout nom hors répertoire lève `StorageException`. |
| **Taille limitée** | 5 Mo max (multipart + `app.storage.taille-max`). |
| **Intégrité** | Empreinte SHA-256 calculée à l'upload et stockée (`hash_sha256`). |
| **Métadonnées en base, contenu sur disque** | Table `fichiers` (nom original, nom stocké, MIME, taille, hash, auteur, audit) ; binaire dans `app.storage.repertoire`. |
| **Compensation** | Si l'écriture en base échoue après l'écriture disque, le fichier physique est supprimé. |
| **Suppression différée après commit** | Le fichier physique n'est supprimé qu'après validation de la transaction (`TransactionSynchronization.afterCommit`), pour ne pas perdre un fichier si la transaction est annulée. |
| **Accès protégé** | Lecture/téléchargement : `FICHIER_READ` ; upload : `FICHIER_UPLOAD` ; suppression : `FICHIER_DELETE`. Aucune URL publique anonyme. |

---

## 2. Pipeline d'upload

```text
POST /api/v1/fichiers (multipart/form-data, partie "fichier")
  │
  ├─ RequestIdFilter / JwtAuthenticationFilter / @PreAuthorize(FICHIER_UPLOAD)
  │
  ├─ FichierService.enregistrerEntite(MultipartFile)
  │    1. null ou vide                     → InvalidFileException (400)
  │    2. taille > 5 Mo                    → InvalidFileException (400) [le conteneur peut déjà avoir répondu 413]
  │    3. lecture des octets               → StorageException (500) si échec d'E/S
  │    4. détection du type réel           → null = InvalidFileException (400)
  │    5. type hors liste autorisée        → InvalidFileException (400)
  │    6. nom d'origine nettoyé            → chemin retiré, contrôles supprimés, 200 car. max
  │    7. nom physique = UUID + extension
  │    8. écriture disque                  → StorageException (500) si échec
  │    9. entité Fichier + SHA-256 + auteur (email ou "system")
  │   10. saveAndFlush                      → si erreur : suppression physique de compensation
  │
  └─ 201 Created + Location: /api/v1/fichiers/{id} + FichierResponse
```

### Détail du nettoyage du nom

- Suppression de tout ce qui précède le dernier `/` ou `\` (`..\..\evil.png` → `evil.png`,
  `/tmp/dossier/photo.png` → `photo.png`).
- Suppression des caractères de contrôle (`\p{Cntrl}`), `trim`.
- Nom vide → `fichier.<extension détectée>`.
- Troncature à 200 caractères (la colonne accepte 255).
- L'extension du nom stocké vient du **type détecté**, pas du nom fourni.

### Réponses d'erreur d'upload

| Situation | HTTP | `code` |
|---|---:|---|
| Partie `fichier` absente | 400 | `PARTIE_MANQUANTE` |
| Requête multipart mal formée | 400 | `MULTIPART_INVALIDE` |
| Fichier vide | 400 | `REGLE_METIER_NON_RESPECTEE` |
| Fichier > 5 Mo vu par le service | 400 | `REGLE_METIER_NON_RESPECTEE` |
| Fichier > 5 Mo rejeté par le conteneur | 413 | `FICHIER_TROP_VOLUMINEUX` |
| Signature non reconnue (HTML renommé `.png`) | 400 | `REGLE_METIER_NON_RESPECTEE` |
| Type détecté non autorisé | 400 | `REGLE_METIER_NON_RESPECTEE` |
| Échec disque / lecture | 500 | `ERREUR_STOCKAGE` |

---

## 3. Métadonnées et URL de restitution

`FichierResponse` :

```json
{
  "id": 42,
  "nomOriginal": "photo.png",
  "typeContenu": "image/png",
  "taille": 1024,
  "hashSha256": "3f2c…64 caractères hexadécimaux…",
  "uploadePar": "admin@degrace.dev",
  "urlContenu": "/api/v1/fichiers/42/contenu",
  "urlTelechargement": "/api/v1/fichiers/42/telecharger",
  "createdAt": "2026-12-20T15:42:10.123456Z"
}
```

- `typeContenu` est le type **détecté** (jamais celui déclaré).
- `uploadePar` vaut l'email de l'utilisateur authentifié, ou `system` hors contexte.
- `hashSha256` permet de vérifier l'intégrité ou de détecter un doublon de contenu côté client.

---

## 4. Affichage et téléchargement

`ReponseFichierUtils.construireReponse(contenu, pieceJointe)` construit la réponse :

| En-tête | Valeur |
|---|---|
| `Content-Type` | type MIME stocké (ex. `image/png`) |
| `Content-Length` | taille stockée (pas de mise en tampon) |
| `Content-Disposition` | `inline; filename="photo.png"` ou `attachment; filename="photo.png"`, nom encodé UTF-8 (RFC 5987) |
| `Cache-Control` | `no-cache, private` (contenu protégé, pas de cache partagé) |

| Endpoint | Disposition | Usage |
|---|---|---|
| `GET /api/v1/fichiers/{id}/contenu` | `inline` | Affichage dans une balise `<img>` ou un navigateur |
| `GET /api/v1/fichiers/{id}/telecharger` | `attachment` | Téléchargement avec le nom d'origine |
| `GET /api/v1/articles/{id}/image` | `inline` | Raccourci vers l'image principale de l'article |

Si les métadonnées existent mais que le fichier physique est absent, `construireContenu` journalise
l'incohérence et renvoie **500 `ERREUR_STOCKAGE`** (sans révéler le chemin).

Côté navigateur, `Content-Disposition` et `X-Request-Id` sont exposés par CORS pour être lisibles
par le front.

---

## 5. Liste, recherche, filtre et tri

`GET /api/v1/fichiers` (`FICHIER_READ`) :

- `recherche` : sous-chaîne du `nomOriginal`, insensible à la casse, `%`/`_` échappés.
- `typeContenu` : égalité sur le MIME, casse ignorée (`IMAGE/GIF` → `image/gif`).
- `sort` : `id`, `nomOriginal`, `typeContenu`, `taille`, `createdAt`, `updatedAt` ; défaut
  `createdAt,desc`.
- `page`/`size` : mêmes règles que les autres listes (0-based, 1 à 100).

---

## 6. Image principale d'un article

Un article possède au plus **une** image (`article.image_id UNIQUE` → `fichiers.id`,
`ON DELETE SET NULL`). L'image est un `Fichier` comme un autre, visible dans `/api/v1/fichiers`.

### Déposer ou remplacer (`POST /api/v1/articles/{id}/image`, permission `ARTICLE_UPDATE`)

1. Charge l'article avec son image (`findByIdAvecImage`) ou 404.
2. Enregistre le nouveau fichier (pipeline d'upload complet).
3. Associe la nouvelle image à l'article et `saveAndFlush`.
4. Si une ancienne image existait, la supprime (métadonnées + fichier physique après commit).
5. Renvoie 200 avec l'`ArticleResponse` mis à jour (champ `image`).

### Afficher (`GET /api/v1/articles/{id}/image`, `ARTICLE_READ`)

- Article introuvable → 404 `RESSOURCE_INTROUVABLE`.
- Article sans image → 404 « Aucune image n'est associée à l'article : {id} ».
- Sinon réponse `inline` avec les en-têtes de la section 4.

### Supprimer (`DELETE /api/v1/articles/{id}/image`, `ARTICLE_UPDATE`)

- Article sans image → 404.
- Sinon détache l'image, enregistre l'article, puis supprime le fichier (après commit). 204.

### Suppression de l'article

`DELETE /api/v1/articles/{id}` : si l'article a une image, elle est détachée puis supprimée avec
l'article (métadonnées + fichier physique). L'article ne peut pas être supprimé s'il est utilisé
dans une commande (400).

### Protection d'un fichier utilisé

`DELETE /api/v1/fichiers/{id}` refuse (400 `REGLE_METIER_NON_RESPECTEE`) un fichier référencé
comme image d'un article : « Impossible de supprimer ce fichier : il est utilisé comme image par
un article. » Il faut d'abord supprimer/remplacer l'image de l'article.

---

## 7. Stockage physique

| Profil | Répertoire | Remarque |
|---|---|---|
| `dev` | `./uploads` (`UPLOAD_DIR`) | Créé au démarrage (`@PostConstruct`), ignoré par Git |
| `prod` | `/var/lib/demo-rest-api/uploads` | Volume persistant à monter |
| `test` | `target/test-uploads` | Nettoyé par `mvn clean` |

- Le répertoire est créé automatiquement ; un échec de création empêche le démarrage
  (`StorageException`).
- Les fichiers sont nommés `<UUID>.<ext>` ; aucun sous-dossier par date (volumétrie pédagogique).
- En test, la suppression physique est planifiée `afterCommit` : comme la transaction de test est
  annulée, les fichiers déposés restent dans `target/test-uploads` (dossier ignoré par Git).
- Sauvegarde/restauration : sauvegarder **à la fois** la base et le répertoire d'uploads ; les
  métadonnées seules ne suffisent pas.

---

## 8. Sécurité

- Aucun accès anonyme au contenu : même l'affichage `inline` exige un JWT et `FICHIER_READ`.
- Le type réel est détecté côté serveur : un fichier HTML/JS renommé `.png` est refusé.
- Le nom physique ne contient jamais d'entrée utilisateur → pas de traversée de chemin ni
  d'écrasement de fichier existant.
- `Content-Disposition` avec un nom nettoyé et encodé évite l'injection d'en-tête.
- `Cache-Control: private, no-cache` évite la mise en cache par des proxys partagés.
- La taille est limitée à deux niveaux (conteneur 413, service 400).
- Les erreurs de stockage ne divulguent jamais de chemin serveur.

---

## 9. Couverture par les tests (`FichierIntegrationTest`, 7 tests)

1. Upload PNG : 201 + `Location`, métadonnées complètes (nom, type réel, taille, SHA-256, auteur,
   URL), relecture par un `LECTEUR`, affichage `inline` (type, longueur, disposition, cache),
   téléchargement `attachment`, 404 pour métadonnées/contenu/téléchargement d'un id inconnu.
2. Nettoyage du nom (`..\..\evil.png`, `/tmp/dossier/photo.png`) et type déclaré ignoré
   (GIF déclaré JPEG → `image/gif`).
3. Liste/recherche insensible à la casse, filtre MIME (casse ignorée), tri par taille décroissante,
   recherche sans résultat, `%` échappé (pas de joker).
4. Image d'article : upload, lecture inline, remplacement (ancienne image supprimée), suppression,
   fichier protégé non supprimable, double suppression → 404.
5. Suppression d'un article → son image (métadonnées et contenu) disparaît.
6. Permissions : 401 sans jeton, 403 `LECTEUR` en upload et suppression, upload/suppression
   autorisés pour `GESTIONNAIRE`, 404 après suppression.
7. Uploads invalides : faux PNG (HTML), fichier vide, 5 Mo + 1 octet (400 service), partie
   manquante (`PARTIE_MANQUANTE`).

Le 413 du conteneur est vérifié par appel direct du handler dans `ErreursIntegrationTest`.
