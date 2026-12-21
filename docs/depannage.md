# Dépannage

> Symptômes fréquents, causes probables et solutions. Ce document couvre le démarrage, PostgreSQL,
> Maven, la sécurité, les fichiers, les tests et l'outillage. Dernière mise à jour : 20 décembre 2026.

---

## 1. L'application ne démarre pas

### 1.1 `Could not resolve placeholder 'DB_URL'` / `DB_PASSWORD` / `JWT_SECRET`

**Cause** : `.env` absent, mal nommé ou incomplet, et variables d'environnement non définies.

**Solution** :

```powershell
# Vérifier la présence et les clés (sans afficher les valeurs)
Get-Content .env | ForEach-Object { ($_ -split '=')[0] }
```

Le fichier doit contenir `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, à la racine du projet
(à côté de `pom.xml`). `spring.config.import=optional:file:.env[.properties]` ne fait pas échouer
le démarrage si le fichier manque, mais les placeholders non résolus, eux, échouent.

### 1.2 `JWT_SECRET doit être une chaîne encodée en Base64 valide` ou « trop court »

**Cause** : clé non Base64 ou moins de 256 bits.

**Solution** :

```powershell
openssl rand -base64 64
```

Copier la valeur dans `JWT_SECRET` (une seule ligne, sans guillemets). 64 octets donnent HS512.

### 1.3 `Connection refused` / `FATAL: password authentication failed`

**Cause** : PostgreSQL arrêté, mauvais port, mauvais identifiants ou base inexistante.

**Solution** :

```powershell
Get-Service postgresql*
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "SELECT version();"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "\l"
```

Créer les bases si besoin :

```sql
CREATE DATABASE demo_rest_api;
CREATE DATABASE demo_rest_api_test;
```

### 1.4 `Schema-validation: missing table/column`

**Cause** : le schéma ne correspond pas aux entités (migration incomplète ou entité modifiée sans
migration).

**Solution** :

1. Lire le message exact (table/colonne/type attendu).
2. Comparer avec `src/main/resources/db/migration/V1__schema_initial.sql`.
3. Créer une migration `V2__*.sql` (ne jamais modifier `V1` déjà appliquée).
4. Redémarrer et vérifier `flyway_schema_history`.

### 1.5 `Validate failed: Migrations have failed validation` (checksum)

**Cause** : un fichier de migration déjà appliqué a été modifié.

**Solution** :

- **Ne jamais éditer une migration appliquée.** Restaurer le contenu d'origine (Git) ou créer une
  nouvelle migration corrective.
- En développement uniquement, si la base peut être recréée : `DROP DATABASE` puis recréation.
- Ne pas utiliser `flyway repair` à l'aveugle en production.

### 1.6 `Port 8080 was already in use`

**Solution** :

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object OwningProcess
Get-Process -Id <pid>
Stop-Process -Id <pid>        # ou changer SERVER_PORT
```

Ou démarrer sur un autre port : `$env:SERVER_PORT=8081; .\mvnw.cmd spring-boot:run`.

### 1.7 `Unsupported class file major version` / `invalid target release: 25`

**Cause** : JDK trop ancien ou `JAVA_HOME` incorrect.

**Solution** :

```powershell
java -version
echo $env:JAVA_HOME
```

Utiliser un JDK 25 ou supérieur (validé sur 26.0.1). Dans IntelliJ : *Project Structure → SDK* et
*Settings → Build Tools → Maven → Runner → JRE*.

### 1.8 Lombok : `cannot find symbol` sur les getters/setters

**Cause** : processeur d'annotations désactivé (IDE) ou configuration Maven absente.

**Solution** :

- Le `pom.xml` déclare déjà `annotationProcessorPaths` pour `compile` et `test-compile`.
- IntelliJ : activer *Annotation Processors → Enable annotation processing*.
- Recharger le projet Maven après modification du `pom.xml`.

---

## 2. Problèmes de sécurité (401 / 403)

| Symptôme | Cause probable | Solution |
|---|---|---|
| 401 `NON_AUTHENTIFIE` avec un jeton | Jeton expiré (15 min), signature altérée, mauvais `iss`, compte désactivé/supprimé | Reconnecter ou rafraîchir ; vérifier l'horloge système ; vérifier `actif` en base |
| 401 sans jeton sur un endpoint protégé | Comportement normal | Ajouter `Authorization: Bearer <jeton>` |
| 403 `ACCES_REFUSE` | Permission manquante pour le rôle | Vérifier `PermissionCode`, `RoleName`, le seed et `@PreAuthorize` |
| 403 sur `OPTIONS` | Origine CORS non autorisée | Ajouter l'origine à `CORS_ALLOWED_ORIGINS` / `app.cors.allowed-origins` |
| Jeton encore accepté après changement de rôle | Comportement **voulu** : les droits sont rechargés en base à chaque requête | Rien à corriger ; le nouveau rôle s'applique immédiatement |
| Jeton accepté après déconnexion | Le jeton d'accès reste valide jusqu'à expiration (stateless) | Comportement assumé ; le refresh est révoqué |
| `401` illisible dans PowerShell | `Invoke-WebRequest` renvoie un flux vide sur erreur | Utiliser `HttpClient` ou `curl.exe -i` |

### Vérifier les droits d'un compte

```sql
SELECT u.email, r.nom AS role, p.code AS permission
FROM utilisateurs u
JOIN utilisateur_roles ur ON ur.utilisateur_id = u.id
JOIN roles r ON r.id = ur.role_id
JOIN role_permissions rp ON rp.role_id = r.id
JOIN permissions p ON p.id = rp.permission_id
WHERE u.email = 'admin@degrace.dev'
ORDER BY p.code;
```

### Régénérer les jetons

- Se déconnecter puis se reconnecter.
- En cas de doute sur `JWT_SECRET` : changer la clé (tous les jetons d'accès deviennent invalides)
  et supprimer/révoquer les refresh tokens.

---

## 3. Problèmes d'API et de validation

| Réponse | Cause | Piste |
|---|---|---|
| 400 `VALIDATION_ECHOUEE` | Champ obligatoire absent, format invalide, énumération inconnue | Lire `erreurs` (champ → message) |
| 400 `CORPS_REQUETE_INVALIDE` | JSON mal formé, type incorrect, corps absent | Vérifier le JSON et `Content-Type: application/json` |
| 400 `PARAMETRE_INVALIDE` | `GET /articles/abc` | Utiliser un identifiant numérique |
| 400 `TRI_INVALIDE` | Champ hors liste blanche ou direction invalide | Voir `api-endpoints.md` pour les champs autorisés |
| 400 `REGLE_METIER_NON_RESPECTEE` | Stock insuffisant, transition interdite, suppression protégée… | Lire `detail` |
| 404 `RESSOURCE_INTROUVABLE` | Id inexistant ou chemin inconnu | Vérifier l'URL et l'id |
| 405 `METHODE_NON_SUPPORTEE` | Verbe HTTP incorrect | Lire `Allow` |
| 409 `RESSOURCE_EN_DOUBLE` | Email client/utilisateur déjà utilisé | Utiliser une autre valeur |
| 409 `CONFLIT_CONCURRENCE` | Deux mises à jour simultanées (`@Version`) | Recharger puis réessayer |
| 413 `FICHIER_TROP_VOLUMINEUX` | Fichier > 5 Mo (conteneur) | Réduire le fichier ou augmenter la limite |
| 415 `TYPE_MEDIA_NON_SUPPORTE` | Corps XML ou texte sur un endpoint JSON | Envoyer `application/json` |
| 500 `ERREUR_INTERNE` | Exception inattendue | Chercher `requestId` dans les logs |

**Réflexe** : conserver le `requestId` de la réponse et le rechercher dans les logs
(`Select-String <requestId> target\...log`).

---

## 4. Problèmes de fichiers et d'images

| Symptôme | Cause | Solution |
|---|---|---|
| 400 « type non reconnu » | Le contenu n'est pas un vrai JPEG/PNG/GIF/WEBP | Vérifier les *magic bytes*, pas l'extension |
| 400 « fichier vide » | Partie multipart vide | Envoyer un fichier non vide |
| 400 `PARTIE_MANQUANTE` | Nom de partie différent de `fichier` | Utiliser exactement `fichier` |
| 400 `MULTIPART_INVALIDE` | Frontière absente, flux interrompu | Reconstruire la requête multipart |
| 413 | Fichier > 5 Mo | Réduire ou augmenter `UPLOAD_MAX_FILE_SIZE` |
| 404 sur `/contenu` | Métadonnées absentes ou id inconnu | Vérifier l'id |
| 500 `ERREUR_STOCKAGE` | Métadonnées présentes, fichier physique absent | Restaurer le répertoire d'uploads ou supprimer la métadonnée |
| Image invisible dans le navigateur | `inline` mais JWT requis | Appeler avec `Authorization`, ou passer par un proxy front |
| Fichier impossible à supprimer | Utilisé comme image d'article | Détacher l'image de l'article d'abord |

**Sauvegarde** : toujours sauvegarder **la base et le répertoire d'uploads ensemble**. Une
restauration de la base seule laisse des métadonnées sans fichiers.

---

## 5. Problèmes de tests

### 5.1 `Connection refused` sur `demo_rest_api_test`

La base de test n'existe pas ou PostgreSQL est arrêté. La créer (voir § 1.3) puis relancer.

### 5.2 Un test passe seul mais échoue dans la suite

**Causes** :

- contexte JPA partagé : ajouter `viderContexteJpa()` avant la lecture sensible ;
- transaction marquée `rollback-only` par un échec interne : déplacer le scénario d'échec en fin de
  test ;
- séquence d'identifiants non annulée : ne pas supposer un id fixe ;
- fichier physique supprimé seulement `afterCommit` : ne pas vérifier le disque dans un test annulé.

Voir [`tests-et-qualite.md`](tests-et-qualite.md), section 7.

### 5.3 `Tests run: 68, Failures: 1` sur la suppression d'utilisateur

Le test doit appeler `viderContexteJpa()` avant le `DELETE` (le refresh token créé par la connexion
est encore managé). Le service de production n'est pas en cause.

### 5.4 Le test d'upload de 5 Mo attend 413 mais reçoit 400

`MockMvc` ne passe pas par Tomcat : la limite du conteneur ne s'applique pas. Le service renvoie
400. Le handler 413 est testé par appel direct dans `ErreursIntegrationTest`.

### 5.5 `Schema-validation` pendant les tests

La base de test a un schéma partiel ou une migration modifiée. La recréer :

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE IF EXISTS demo_rest_api_test;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api_test;"
.\mvnw.cmd test
```

---

## 6. Problèmes Maven et outillage

| Symptôme | Cause | Solution |
|---|---|---|
| `mvnw.cmd` introuvable | Mauvais répertoire | Se placer à la racine (à côté de `pom.xml`) |
| Téléchargement infini / offline | Réseau ou dépôt local corrompu | `.\mvnw.cmd -o test` ou supprimer `~/.m2/repository/...` ciblé |
| `Could not resolve dependencies` | Version absente du dépôt | Vérifier le `pom.xml`, relancer sans `-o` |
| Build très lent la première fois | Téléchargement des dépendances | Normal ; les suivants sont plus rapides |
| `No tests were executed` | Mauvais `-Dtest=` ou classe non compilée | Vérifier le nom exact de la classe |
| Caractères accentués illisibles | Encodage console | `chcp 65001` ou rediriger vers un fichier UTF-8 |
| `mvnw.cmd test` renvoie un code ≠ 0 | Échec de test | Lire `target/surefire-reports/*.txt` |

### Lire les résultats

```powershell
Get-ChildItem target\surefire-reports -Filter *.txt |
  ForEach-Object { Get-Content $_.FullName | Select-String "Tests run|FAILURE" }
```

---

## 7. PostgreSQL : commandes utiles

```powershell
# Services
Get-Service postgresql*

# Connexion
$env:PGPASSWORD = '<mot de passe>'
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d demo_rest_api

# Sauvegarde / restauration
& 'C:\Program Files\PostgreSQL\17\bin\pg_dump.exe' -U postgres -Fc -f sauvegarde.sql demo_rest_api
& 'C:\Program Files\PostgreSQL\17\bin\pg_restore.exe' -U postgres -d demo_rest_api sauvegarde.sql

# Sessions bloquées
SELECT pid, state, wait_event_type, left(query, 80) FROM pg_stat_activity WHERE datname = 'demo_rest_api';
SELECT pg_terminate_backend(<pid>);
```

Requêtes de contrôle : [`sql.md`](sql.md).

---

## 8. IntelliJ IDEA

| Problème | Solution |
|---|---|
| Fichier `.env` non chargé au lancement | Ajouter les variables dans *Run → Edit Configurations → Environment variables*, ou lancer via `mvnw.cmd spring-boot:run` |
| Lombok souligné en rouge | Activer *Annotation Processors*, installer le plugin Lombok, recharger Maven |
| Profil `test` non pris en compte | Vérifier `@ActiveProfiles("test")` et `src/test/resources/application-test.properties` |
| Base de test utilisée par erreur en dev | Vérifier la configuration active et `DB_URL` |
| `target` conservé entre deux runs | *Build → Rebuild Project* ou `mvnw.cmd clean` |
| Console sans couleurs/accents | *Help → Edit Custom VM Options* : `-Dfile.encoding=UTF-8` |

---

## 9. Journaux et diagnostic

- Chaque ligne de log contient `[traceId]`, identique au `X-Request-Id` de la réponse et au champ
  `requestId` des erreurs.
- Les 500 sont journalisés en `ERROR` avec la pile complète **côté serveur** ; le client ne reçoit
  qu'un message générique.
- Les 409 d'intégrité sont journalisés en `WARN` sans exposer le SQL.
- En dev, `spring.jpa.show-sql=true` affiche les requêtes ; en prod, désactivé.

```powershell
# Suivre une requête précise
Get-Content target\application.log | Select-String "<requestId>"

# Dernières erreurs
Get-Content target\application.log | Select-String "ERROR" | Select-Object -Last 20
```

---

## 10. Réinitialiser proprement

### Base de test (sans risque)

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE IF EXISTS demo_rest_api_test;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api_test;"
.\mvnw.cmd test
```

### Base de développement (avec sauvegarde obligatoire)

```powershell
# 1. Sauvegarde hors dépôt
& 'C:\Program Files\PostgreSQL\17\bin\pg_dump.exe' -U postgres -Fc -f "$env:TEMP\demo_rest_api_avant_reset.sql" demo_rest_api

# 2. Recréation
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "DROP DATABASE demo_rest_api;"
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d postgres -c "CREATE DATABASE demo_rest_api;"

# 3. Démarrage : Flyway + seed recréent tout
.\mvnw.cmd spring-boot:run
```

### Fichiers uploadés

```powershell
# Dev : vérifier avant suppression
Get-ChildItem uploads -Recurse | Measure-Object -Property Length -Sum
Remove-Item uploads\* -Recurse -Force   # uniquement si aucune métadonnée ne pointe dessus
```

En test : `target/test-uploads` est supprimé par `mvnw.cmd clean`.

---

## 11. Aide-mémoire des commandes

```powershell
# Compilation
.\mvnw.cmd -DskipTests compile

# Tests complets
cmd /c "mvnw.cmd test > target\test.log 2>&1"

# Paquet exécutable
.\mvnw.cmd clean package

# Démarrage dev / prod
.\mvnw.cmd spring-boot:run
$env:SPRING_PROFILES_ACTIVE = "prod"; java -jar target\demo-rest-api-0.0.1-SNAPSHOT.jar

# Arbre des dépendances
.\mvnw.cmd dependency:tree

# Vérifier le port
Get-NetTCPConnection -LocalPort 8080 -State Listen
```
