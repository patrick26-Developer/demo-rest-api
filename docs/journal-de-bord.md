# Journal de bord, méthodologie et audit

> Chronologie du projet, méthode de travail, anomalies détectées, corrections appliquées et
> résultats obtenus. Ce document sert de **traçabilité** : il explique *pourquoi* le code est
> dans son état actuel, pas seulement *comment* il fonctionne.
> Dernière mise à jour : 20 décembre 2026.

---

## 1. Point de départ

Le projet `demo-rest-api` existait comme application Spring Boot d'apprentissage, avec :

- des entités et des endpoints CRUD partiels ;
- des tables PostgreSQL historiques (`article` au singulier, `clients`, `commandes`,
  `ligne_commandes`) déjà peuplées (10 articles, 6 clients, 3 commandes, 8 lignes) ;
- des DTO incomplets, des erreurs non normalisées, pas de sécurité JWT aboutie, pas de tests ;
- une documentation limitée à un guide de lecture.

Objectif fixé : en faire une **API REST de référence**, finie, sécurisée, testée, documentée et
modélisée, tout en conservant les données existantes et la pile Spring Boot 4 / Java 25.

---

## 2. Méthodologie

La démarche a suivi cinq principes :

1. **Audit avant réécriture** : inventorier l'existant (entités, tables, endpoints, configuration),
   identifier ce qui est conservable et ce qui doit être remplacé.
2. **Tranches verticales** : pour chaque domaine (article, client, commande, fichier,
   utilisateur), construire la chaîne complète entité → repository → DTO → mapper → service →
   contrôleur → sécurité → erreurs → tests.
3. **Validation à chaque étape** : compilation fréquente, démarrage réel, smoke tests HTTP,
   puis tests d'intégration automatisés.
4. **Migration sans perte** : sauvegarde préalable, Flyway additif et idempotent, contrôle des
   données historiques, `ddl-auto=validate` comme filet.
5. **Documentation au fil de l'eau** : chaque décision, anomalie et résultat est consigné ici,
   puis synthétisé dans les documents thématiques et la modélisation UML.

### Ordre de réalisation

| Étape | Contenu | Résultat |
|---|---|---|
| 1 | Audit de l'existant, sauvegarde de la base | Périmètre et contraintes clarifiés |
| 2 | Socle : `BaseEntity`, audit, `AppProperties`, `RequestIdFilter`, profils | Configuration fail-fast, traçabilité |
| 3 | Persistance : entités, repositories, `V1__schema_initial.sql` | Schéma aligné, données conservées |
| 4 | DTO, mappers, Specifications, `PageUtils` | Contrats stables, tri sécurisé |
| 5 | Services et contrôleurs (articles, clients, commandes, fichiers) | 41 endpoints fonctionnels |
| 6 | Sécurité JWT + refresh + RBAC + garde-fous | 401/403 normalisés, permissions fines |
| 7 | `GlobalExceptionHandler` RFC 9457 | Format d'erreur unique |
| 8 | `DataSeeder` idempotent | Jeu de démonstration complet |
| 9 | Smoke tests HTTP (181 vérifications) | Parcours réels validés |
| 10 | Tests d'intégration (68 tests) | Non-régression automatisée |
| 11 | Documentation et modélisation UML | Transmission et conception |
| 12 | Nettoyage final | Dépôt propre, aucun secret |

---

## 3. Audit initial : constats et décisions

| Constat | Décision |
|---|---|
| Tables historiques aux noms au singulier/pluriel incohérents (`article`, `clients`…) | **Conserver** les noms pour ne pas casser les données ; les entités les mappent explicitement. |
| Colonnes historiques incomplètes (pas d'email client, pas de statut, pas de prix unitaire) | Migration `V1` **additive** : ajout de colonnes, reprise déterministe des valeurs, puis `NOT NULL`. |
| Pas d'historique Flyway sur la base existante | `baseline-on-migrate=true` + `baseline-version=0`, puis `V1`. |
| Entités exposées / DTO partiels | Réécriture en DTO `record` + mappers manuels ; aucune entité exposée. |
| Erreurs HTTP hétérogènes | `GlobalExceptionHandler` unique, `ProblemDetail` RFC 9457, codes stables. |
| Tri directement passé à Spring Data | Liste blanche centralisée (`PageUtils`) + 400 `TRI_INVALIDE`. |
| Sécurité partielle / sessions | JWT HS512 stateless + refresh opaque haché avec rotation. |
| Pas de tests | 10 classes, 68 tests (intégration + unitaires). |
| Secrets potentiellement versionnés | `.env` ignoré, `.gitignore` complété, aucun secret dans les docs. |

---

## 4. Anomalies détectées et corrections

### 4.1 Tri éclaté par Spring MVC

**Symptôme** : `?sort=prix,desc` produisait un 500 ou un tri erroné, car Spring lie
`List<String> sort` en éclatant la valeur en `["prix", "desc"]`.

**Correction** : `PageUtils.normaliserTris` recolle un champ suivi d'une direction (`asc`/`desc`),
accepte aussi les valeurs déjà groupées, puis valide champ et direction. Couvert par 8 tests
unitaires (`PageUtilsTest`) et par les tests d'intégration de chaque liste.

### 4.2 Champ `vip` absent → 400

**Symptôme** : un client créé sans `vip` échouait, car Jackson 3 active
`FAIL_ON_NULL_FOR_PRIMITIVES` et le DTO utilisait `boolean vip`.

**Correction** : `ClientRequest.vip` devient `Boolean` (wrapper) ; `ClientMapper` applique
`Boolean.TRUE.equals(vip)` → `false` par défaut. Test :
`ClientIntegrationTest.creation_client_vip_normalisation_et_champ_vip_absent`.

### 4.3 En-tête `Allow` absent sur les 405

**Symptôme** : `PATCH /api/v1/articles/1` renvoyait bien 405 `METHODE_NON_SUPPORTEE`, mais sans
en-tête `Allow`, car un `@ExceptionHandler` court-circuite le `DefaultHandlerExceptionResolver`
qui l'ajoutait.

**Correction** : `gererMethodeNonSupporte` reçoit `HttpServletResponse` et pose
`Allow: <méthodes>` (RFC 9110), en plus de `methodesAutorisees` dans le JSON. Tests :
`ArticleIntegrationTest.obtenir_article_404_parametre_invalide_et_methode_non_supporte` et
`ErreursIntegrationTest.methode_non_supportee_405_et_type_media_non_supporte_415`.

### 4.4 Champ `type` absent du `ProblemDetail`

**Symptôme** : le JSON d'erreur ne contenait pas `type`, car `ProblemDetail.getType()` vaut
`null` par défaut et Jackson 3 omet les propriétés nulles.

**Correction** : `GlobalExceptionHandler.construire` appelle
`probleme.setType(URI.create("about:blank"))`. Le test
`ErreursIntegrationTest.structure_problemdetail_et_absence_de_fuite_technique` vérifie l'ensemble
exact des 8 champs.

### 4.5 Suppression d'utilisateur en test → 500 `TransientPropertyValueException`

**Symptôme** : `DELETE /api/v1/utilisateurs/{id}` échouait uniquement dans la suite de tests, avec
`RefreshToken` encore managé dans le contexte JPA partagé par la transaction de test.

**Correction** : appel de `viderContexteJpa()` (flush + clear) avant la suppression dans le test.
En production, chaque requête possède son propre contexte de persistance : le service est correct.
Ce piège est documenté dans [`tests-et-qualite.md`](tests-et-qualite.md).

### 4.6 Pièges de test liés à `@Transactional`

- Les requêtes MockMvc partagent le même contexte JPA que le test : après une mise à jour groupée
  (révocation de jetons) ou une écriture, il faut `viderContexteJpa()` avant de vérifier une
  lecture sensible (rôle, mot de passe, désactivation, suppression).
- Les transactions internes en échec peuvent marquer la transaction de test `rollback-only` sans
  rollback physique immédiat : ordonner les scénarios d'échec en fin de test quand c'est possible.
- Les jetons JWT sont mis en cache statiquement : un JWT reste valide même si la transaction qui
  a servi à le créer est annulée (le filtre recharge l'utilisateur en base).

---

## 5. Migration de la base de développement

1. **Sauvegarde** : `pg_dump` complet avant toute modification, conservé hors du dépôt
   (`%TEMP%\opencode\demo_rest_api_avant_v1.sql`).
2. **Baseline Flyway** : version 0, description « Schema existant avant introduction de Flyway ».
3. **Application de `V1`** : création des 7 nouvelles tables et des tables d'association, ajout
   des colonnes d'audit/stock/catégorie/image/email/vip/référence/statut/prix unitaire, reprise
   des données (emails clients `nom.prenom@example.cg`, références `CMD-AAAA-NNNNNN`, prix
   unitaires depuis le prix article, montants recalculés), index et commentaires.
4. **Validation Hibernate** : `ddl-auto=validate` sans erreur au démarrage.
5. **Seed** : enrichissement des articles/clients historiques, création des 3 comptes, 3 rôles,
   19 permissions et 3 commandes via `CommandeService`.
6. **Contrôles** : 10 articles, 6 clients, 3 commandes, 8 lignes, stocks décrémentés, montants
   corrects, aucune donnée perdue.
7. **Idempotence** : redémarrage → aucun doublon, aucun stock réinitialisé.

Détail du schéma et des requêtes de contrôle : [`sql.md`](sql.md).

---

## 6. Validation fonctionnelle

### 6.1 Smoke test HTTP (hors dépôt)

Un script PowerShell (`smoke.ps1`, conservé dans `%TEMP%\opencode`) a exercé l'API réelle sur une
base de test recréée de zéro : **181 vérifications, 0 échec**. Il couvre notamment :

- accueil, santé, Swagger, 401 sans jeton, 403 par rôle ;
- connexion des 3 comptes, profil, inscription, doublons, validations ;
- CRUD articles, clients, commandes, fichiers (upload, contenu, téléchargement, suppression) ;
- filtres, tris, pagination, recherches, tri invalide, 404, 405, 415, 409, 413/400 taille ;
- rotation de refresh token, réutilisation, déconnexion, changement/réinitialisation de mot de
  passe, désactivation, suppression d'utilisateur, garde-fous admin ;
- vérification que les mots de passe/jetons ne sont jamais exposés.

Le script et son résultat sont **hors du dépôt** (pas de secret, pas de données de test versionnées).

### 6.2 Tests d'intégration automatisés

Dernière exécution complète : **68 tests, 0 échec, 0 erreur** (`mvnw.cmd test`, `BUILD SUCCESS`).

| Classe | Tests | Résultat |
|---|---:|---|
| `DemoRestApiApplicationTests` | 4 | ✅ |
| `util.PageUtilsTest` | 8 | ✅ |
| `AuthSecuriteIntegrationTest` | 15 | ✅ |
| `ArticleIntegrationTest` | 7 | ✅ |
| `ClientIntegrationTest` | 4 | ✅ |
| `CommandeIntegrationTest` | 7 | ✅ |
| `FichierIntegrationTest` | 7 | ✅ |
| `UtilisateurIntegrationTest` | 9 | ✅ |
| `ErreursIntegrationTest` | 7 | ✅ |
| **Total** | **68** | **✅** |

Détail, pièges et matrice de couverture : [`tests-et-qualite.md`](tests-et-qualite.md).

---

## 7. Décisions notables

| Sujet | Décision | Raison |
|---|---|---|
| Version d'API | `/api/v1` | Évolution future sans casser les clients |
| Langue | URLs et clés JSON en français, commentaires en français | Cohérence avec le demandeur et le domaine |
| Mots de passe de démo | Documentés, uniquement en dev/test | Facilité de démonstration, jamais en prod |
| Rôles | 3 rôles, 19 permissions | Séparation claire lecture / gestion / administration |
| Inscription | Rôle `LECTEUR` imposé | Pas d'auto-promotion |
| Suppression d'article commandé | Refusée (400) | Intégrité de l'historique des commandes |
| Suppression de client avec commandes | Refusée (400) | Idem |
| Prix des lignes | Historisé à la commande | Le changement de prix article ne réécrit pas le passé |
| Suppression de commande | `EN_ATTENTE` ou `ANNULEE` seulement | Pas de perte d'historique de commandes engagées |
| Stock | Décrémenté à la création, restauré à l'annulation/suppression `EN_ATTENTE` | Cohérence des disponibilités |
| Fichiers | Type réel + UUID disque + suppression après commit | Sécurité et cohérence transactionnelle |
| Documentation | Markdown + Mermaid + draw.io | Lisible dans Git, éditable visuellement |

---

## 8. État final et livrables

| Livrable | État |
|---|---|
| Code compilé, 41 endpoints applicatifs (+ 4 infrastructure), sécurité, erreurs, seed | ✅ |
| Migration `demo_rest_api` et `demo_rest_api_test` | ✅ |
| Smoke test 181/181 | ✅ |
| 68 tests automatisés | ✅ |
| `README.md` | ✅ |
| Documentation `docs/` (architecture, sécurité, erreurs, API, SQL, seed, tests, dépendances, dépannage, roadmap, changelog, guide de référence) | ✅ |
| Modélisation UML (classes, cas d'utilisation, séquences, activité, états, interactions/fréquences, résultats) + draw.io | ✅ |
| Nettoyage des logs temporaires et vérification des secrets | ✅ |

---

## 9. Leçons retenues

1. **Un `@ExceptionHandler` change le comportement par défaut de Spring** : penser aux en-têtes
   protocolaires (`Allow`) et aux champs implicites (`type`).
2. **Jackson 3 est plus strict** que Jackson 2 : wrappers pour les primitifs optionnels.
3. **Le tri est une surface d'attaque** : toujours une liste blanche, jamais un attribut brut.
4. **Les tests `@Transactional` ne reproduisent pas la vie réelle** : contexte JPA partagé,
   rollback-only, `afterCommit` non exécuté. Les comprendre évite de fausses corrections du code
   de production.
5. **Flyway sur base existante** exige une sauvegarde, une baseline et des migrations additives.
6. **La documentation fait partie du livrable** : elle transforme un code qui marche en projet
   transmissible et maintenable.
