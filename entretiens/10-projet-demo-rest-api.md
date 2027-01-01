# 10 — Défendre ton projet `demo-rest-api` en entretien

> Le recruteur va exploiter ton projet : « Parlez-moi de ce projet », « pourquoi ce choix ? », « que feriez-vous différemment ? ».
> Ce fichier te donne un **pitch**, les **réponses argumentées**, les **limites assumées** et les **questions pièges** spécifiques à ton code. Relis aussi `docs/architecture.md`, `docs/securite.md`, `docs/tests-et-qualite.md`.

---

## 1. Pitch

### Q1. Présente ton projet en 2 minutes.
**Modèle de réponse (à personnaliser à l'oral) :**
> « J'ai conçu et développé `demo-rest-api`, une API REST de référence en **Spring Boot 4.2, Java 25 et PostgreSQL 17**. Elle couvre un domaine e-commerce simplifié : catalogue d'articles, clients, commandes avec cycle de vie et gestion de stock, upload d'images, et un module d'administration avec utilisateurs, rôles et permissions.
> Sur le plan technique, j'ai mis en place une architecture en couches : contrôleurs REST, services transactionnels porteurs des règles métier, repositories Spring Data JPA avec Specifications pour les filtres dynamiques, et des DTO en `record` avec des mappers explicites pour ne jamais exposer les entités JPA.
> La sécurité repose sur un modèle **stateless** : authentification par mot de passe BCrypt, jeton d'accès **JWT court (15 min, HS512)** et **refresh token opaque haché SHA-256 en base**, avec rotation et détection de réutilisation ; les autorisations sont fines via 19 permissions et `@PreAuthorize`, avec 3 rôles.
> La qualité : schéma géré par **Flyway** avec `ddl-auto=validate`, erreurs normalisées **RFC 9457 ProblemDetail** avec `X-Request-Id` corrélé dans les logs, `open-in-view=false`, tri sur liste blanche, pagination bornée, upload validé par *magic bytes*, et **68 tests** d'intégration et unitaires sur une base PostgreSQL dédiée.
> Ce que j'en retire : la maîtrise des pièges de Spring Boot (transactions, JPA, sécurité, erreurs, validation), et une vraie réflexion sur les compromis. Les évolutions que j'envisage : Testcontainers pour les tests, Docker/CI, observabilité Micrometer/Prometheus, cache Redis pour les référentiels, et stockage objet pour les fichiers. »

**Structure à retenir :** contexte/domaine → stack → architecture → sécurité → qualité/tests → ce que j'ai appris → limites/évolutions. Ne pas réciter la liste des 45 endpoints.

### Q2. Pourquoi avoir choisi ces technologies et versions ?
- **Spring Boot 4.2 / Java 25** : versions récentes/LTS, fonctionnalités modernes (virtual threads, records, pattern matching), socle d'entreprise ; Spring Boot 4 apporte starters modulaires, Jackson 3, meilleure observabilité. Avoir conscience des pièges (Jackson 2/3, compatibilité bibliothèques hors BOM).
- **PostgreSQL 17** : SGBD relationnel robuste, ACID, types avancés, JSONB, index, `TIMESTAMPTZ`, très répandu ; adapté aux transactions métier (commandes/stock).
- **Flyway** plutôt que `ddl-auto=update` : schéma versionné, revu, reproductible, validé par Hibernate (`validate`) → détecte les dérives au démarrage.
- **Spring Data JPA + Hibernate** : productivité CRUD, Specifications pour filtres dynamiques, pagination ; inconvénients connus (N+1, lazy) maîtrisés par `EntityGraph` ciblé, DTO projections/mappers, `open-in-view=false`.
- **JWT + refresh opaque** plutôt que session serveur : API stateless scalable, mobile/SPA friendly ; répond au besoin de révocation par refresh en base + rotation.
- **JJWT** vs Nimbus : API simple et directe pour HS512 ; version hors BOM fixée (`0.13.0`).
- **springdoc OpenAPI 3** : contrat et Swagger UI générés, désactivés en prod.
- **Lombok** limité (getters/setters/constructeurs/log) ; **records** pour les DTO (immuabilité) ; **mappers manuels** plutôt que MapStruct (peu de champs, lisibilité, pas de magie de génération) — mais MapStruct serait raisonnable si le nombre de mappers grossissait.
- **PostgreSQL réel en test** plutôt que H2 : fidélité (types, contraintes, index, `Specification`, Flyway, requêtes natives) ; inconvénient : nécessite une base dédiée/PostgreSQL local ; évolution : Testcontainers.

### Q3. Décris l'architecture et le trajet d'une requête.
Voir `docs/architecture.md` : `RequestIdFilter` (X-Request-Id + MDC) → Spring Security (CORS, CSRF off, stateless, `JwtAuthenticationFilter` avant `UsernamePasswordAuthenticationFilter`) → `DispatcherServlet` → contrôleur (`@PreAuthorize`, validation) → service (`@Transactional`, règles métier, `PageUtils`, Specifications) → repository Spring Data JPA → Hibernate → PostgreSQL → mapper DTO → JSON Jackson 3 → réponse ; erreurs → `GlobalExceptionHandler` → `ProblemDetail`.

**Détails à savoir citer :**
- Filtres : `RequestIdFilter`, `JwtAuthenticationFilter`, CORS géré dans `SecurityConfig`.
- Couches : controller / service / repository / mapper / specification / DTO record (request/filter/response) / config / security / exception / util.
- 108 fichiers Java, ~6 300 lignes ; 45 endpoints (41 applicatifs + 4 infra) ; 9 contrôleurs, 9 services, 8 repositories, 9 entités.
- `@ConfigurationPropertiesScan` + `AppProperties` validé (`@Validated`) → fail-fast au démarrage si config invalide.
- `server.shutdown=graceful` + timeout 20 s.

---

## 2. Choix et pièges techniques du projet

### Q4. Pourquoi ne jamais exposer les entités JPA ? Comment c'est fait ?
DTO `record` en entrée (`dto/request`), filtres (`dto/filter`), sortie (`dto/response`) ; mappers statiques (`mapper/`) avec `toResponse`, `toEntity`, `appliquer` (mise à jour sans remplacer l'identité) ; `PageResponse<T>` découple le contrat de `Page` Spring ; aucun champ sensible (`motDePasse`, jetons) dans `UtilisateurResponse` (vérifié par tests). Bénéfices : contrat stable, pas de cycles/`LazyInitializationException`, pas de mass assignment, pas de fuite de schéma.

### Q5. Pourquoi `open-in-view=false` et `ddl-auto=validate` ?
- `open-in-view=false` : pas de session Hibernate pendant la sérialisation JSON → évite de garder une connexion pendant toute la requête et de masquer les N+1/lazy ; oblige à charger/mapper dans la transaction du service. Piège : `LazyInitializationException` si on oublie → c'est une erreur de conception, pas un bug à masquer.
- `ddl-auto=validate` : Flyway est la source de vérité ; Hibernate vérifie que le schéma correspond au mapping et échoue au démarrage sinon → détection précoce d'une migration manquante. Jamais `update` en prod (risque de dérive, pas de rollback/relecture).

### Q6. Pourquoi des Specifications et une liste blanche de tri ?
- Specifications : filtres dynamiques optionnels combinés en AND avec `CriteriaBuilder`, type-safe, réutilisables ; échappement des jokers `%`/`_`/`\` (`SpecificationUtils.motifContient`) et `lower` pour recherche insensible à la casse sans injection.
- Tri : `PageUtils.construire` borne `page >= 0`, `size` entre 1 et 100, normalise les valeurs éclatées par Spring (`sort=prix,desc` → `["prix","desc"]`), valide champ contre liste blanche (nom API → attribut JPA) et direction ; sinon 400 `TRI_INVALIDE`. Évite 500 Hibernate et fuite de noms internes.
- Pagination : `PageResponse` stable (contenu, page, taille, totalElements, totalPages, premiere, derniere, nombreElements, vide).
- Évolutions : pagination par curseur pour les grosses tables, projections DTO directes pour les listes.

### Q7. Explique le modèle de données et les règles métier.
- `Article` : catégorie enum (`@Enumerated(STRING)`), `@OneToOne(LAZY)` image `Fichier`, `@Version`.
- `Client` : email unique (unicité applicative insensible à la casse + contrainte DB), garde-fou de suppression si commandes existantes (400 métier).
- `Commande` : `@ManyToOne` client, `@OneToMany(cascade=ALL, orphanRemoval=true)` lignes, `@Version`, machine à états à 6 statuts (`StatutCommande`), méthodes `ajouterLigne` (met à jour les deux côtés de la relation) et `recalculerMontantTotal`, référence `CMD-AAAA-NNNNNN`.
- `LigneCommande` : article, quantité, **prix unitaire historisé** (le prix de l'article peut changer sans réécrire l'historique), montant ligne.
- `Fichier` : métadonnées en base, contenu sur disque (`uploads/`), détection du type réel par magic bytes, 5 Mo max, types JPEG/PNG/GIF/WEBP.
- `Utilisateur`/`Role`/`Permission` : BCrypt, `@ManyToMany` avec `@BatchSize(25)`, RBAC 3 rôles / 19 permissions.
- `RefreshToken` : hash SHA-256 unique, expiration, `revoque`, `@ManyToOne` utilisateur, `ON DELETE CASCADE`.
- `BaseEntity` : `createdAt`, `updatedAt`, `createdBy`, `lastModifiedBy` (auditing), `version` (optimistic lock).
- Types : `Instant` + `TIMESTAMPTZ` + `jdbc.time_zone=UTC`, `BigDecimal`/`NUMERIC(12,2)` pour montants (jamais `double`), enums en `STRING`.

### Q8. Comment garantis-tu la cohérence du stock et des commandes ?
- Cycle de vie de commande : création → réservation du stock (décrément) → statuts (en attente, confirmée, expédiée, livrée, annulée…) ; annulation → restauration du stock ; transitions autorisées contrôlées (machine à états) ; prix historisé.
- Concurrence : `@Version` sur les entités (verrou optimiste) → conflit → 409 `CONFLIT_CONCURRENCE` ; transactions courtes ; mises à jour atomiques/verrous pessimistes possibles pour les points critiques (décrément de stock sous forte concurrence) ; contraintes métier dans le service.
- **Limites à assumer** : pas de clé d'idempotence sur la création de commande (double soumission possible → amélioration) ; pas de saga/outbox car monolithe transactionnel (une transaction locale suffit) ; sur un système distribué, il faudrait saga + idempotence + outbox.

### Q9. Détaille la sécurité : login, JWT, refresh, RBAC, CORS, garde-fous.
- **Login** : `AuthenticationManager` → `DaoAuthenticationProvider` → `CustomUserDetailsService` (`findByEmailAvecDroits` avec `@EntityGraph`) + BCrypt ; 401 générique identique email inconnu/mauvais mot de passe (pas d'énumération) ; échecs loggés en WARN sans mot de passe.
- **Access token** : JWT HS512 (clé ≥ 512 bits, sinon HS384/HS256 ; refus au démarrage si < 256 bits), claims `iss` (exigé), `sub`, `uid`, `roles`, `iat`, `exp` (15 min), `jti` ; vérification signature + issuer + expiration ; JJWT `JwtException` → `Optional.empty()` → 401.
- **Refresh token** : 64 octets `SecureRandom` base64url, renvoyé une seule fois, stocké hash SHA-256 ; TTL 7 j ; **rotation** (ancien révoqué, nouveau émis) ; **réutilisation** d'un token révoqué → révocation de toutes les sessions + 401 ; expiré → révoqué + 401 ; compte désactivé → révocation + 401 ; `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que la révocation soit commitée malgré le 401.
- **Filtre JWT** : `OncePerRequestFilter` avant `UsernamePasswordAuthenticationFilter` ; lit `Authorization: Bearer`, valide, **recharge l'utilisateur + rôles/permissions en base** → changement de rôle/désactivation immédiat ; compte inactif → contexte vidé → 401.
- **RBAC** : `UserPrincipal` expose `ROLE_<NOM>` + codes de permission (`ARTICLE_READ`…) ; `@PreAuthorize("hasAuthority('...')")` sur chaque méthode ; 3 rôles : ADMIN (19), GESTIONNAIRE (17), LECTEUR (4) ; inscription publique → toujours `LECTEUR`.
- **Garde-fous admin** : pas d'auto-suppression/auto-désactivation/retrait de son propre ADMIN ; dernier admin actif protégé ; révocation des sessions au changement/reset de mot de passe, désactivation, suppression ; mot de passe 8–72 avec minuscule/majuscule/chiffre, différent de l'ancien.
- **401/403** : format ProblemDetail identique via `RestAuthenticationEntryPoint`/`RestAccessDeniedHandler`/`GlobalExceptionHandler` (codes `NON_AUTHENTIFIE`, `ACCES_REFUSE`, `requestId`).
- **CORS** : origines via `app.cors.allowed-origins`, méthodes, headers autorisés, headers exposés (`Content-Disposition`, `X-Request-Id`, `Location`), `allowCredentials=false`, `maxAge=3600`, préflight OPTIONS public.
- **Secrets** : `.env` ignoré, variables d'env prod, `JWT_SECRET` hors dépôt ; Swagger/Actuator restreints en prod ; stacktrace/messages masqués.

### Q10. Questions pièges sur LA sécurité de ton projet.
1. **« Ton JWT est HS512 : comment les autres services vérifieraient-ils le token ? »** En monolithe, un seul vérificateur → HMAC simple. En microservices, je passerais à RS256/ES256 avec clé publique/JWKS (ou introspection), pour ne pas partager le secret de signature, et je garderais une révocation par version/token court.
2. **« Pourquoi recharger l'utilisateur à chaque requête ? Ça coûte une requête DB. »** Pour que désactivation/changement de rôle soient immédiats (sécurité > micro-optimisation). Avec `@EntityGraph`, c'est une requête ; à fort trafic, cache court invalidé ou token court + version. Compromis assumé et testé (`UtilisateurIntegrationTest`).
3. **« Pourquoi CSRF désactivé ? »** API stateless sans cookie de session (le token est dans le header `Authorization`), donc pas d'envoi automatique par le navigateur. Si je passais le refresh token en cookie, je réactiverais CSRF/SameSite.
4. **« Où stocker le refresh token côté client ? »** Idéalement cookie `HttpOnly; Secure; SameSite` avec CSRF, ou stockage sécurisé mobile ; éviter `localStorage` pour un refresh long (XSS). Mon API renvoie le token ; le choix de stockage est côté client et doit être documenté — c'est une limite/point de durcissement.
5. **« Un JWT volé peut-il être révoqué ? »** L'access token reste valide ≤ 15 min (stateless assumé) ; la déconnexion révoque le refresh. Pour une révocation immédiate de l'access token : blacklist `jti` en Redis ou `tokenVersion` par utilisateur. Mon rechargement utilisateur invalide déjà les comptes désactivés/supprimés immédiatement.
6. **« Comment gères-tu la rotation de la clé JWT ? »** Idéalement `kid` dans le header + plusieurs clés valides (ancienne/nouvelle) pendant la transition ; en HS512, redémarrer avec l'ancienne et la nouvelle clé ; en RS256, publier les nouvelles clés dans JWKS. Limite actuelle : une seule clé → à prévoir pour la prod.
7. **« Un admin peut-il se supprimer ou supprimer le dernier admin ? »** Non : auto-suppression/auto-désactivation/retrait de son ADMIN interdits, dernier admin actif protégé (400) ; testé.
8. **« Comment garantir l'unicité d'un email ? »** Normalisation en minuscules + vérification applicative + contrainte unique en base ; la contrainte DB gère la course entre deux requêtes → `DataIntegrityViolationException` → 409.
9. **« Que se passe-t-il si l'inscription envoie role=ADMIN ? »** Le DTO d'inscription ne contient pas de rôle (ou il est ignoré) : le service force `LECTEUR` — protection contre le mass assignment.
10. **« Comment testes-tu la sécurité ? »** `AuthSecuriteIntegrationTest` (15 tests) : connexions des 3 rôles, 401 génériques, JWT malformé/signature altérée, inscription, rotation + hash SHA-256, réutilisation, déconnexion, changement de mot de passe, RBAC par rôle, CORS, endpoints publics ; `UtilisateurIntegrationTest` (9 tests) : prise en compte immédiate du changement de rôle, désactivation, garde-fous.

### Q11. Gestion des fichiers/images : pipeline et pièges.
- Upload multipart (5 Mo max, 6 Mo requête), validation taille + type autorisé + **magic bytes** (pas confiance au Content-Type), nom interne généré, stockage disque (`uploads/` en dev, `/var/lib/demo-rest-api/uploads` en prod sur volume persistant), métadonnées en base (`Fichier`), `inline` vs `attachment` via `Content-Disposition`, suppression du binaire **après commit** (`afterCommit`) pour ne pas supprimer un fichier si la transaction SQL rollback.
- **Questions pièges** :
  - *Que se passe-t-il si la suppression du fichier disque échoue après commit ?* Fichier orphelin sur disque ; il faut un job de nettoyage/réconciliation ou une suppression retryable/outbox ; le compromis inverse (supprimer avant commit) risque de supprimer un fichier alors que la suppression SQL échoue. En prod, stockage objet + suppression asynchrone/versioning.
  - *Pourquoi pas BLOB en base ?* Base plus lourde, sauvegardes volumineuses, streaming moins efficace ; mais transactionnel/atomique et plus simple à sauvegarder. Choix : disque/S3 + métadonnées, avec sauvegarde séparée du volume.
  - *Comment empêcher le path traversal ?* Ne jamais utiliser le nom fourni comme chemin ; générer un UUID/nom interne, stocker dans un répertoire dédié, résoudre et vérifier que le chemin reste dans le répertoire racine ; servir via un endpoint contrôlé, pas en accès statique direct.
  - *Comment empêcher l'upload d'un fichier HTML/SVG avec script ?* Whitelist d'images (JPEG/PNG/GIF/WEBP), magic bytes, `Content-Type` renvoyé sûr, `X-Content-Type-Options: nosniff`, `Content-Disposition`, pas de SVG.
  - *Comment scales-tu le stockage ?* En microservices/multi-instances, disque local non partagé → stockage objet (S3/MinIO) + CDN/URL signées ; limite actuelle = stockage local, à externaliser.

### Q12. Erreurs, validation, observabilité : détails du projet.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) → `ProblemDetail` RFC 9457 (`application/problem+json`), extension `code` stable, `requestId`, carte `erreurs` pour la validation ; catalogue de codes (voir `docs/erreurs.md`) ; aucune stacktrace en réponse ; `OptimisticLockingFailureException` → 409 `CONFLIT_CONCURRENCE` ; doublon → 409 `RESSOURCE_EN_DOUBLE` ; règle métier → 400 ; introuvable → 404.
- `RequestIdFilter` : lit/génère `X-Request-Id`, le met dans MDC (`traceId`) et l'ajoute à la réponse ; pattern de log inclut `%X{traceId:-}` → corrélation logs/réponses.
- Actuator : `health,info` exposés, `health` seulement en prod, détails masqués (`show-details=never`) ; Swagger désactivé en prod.
- **Limites/évolutions** : pas de métriques Prometheus/Micrometer exposées, pas de tracing distribué (monolithe → `X-Request-Id` suffit aujourd'hui, Micrometer Tracing/OTLP en microservices), logs texte (JSON structuré serait mieux en prod).

### Q13. Tests du projet : parle-en avec précision.
- 68 tests : 9 classes exécutables + `AbstractIntegrationTest` ; `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Transactional` (rollback) ; base PostgreSQL réelle `demo_rest_api_test` (Flyway + seed test) ; **aucun mock des services** : les scénarios traversent contrôleur → filtres de sécurité → service → repository → PostgreSQL.
- Classes : `ArticleIntegrationTest`, `ClientIntegrationTest`, `CommandeIntegrationTest`, `FichierIntegrationTest`, `UtilisateurIntegrationTest`, `AuthSecuriteIntegrationTest` (15), `ErreursIntegrationTest`, `DemoRestApiApplicationTests`, `PageUtilsTest` (unitaire pur).
- **Pièges des tests `@Transactional`** (savoir les citer) : données non visibles des autres threads (pas de test `RANDOM_PORT` ici), flush/contraintes différées, fichiers dans `target/test-uploads/` nettoyés par `mvn clean`, tests dépendants du seed → à éviter.
- **Limites / améliorations** : pas de Testcontainers (dépendance à un PostgreSQL local), pas de tests de charge, pas de tests de contrat (monolithe), pas de mutation testing (PIT) ; couverture JaCoCo non intégrée dans le build ; ajouter des tests de propriété/ArchUnit pour les règles d'architecture.

### Q14. Configuration, profils, démarrage.
- `application.properties` : import `.env` optionnel, profil par défaut `dev`, variables `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, etc. ; Hikari pool 10 max/2 min, timeouts ; Flyway `baseline-on-migrate`, `clean-disabled=true` ; multipart ; `app.*` (JWT, storage, cors, seed) ; erreurs `never` ; actuator `health,info` ; logging pattern avec traceId.
- `application-dev.properties` / `application-prod.properties` / `application-test.properties` : Swagger actif en dev, désactivé en prod ; seed activé dev/test, désactivé prod ; en prod, secrets et CORS via variables d'env, upload dans `/var/lib/...`, root WARN.
- `AppProperties` `@Validated` + `@ConfigurationPropertiesScan` → validation au démarrage (fail-fast) : JWT secret obligatoire/taille, TTL, répertoire stockage, types autorisés, origines CORS, seed.
- **Question piège** : « Ton `.env` est-il sécurisé ? » En local oui (ignoré par Git, documenté `.env.example`), mais en prod il ne doit pas exister : uniquement variables d'env/K8s secrets/Vault ; limiter les droits, rotation. Le `.env` n'est pas chiffré.

---

## 3. Critique et maturité (questions de senior)

### Q15. Quelles sont les faiblesses/limites de ton projet ? Que ferais-tu différemment ?
**Réponse honnête et structurée (impact → amélioration) :**
1. **Tests dépendants d'un PostgreSQL local** → **Testcontainers** pour parité et CI reproductible ; tests de non-régression par tags ; parallélisation.
2. **Pas de conteneurisation/CI/CD** → Dockerfile multi-stage, image non-root, pipeline GitHub Actions (build, tests, Sonar, OWASP DC/Trivy, publication), déploiement K8s/Compose ; migrations gérées proprement.
3. **Observabilité incomplète** → Micrometer + Prometheus/Grafana, traces OpenTelemetry, logs JSON structurés, métriques métier, alertes.
4. **Sécurité** : une seule clé JWT → rotation avec `kid`/RS256+JWKS ; pas de rate limiting sur login/inscription (brute force) → Bucket4j/gateway ; pas de vérification d'email/réinitialisation de mot de passe par email (flow token à usage unique) ; refresh tokens expirés non purgés (job de nettoyage) ; access token non révocable avant 15 min (blacklist `jti`/tokenVersion si besoin) ; pas de MFA ; pas de politique de verrouillage après N échecs ; stockage refresh côté client à documenter ; en-têtes de sécurité à vérifier (CSP/HSTS au niveau proxy).
5. **Fichiers** : stockage local → S3/MinIO + URL signées/antivirus/CDN ; job de nettoyage des orphelins ; limite de taille configurable.
6. **Performance/scale** : monolithe stateless scalable horizontalement ; cache Redis pour référentiels/permissions avec invalidation ; projections DTO pour listes ; pagination par curseur pour grosses tables ; index à auditer selon requêtes ; N+1 couverts par `EntityGraph`/`@BatchSize` mais à vérifier en charge ; pool Hikari dimensionné selon instances/DB.
7. **Fonctionnel/modèle** : idempotence des créations (commandes) avec `Idempotency-Key` ; adresse de livraison/stock par entrepôt non modélisés ; devises/montants multi-devises ; audits/historique des changements (Envers ou événements) ; gestion multi-tenant absente.
8. **API** : stratégie de versioning simple (`/api/v1`) ; pas de dépréciation/HATEOAS (pas nécessaires) ; contrat OpenAPI généré mais pas vérifié en CI (springdoc + tests de contrat) ; erreurs 400/422 à harmoniser.
9. **Architecture** : couches pragmatiques, couplage des entités JPA au domaine ; évolution vers monolithe modulaire (Spring Modulith) ou hexagonale pour isoler le domaine ; événements internes (`@TransactionalEventListener`/outbox) pour découpler notifications/audit ; passage à des microservices uniquement si besoin d'équipes/scalabilité indépendante.

**Ton à adopter :** ne pas démolir le projet ni prétendre qu'il est parfait ; montrer que tu connais ses limites et que tu sais prioriser (impact/effort/risque).

### Q16. Si le trafic ×100, que se passe-t-il et que fais-tu ?
- **Goulots probables** : base de données (connexions/pool, requêtes N+1, count des pages, index), CPU JVM, stockage disque local des images, taille des réponses, verrous sur stock/commandes, saturation du pool Hikari, temps de réponse login (BCrypt), absence de cache/rate limiting.
- **Actions à court terme** : mesurer (métriques, profiling, `EXPLAIN`), index, projections/`EntityGraph`, cache Redis (référentiels/permissions avec TTL+invalidation), réplicas de lecture pour les listes (accepter le lag), pooling/transactions courtes, compression HTTP, pagination bornée, rate limiting, débrancher le stockage fichiers vers S3/CDN.
- **Moyen terme** : scaler horizontalement le monolithe stateless (session/JWT, uploads externalisés), charger les images via CDN, séparer les lectures/écritures (CQRS léger/projections), files pour les tâches lourdes (notifications, génération), rate limiting gateway, autoscaling K8s, base dimensionnée/partitionnée.
- **Long terme** : extraire les services à forte charge/équipe autonome (ex. fichiers, notifications, catalogue) avec API/événements, saga/outbox pour les commandesinter-services, observabilité distribuée, multi-région/DR.
- **Piège** : ne pas dire « je mets 50 pods » sans traiter la base (elle sera le goulot) ; toujours mesurer avant d'optimiser.

### Q17. Comment sécuriserais-tu le déploiement en production ?
- Conteneur non-root, image JRE minimale épinglée, scan CVE, secrets via variables/K8s secrets/Vault (jamais `.env` dans l'image), TLS terminé à l'ingress/gateway, base non exposée publiquement, réseau privé, pare-feu/security groups.
- Profil `prod` (seed off, Swagger off, SQL off, logs WARN, Actuator health seul), `open-in-view=false`, `ddl-auto=validate`, `flyway.clean-disabled=true`.
- Sauvegardes DB chiffrées + test de restauration (RPO/RTO), réplication/multi-AZ, PITR ; stockage images sauvegardé séparément (ou S3).
- Supervision : health/readiness/liveness, métriques, alertes, logs centralisés, `X-Request-Id` ; runbooks.
- Accès : IAM minimal, MFA, bastion/SSM, audit logs, revue des droits ; rotation des secrets/clés JWT ; dépendances à jour.
- CI/CD : pipeline sécurisé, artefacts signés/SBOM, approbations prod, déploiement progressif/rollback, migrations expand-contract.

### Q18. Questions d'oral fréquentes sur le projet (prépare tes réponses).
1. **« Quel a été le plus gros bug/difficulté ? »** Exemples crédibles : compréhension du format `sort=prix,desc` éclaté par Spring (`List<String>`) et normalisation/validation en liste blanche ; gestion du rollback lors de la détection de réutilisation du refresh token (`noRollbackFor`) ; `LazyInitializationException` avec `open-in-view=false` résolu par `@EntityGraph` + mapping dans la transaction ; N+1 sur permissions/rôles résolu par `@EntityGraph`/`@BatchSize` ; upload : validation magic bytes et suppression après commit. Choisis-en 1–2 et raconte **symptôme → diagnostic → correction → test ajouté**.
2. **« Pourquoi une seule migration V1 ? »** Projet créé d'un coup, schéma initial complet ; les évolutions ultérieures auraient des migrations V2+, immuables. `baseline-on-migrate` gère une base existante.
3. **« Pourquoi 45 endpoints / est-ce trop ? »** Plusieurs domaines CRUD (articles, clients, commandes, fichiers, auth, admin, infra) avec filtres/tri/pagination ; l'API est cohérente et documentée ; on pourrait regrouper/dégrader (ex. PATCH partiels) mais ce n'est pas un problème en soi.
4. **« Pourquoi pas GraphQL ? »** API principalement CRUD/ressources, clients simples ; REST + OpenAPI suffit ; GraphQL ajouterait complexité de coût/cache/sécurité pour peu de bénéfice ici.
5. **« Pourquoi pas WebFlux ? »** Charges I/O classiques CRUD, JPA bloquant, simplicité/débogage → MVC ; avec Java 25, virtual threads donnent la scalabilité I/O sans complexité réactive ; WebFlux si streaming/SSE ou appels I/O massifs avec clients réactifs.
6. **« Comment ajouterais-tu un cache ? »** `@EnableCaching` + Redis/Caffeine, `@Cacheable` sur lectures de référentiels (permissions par utilisateur? attention invalidation), TTL, invalidation sur modification rôles/utilisateurs, métriques hit ratio, tests de fraîcheur ; ne pas cacher les données transactionnelles critiques sans stratégie.
7. **« Comment ajouterais-tu des événements métier ? »** `ApplicationEventPublisher` + `@TransactionalEventListener(AFTER_COMMIT)` pour notifications/audit internes ; en distribué, outbox + Kafka ; ne pas publier directement dans la transaction sans garantie de livraison.
8. **« Qu'est-ce que tu ferais avec plus de temps ? »** Voir Q15, choisis 3 priorités et justifie par le risque/valeur (ex. Testcontainers + CI, observabilité, rate limiting + durcissement JWT).
9. **« Comment onboarding un nouveau développeur sur ton projet ? »** README, `docs/guide-de-lecture.md` (7 étapes), architecture, `.env.example`, seed, tests, conventions ; ADR pour les décisions ; pair programming ; revue de code.
10. **« Qu'est-ce que tu as le plus appris ? »** L'importance des compromis explicites : stateless vs révocation, ORM vs SQL, validation au bon endroit, sécurité par défaut, tests sur vrai SGBD, un format d'erreur standard, la documentation des décisions.
