# 18 — Cas pratiques : architecte & auditeur senior

> Ce fichier met en situation les compétences des fichiers 16 et 17 sur **ton projet `demo-rest-api`** et sur des scénarios d'entreprise réalistes.
> En entretien architecte/auditeur, on te donne souvent un système ou un incident et on attend : **cadrage → hypothèses → analyse → constats priorisés → recommandations → plan d'action → limites**.
> Les faits sur `demo-rest-api` sont ceux documentés dans `docs/` et le fichier 10 ; les points marqués « à confirmer » sont des vérifications à faire dans le code avant de les affirmer.

---

## Cas 1 — Revue d'architecture de `demo-rest-api` (niveau architecte senior)

### 1.1 Cadrage de la revue
- **Système** : API REST de référence e-commerce simplifié (articles, clients, commandes + stock, fichiers/images, utilisateurs/rôles/permissions, auth JWT).
- **Stack** : Spring Boot 4.2.0, Java 25 (JDK 26), Spring Framework 7.1.0, Spring Security 7.2.0, Hibernate 7.4.15, Jackson 3.1.8 (`tools.jackson`), PostgreSQL 17, Flyway (`V1__schema_initial.sql`), JJWT 0.13.0, springdoc 3.2.1, Lombok, JUnit 5/AssertJ/Hamcrest.
- **Taille** : 108 fichiers Java (~6 300 lignes), 45 endpoints (41 applicatifs + 4 infra), 9 contrôleurs, 9 services, 8 repositories, 9 entités, 3 rôles (ADMIN 19 permissions, GESTIONNAIRE 17, LECTEUR 4), 68 tests (60 d'intégration + 8 unitaires).
- **Périmètre de la revue** : architecture applicative, sécurité, données, exploitation, qualité, évolutivité.
- **Hors périmètre** : performance réelle en charge (non mesurée), infrastructure de production (non définie), applicatif mobile/web.
- **Critères** : exigences implicites de l'API de référence (sécurité par défaut, qualité, maintenabilité, évolutivité raisonnable), bonnes pratiques Spring, OWASP ASVS niveau 2 (comme cible), attributs de qualité du fichier 16.

### 1.2 Vue C4 (contexte et conteneur)
```text
Contexte
[Client SPA / mobile / intégrateur] --HTTPS/JSON--> (demo-rest-api) --SQL--> [PostgreSQL 17]
                                                        |
                                                        +-- stockage disque local (uploads/)
                                                        |
                                                        +-- Actuator / Swagger (dev) / logs stdout avec X-Request-Id

Conteneur (déployé comme un seul processus Spring Boot)
RequestIdFilter → Spring Security (CorsFilter, JwtAuthenticationFilter, entry point/access denied)
→ DispatcherServlet → 9 contrôleurs (@PreAuthorize, @Valid)
→ 9 services (@Transactional, règles métier, Specifications, PageUtils, mappers)
→ 8 repositories Spring Data JPA → Hibernate → HikariCP → PostgreSQL (Flyway, ddl-auto=validate)
→ GlobalExceptionHandler (ProblemDetail RFC 9457 + requestId)
```

### 1.3 Synthèse de la revue
| Dimension | Niveau | Commentaire |
|---|---|---|
| Clarté architecturale | **Bon** | Couches explicites, DTO records, mappers, services porteurs des règles, pas d'entité exposée |
| Sécurité applicative | **Bon, à durcir** | JWT court + refresh rotatif détectant la réutilisation, RBAC fin, rechargement utilisateur, garde-fous admin, erreurs génériques ; manquent rate limiting, rotation de clé JWT, MFA/vérification e-mail, journal d'audit dédié |
| Données et transactions | **Bon** | Flyway + validate, `open-in-view=false`, `@Version`, prix historisé, contraintes, `noRollbackFor` maîtrisé ; manquent idempotence des créations, purge des refresh, projections pour les listes |
| Qualité / tests | **Bon** | 68 tests dont 60 d'intégration sur PostgreSQL réel, scénarios sécurité/erreurs ; dépend d'un PostgreSQL local, pas de CI, pas de Testcontainers, pas de couverture suivie |
| Exploitation | **Insuffisant pour la prod** | Pas de conteneur/CI-CD, logs texte, pas de métriques Prometheus ni de traces, pas d'alerting, stockage fichiers local, pas de stratégie de sauvegarde documentée |
| Évolutivité | **Moyenne** | Monolithe stateless scalable, mais stockage local, pas de cache, pas de pagination par curseur, pool DB à dimensionner, absence de rate limiting |
| Documentation | **Très bon** | `docs/` fourni (architecture, sécurité, erreurs, tests, dépendances, guide de lecture) ; manquent des ADR formels et des diagrammes C4/séquences versionnés |
| Coût / FinOps | **Non évalué** | Pas de déploiement cloud défini ; à intégrer dès la conteneurisation |

### 1.4 Forces à citer en entretien
1. **Sécurité par défaut** : access token HS512 15 min, refresh opaque 64 octets haché SHA-256, rotation, détection de réutilisation, révocation en masse, `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que la révocation soit commitée malgré le 401 ; rechargement utilisateur + autorités à chaque requête (désactivation/changement de rôle immédiats).
2. **RBAC fin** : 19 permissions, `@PreAuthorize` par méthode, inscription publique forcée en `LECTEUR`, garde-fous anti-auto-suppression et dernier admin actif.
3. **Erreurs normalisées** : `ProblemDetail` RFC 9457, extension `code` stable, `requestId`, carte `erreurs` pour la validation, pas de stacktrace, 401/403 homogènes.
4. **Persistance maîtrisée** : Flyway + `ddl-auto=validate`, `open-in-view=false`, `@EntityGraph`/`@BatchSize`, Specifications avec échappement des jokers, tri en liste blanche, `BigDecimal`/`NUMERIC(12,2)`, `TIMESTAMPTZ` UTC, `@Version`.
5. **Fichiers** : validation magic bytes, 5 Mo, types whitelist, nom généré, suppression après commit.
6. **Qualité** : 68 tests sur PostgreSQL réel, scénarios d'erreur et de sécurité, base de test dédiée, seed idempotent.
7. **Config** : `@ConfigurationProperties` validé (fail-fast), profils dev/prod/test, Swagger et seed désactivés en prod, Actuator réduit, `server.shutdown=graceful`.
8. **Documentation** : README + docs complets, `.env.example`.

### 1.5 Constats de revue d'architecture (findings)
Format : **ID — constat — risque — recommandation — priorité**.

| ID | Constat (condition) | Risque / impact | Recommandation | Priorité |
|---|---|---|---|---|
| AR-01 | **Aucun pipeline CI/CD ni conteneurisation** ; les tests nécessitent un PostgreSQL local et un `.env`. | Dérive, régressions non détectées, builds non reproductibles, déploiements manuels risqués ; obstacle à l'audit (pas de preuves de tests/changements). | Pipeline (GitHub Actions/GitLab CI) : build Maven wrapper, tests avec **Testcontainers PostgreSQL 17**, SAST/SCA/secrets, build image multi-stage non-root, scan image, SBOM, signature, déploiement staging. | **P1** |
| AR-02 | **Une seule clé JWT HS512, sans `kid` ni rotation** ; si la clé fuit, tous les tokens sont forgeables jusqu'à rotation manuelle. | Compromission totale de l'authentification ; rotation non planifiable sans invalider tout le monde. | Introduire `kid` dans le header, accepter plusieurs clés (courante + précédente) pendant la transition, documenter la procédure de rotation (ou passer à RS256/ES256 + JWKS si multi-services). | **P1** |
| AR-03 | **Pas de limitation de débit sur `/auth/connexion` et `/auth/inscription`** (bcrypt coûteux, énumération/brute force possible). | Brute force/credential stuffing, déni de service par saturation CPU (BCrypt). | Rate limiting par IP + par compte (Bucket4j/Redis ou gateway), backoff progressif, verrouillage temporaire, alertes sur échecs ; garder les messages 401 génériques. | **P1** |
| AR-04 | **Stockage des fichiers sur disque local (`uploads/`)**. | Non partagé entre instances → rupture en scale horizontal ; sauvegarde/restauration séparée à organiser ; saturation disque ; risque path/AV. | Stockage objet (S3/MinIO) avec URL signées, chiffrement, cycle de vie, antivirus asynchrone, job de réconciliation des orphelins ; en attendant : volume persistant, sauvegardé, quotas, contrôle du chemin. | **P1** |
| AR-05 | **Observabilité incomplète** : logs texte, `X-Request-Id`/MDC, Actuator `health`/`info` ; pas de métriques Prometheus, pas de traces, pas de métriques métier, pas d'alerting. | MTTR élevé, diagnostic difficile, pas de SLO mesurables, pas de preuve d'exploitation. | Micrometer + Prometheus/Grafana, traces OpenTelemetry, logs JSON structurés (sans PII), dashboards RED/USE, SLO (latence p95, taux d'erreur, disponibilité), alertes burn-rate, métriques métier (commandes/min, taux d'échec). | **P2** |
| AR-06 | **Pas de purge des refresh tokens expirés/révoqués** ni de table de nettoyage. | Croissance de table, coût, données inutiles conservées (RGPD : limitation de conservation). | Job planifié (`@Scheduled` + ShedLock ou CronJob) supprimant les tokens expirés depuis N jours, index sur expiration, métrique de purge, test. | **P2** |
| AR-07 | **Pas d'idempotence sur la création de commande** (double soumission possible). | Doublons de commandes, décrément de stock double, litiges client. | En-tête `Idempotency-Key` persisté avec contrainte unique + réponse mise en cache (statut/code/corps) ou contrainte métier ; tester le rejeu et la concurrence. | **P2** |
| AR-08 | **Cloisonnement des rôles/permissions lisible mais couplage domaine/JPA** : entités JPA utilisées comme modèle de domaine, règles dans les services. | Évolution limitée si le domaine grossit ; tests métier nécessitant le contexte Spring. | Introduire progressivement des objets de domaine/value objects (records) pour les règles critiques (montants, transitions de statut), isoler les entités JPA en infrastructure (ports/adaptateurs) là où le gain est réel ; ne pas sur-ingénierer le CRUD. | **P3** |
| AR-09 | **Pas de journal d'audit (audit trail) dédié** : seuls les logs applicatifs existent. | Pour un audit, impossible de reconstituer qui a modifié quel rôle/prix/commande de façon fiable ; logs non immuables, rétention non définie. | Journal d'audit append-only (acteur, action, ressource, avant/après ou hash, horodatage UTC, requestId, IP), stockage séparé/protégé, rétention définie, accès restreint, requêtable ; ne pas y mettre de secrets/PII inutiles. | **P2** |
| AR-10 | **Documentation des décisions non formalisée en ADR** et diagrammes non générés/vérifiés. | Perte de la mémoire des choix, débats récurrents, onboarding plus long, preuves d'audit manquantes. | `docs/adr/0001-...` pour JWT/refresh, Flyway+validate, ProblemDetail, OSIV off, tri whitelist, stockage fichiers ; diagrammes C4/séquences en Mermaid/PlantUML versionnés ; ArchUnit pour les règles de dépendance. | **P3** |
| AR-11 | **Absence de cache et de projections pour les listes** ; `Page` avec `count` sur toutes les pages. | Levier de performance manquant à fort trafic ; requêtes plus lourdes que nécessaire. | Mesurer d'abord ; projections DTO (`select new`) pour les listes, cache Caffeine/Redis pour les référentiels (permissions/catégories) avec TTL et invalidation ciblée, pagination par curseur pour les grosses tables. | **P3** |
| AR-12 | **Sauvegardes/restauration non décrites** pour la base et les fichiers. | Perte de données irréversible, RPO/RTO non maîtrisés. | Documenter RPO/RTO, sauvegardes chiffrées (db + fichiers), PITR, test de restauration périodique avec compte rendu, séparation des comptes, alertes sur échec de sauvegarde. | **P1** |
| AR-13 | **Pas de déconnexion globale / révocation d'access token** avant 15 min (limite assumée) ; pas de `tokenVersion`. | Un access token volé reste valide jusqu'à 15 min max (sauf compte désactivé, révocable immédiatement via rechargement). | Documenter le compromis ; si exigence forte : `tokenVersion` par utilisateur vérifiée au rechargement (déjà une requête DB) ou blacklist `jti` Redis. | **P3** |
| AR-14 | **Pas de validation d'e-mail, de réinitialisation de mot de passe, ni MFA** dans le périmètre actuel. | Comptes fictifs, difficulté de récupération, risque de takeover par mot de passe faible. | Ajouter token à usage unique (haché, expiration), e-mail transactionnel, réinitialisation avec révocation de toutes les sessions, MFA pour les comptes admin. | **P2** |

**À confirmer avant l'entretien (vérifications dans le code) :**
- [ ] Les en-têtes de sécurité (HSTS, `X-Content-Type-Options`, `X-Frame-Options`/`frame-ancestors`, CSP, `Referrer-Policy`) sont-ils posés par Spring Security ou par un proxy ? Par défaut Spring Security en pose plusieurs ; vérifier la configuration.
- [ ] `@EnableMethodSecurity` actif et chaque endpoint applicatif couvert par une règle d'autorisation (pas de méthode publique oubliée).
- [ ] `JwtAuthenticationFilter` enregistré une seule fois (pas à la fois comme bean `Filter` scanné et dans la chaîne).
- [ ] Validation de l'`iss` et de l'algorithme attendu (pas de confusion d'algorithme : `alg=none`/HS/RS) et rejet des tokens expirés.
- [ ] Absence de secrets dans le dépôt (`.env` ignoré, `.env.example` sans valeur réelle) ; vérifier l'historique Git.
- [ ] `CorsConfigurationSource` : origines explicites, pas de wildcard avec credentials ; `allowCredentials=false` cohérent.
- [ ] Requêtes JPQL/natives : aucun paramètre concaténé ; recherche `LIKE` échappée.
- [ ] `ProblemDetail` : aucun message d'exception interne renvoyé en 500 ; `server.error.include-message/stacktrace=never`.
- [ ] `spring.jpa.show-sql`/`format_sql` désactivés en prod ; logs WARN en prod.
- [ ] Multipart : limites cohérentes (5 Mo fichier / 6 Mo requête), types autorisés, vérification magic bytes côté serveur.
- [ ] `AppProperties` : validation JWT secret ≥ 512 bits pour HS512, TTL cohérents, origines CORS.
- [ ] Tests : couverture des cas 401/403/IDOR, upload piégé (faux Content-Type), tri invalide, concurrence stock.

### 1.6 Matrice de risques de la revue (probabilité × impact)
Échelle 1–5 ; criticité = P × I (1–25), bandes : **Critique ≥ 16**, **Élevé 10–15**, **Modéré 5–9**, **Faible ≤ 4**.

| ID | Risque | P | I | Score | Niveau | Traitement | Priorité |
|---|---|---|---|---|---|---|---|
| R-01 | Fuite d'un secret / de la clé JWT → forge de tokens | 2 | 5 | 10 | Élevé | Rotation de clé, `kid`, coffre de secrets, scan | P1 |
| R-02 | Brute force / credential stuffing sur login | 4 | 3 | 12 | Élevé | Rate limiting, verrouillage, alerting | P1 |
| R-03 | Régression non détectée faute de CI/tests reproductibles | 4 | 3 | 12 | Élevé | CI + Testcontainers + qualité | P1 |
| R-04 | Perte de données (pas de sauvegarde testée) | 2 | 5 | 10 | Élevé | Sauvegardes, PITR, tests de restauration | P1 |
| R-05 | Indisponibilité / perte de fichiers en scale horizontal | 3 | 3 | 9 | Modéré | Stockage objet | P1 |
| R-06 | Double commande / double décrément de stock | 3 | 3 | 9 | Modéré | Idempotency-Key, contrainte | P2 |
| R-07 | Incapacité à investiguer (logs non structurés, pas de traces) | 3 | 3 | 9 | Modéré | Observabilité | P2 |
| R-08 | Abus/fuite via upload (fichier malveillant, orphelins) | 2 | 4 | 8 | Modéré | Magic bytes (fait), antivirus asynchrone, quotas, stockage objet | P2 |
| R-09 | Non-conformité RGPD (rétention des refresh tokens, logs, effacement) | 3 | 3 | 9 | Modéré | Purge, minimisation, registre, procédure d'effacement | P2 |
| R-10 | Absence de preuves d'audit (journal d'audit, ADR) | 3 | 2 | 6 | Modéré | Audit trail, ADR, preuves CI | P2 |

### 1.7 Plan d'action priorisé (exemple de restitution)
**Horizon 0–30 jours (quick wins, risque élevé)**
1. Pipeline CI minimal : `mvnw verify` + Testcontainers PostgreSQL 17 + scan secrets/SCA/SAST + build image non-root (`AR-01`).
2. Rate limiting login/inscription + alertes sur échecs (`AR-03`).
3. Rotation de clé JWT (`kid`, double clé) et coffre de secrets (`AR-02`).
4. Doc RPO/RTO + sauvegardes base et fichiers + premier test de restauration (`AR-12`).

**30–90 jours**
5. Observabilité : Micrometer/Prometheus, logs JSON, traces OTel, dashboards et 3 alertes SLO (`AR-05`).
6. Purge des refresh expirés (`AR-06`), idempotence des commandes (`AR-07`).
7. Journal d'audit append-only (`AR-09`).
8. Stockage objet S3/MinIO + réconciliation (`AR-04`), si multi-instances prévu.

**90–180 jours**
9. ADR + diagrammes générés + ArchUnit (`AR-10`).
10. Vérification e-mail/réinitialisation/MFA admin (`AR-14`).
11. Mesure et optimisation : projections DTO, cache référentiels, pagination curseur (`AR-11`).
12. Réflexion domaine : value objects/ports-adaptateurs ciblés (`AR-08`), revue de la révocation (`AR-13`).

**Critères de succès mesurables :**
- CI verte obligatoire sur `main` ; 100 % des PR avec tests ; temps de pipeline < 10 min.
- 0 vulnérabilité critique > 7 jours ; 0 secret dans le dépôt.
- p95 < 300 ms sur les endpoints de lecture principaux à charge cible ; taux d'erreur < 0,1 %.
- Restauration testée trimestriellement avec RTO/RPO mesurés ; 100 % des incidents avec post-mortem.
- 100 % des décisions structurantes avec ADR.

### 1.8 Exercice ATAM léger (5 scénarios de qualité)
| Scénario | Réponse de l'architecture actuelle | Risque / sensibilité | Recommandation |
|---|---|---|---|
| **S1** : un attaquant tente 10 000 logins/min depuis plusieurs IP | BCrypt ralentit chaque tentative mais rien ne limite le débit ; CPU saturé possible | **Risque élevé** (DoS + brute force) | Rate limiting distribué, verrouillage, files/quotas, WAF |
| **S2** : double clic sur « créer commande » | Deux commandes créées, stock décrémenté deux fois | **Risque** d'intégrité | Idempotency-Key + contrainte unique |
| **S3** : l'instance qui sert un téléchargement de fichier tombe | Fichier sur disque local de l'instance → indisponible depuis l'autre instance | **Sensibilité** au stockage local | Stockage objet + CDN/URL signées |
| **S4** : un changement de rôle doit être effectif immédiatement | Rechargement utilisateur à chaque requête → effectif immédiatement | Compromis assumé : 1 requête DB par requête HTTP | Cache court invalidé ou tokenVersion ; mesurer le coût |
| **S5** : la base primaire tombe | Aucun mécanisme décrit, pas de réplica/PITR documenté | **Risque critique** de continuité | Réplica, bascule, sauvegardes/PITR testés, RTO/RPO |

### 1.9 Architecture cible proposée (à 12–18 mois)
```text
Clients → CDN/WAF → API Gateway/Ingress (TLS, rate limit, en-têtes sécurité, CORS centralisé)
                      │
                      ▼
        demo-rest-api (stateless, N instances, Spring Boot 4 / Java 25, virtual threads si mesuré)
          ├── PostgreSQL 17 (primaire + réplica lecture, PITR, sauvegardes chiffrées)
          ├── Redis (cache référentiels/permissions, rate limit, éventuel tokenVersion)
          ├── Stockage objet S3/MinIO (fichiers, URL signées, lifecycle, antivirus)
          ├── Outbox/événements internes → broker (si notifications/audit asynchrones)
          └── Observabilité : OTel Collector → Tempo/Jaeger, Prometheus → Grafana, Loki/ELK (logs JSON)
CI/CD : build → tests Testcontainers → SAST/SCA/secrets → image signée + SBOM → staging → canary → prod
Gouvernance : ADR, C4 générés, ArchUnit, registre de dette, SLO et revues trimestrielles
```
**Principe** : rester un **monolithe modulaire** tant que l'équipe et les besoins ne justifient pas d'extraire (par ex. notifications, fichiers ou facturation). Chaque extraction éventuelle se fait par strangler, avec données propres et contrats explicites.

### 1.10 ADR à ajouter (exemples de titres)
- `ADR-001` : Monolithe Spring Boot modulaire plutôt que microservices pour le périmètre actuel.
- `ADR-002` : JWT d'accès court (15 min, HS512) + refresh opaque haché, rotation et détection de réutilisation.
- `ADR-003` : Flyway comme source de vérité du schéma, `ddl-auto=validate`.
- `ADR-004` : Erreurs normalisées RFC 9457 (ProblemDetail) avec code métier stable et `requestId`.
- `ADR-005` : `open-in-view=false` et mapping DTO dans la transaction ; pas d'entité exposée.
- `ADR-006` : Tri sur liste blanche et pagination bornée (anti-injection/erreur 500, stabilité du contrat).
- `ADR-007` : Stockage des fichiers sur disque local (dette assumée) → migration S3/MinIO planifiée.
- `ADR-008` : Rechargement utilisateur à chaque requête (sécurité > coût DB), avec mesure du coût.
- `ADR-009` : Rotation future de la clé JWT via `kid`.
- `ADR-010` : Journal d'audit append-only séparé des logs applicatifs.

---

## Cas 2 — Threat model STRIDE de `demo-rest-api`

### 2.1 Actifs, frontières de confiance et points d'entrée
**Actifs** : comptes et mots de passe (hachés BCrypt), access/refresh tokens, clés JWT, données clients (emails, éventuellement PII), commandes et stock, fichiers/images, rôles/permissions, configuration/secrets, disponibilité de l'API, logs.
**Frontières de confiance** :
1. Internet → reverse proxy/gateway (non défini dans le projet) → application.
2. Application → PostgreSQL (réseau interne).
3. Application → stockage fichiers local (même hôte).
4. Administrateur → consoles (Swagger désactivé en prod, Actuator réduit).
5. CI/CD et développeurs → dépôt/code (hors projet actuel, à traiter).
**Points d'entrée** : `/api/v1/auth/*` (public : login, refresh, inscription), endpoints protégés par JWT + permissions, `/api/v1/fichiers/**` (upload/download), Actuator, Swagger (dev).

### 2.2 Table STRIDE (menaces → contrôles existants → risque résiduel → recommandations)
| Catégorie | Scénario de menace | Contrôles existants | Risque résiduel | Recommandations |
|---|---|---|---|---|
| **S — Spoofing** | Vol de mot de passe ou credential stuffing → connexion | BCrypt, 401 générique, compte désactivé | Moyen | Rate limiting/verrouillage, MFA admin, détection d'anomalies, pas de distinction de messages |
| **S** | Vol/forge d'un access token (fuite de clé HS512, XSS, logs) | Signature HS512, issuer, expiration 15 min, rechargement utilisateur | Moyen | Rotation de clé `kid`, coffre de secrets, stockage client sûr (cookie HttpOnly/CSRF ou mémoire), en-têtes de sécurité, audit |
| **S** | Rejeu d'un refresh token volé | Stockage hash SHA-256, rotation, détection de réutilisation, révocation de toutes les sessions | Faible | Purge, alerting sur détections de réutilisation, liaison au client (device binding) optionnelle |
| **S** | Usurpation d'un service/administrateur via compte partagé | Comptes nominatifs, RBAC | Faible | Interdire les comptes partagés, MFA, revue des accès |
| **T — Tampering** | Modification d'une commande/prix/stock via requête forgée | Validation DTO, autorisation par permission, prix recalculé côté serveur, prix historisé | Faible | Tests d'autorisation par ressource, vérifier l'absence de mass assignment (rôle ignoré) |
| **T** | Élévation via inscription (`role=ADMIN`) | DTO d'inscription sans rôle, service force `LECTEUR` | Faible | Test dédié maintenant cette propriété |
| **T** | Modification du fichier uploadé / path traversal | Nom généré, répertoire dédié, contrôle du type par magic bytes | Faible à moyen | Vérifier la résolution de chemin (canonicalisation), stockage hors webroot, permissions, antivirus |
| **T** | Injection SQL/JPQL | Requêtes paramétrées Spring Data, Specifications, échappement LIKE | Faible | Revue des requêtes natives, tests, pas de concaténation |
| **T** | Altération des dépendances/artefacts | Aucun (pas de CI) | Élevé | SCA, lockfile, registre de confiance, signature/SBOM, revue des dépendances |
| **R — Repudiation** | Un admin conteste avoir désactivé un compte ou changé un rôle | Logs applicatifs avec requestId (WARN/INFO), pas de journal d'audit dédié | **Élevé pour l'audit** | Journal d'audit immuable (qui, quoi, quand, avant/après, requestId, IP), horloge fiable/UTC, rétention, accès restreint |
| **R** | Un utilisateur conteste une commande | Enregistrement commande, timestamps, audit Spring Data (`createdBy`), X-Request-Id | Moyen | Audit trail des actions sensibles, logs conservés, corrélation |
| **I — Information disclosure** | Fuite de données via réponses d'erreur | ProblemDetail sans stacktrace, messages génériques 401/403, `server.error.include-*=never` | Faible | Vérifier tous les handlers (500 génériques), tester les fuites (actuator/env, heapdump) |
| **I** | Exposition Swagger/Actuator en prod | Swagger off en prod, Actuator health seul, `show-details=never` | Faible | Vérifier le profil prod effectif, réseau (management port séparé/CIDR), pas de `/actuator/env` |
| **I** | Fuite de secrets dans le dépôt, les logs ou les images | `.env` ignoré, `.env.example`, patterns de log sans token | Moyen | Secret scanning, rotation de la clé JWT, coffre/Vault, CI, vérifier l'historique Git |
| **I** | PII dans les logs/URLs/erreurs | Logs applicatifs, pas de PII volontaire | Moyen | Règles de log, masquage, revue, politique de rétention, DPA |
| **I** | Images/ fichiers servis avec un type dangereux (XSS via SVG/HTML) | Whitelist JPEG/PNG/GIF/WEBP + magic bytes, `Content-Disposition` | Faible | `X-Content-Type-Options: nosniff`, CSP, téléchargement forcé si besoin |
| **I** | Énumération de ressources via IDs séquentiels | Autorisation par permission ; pas de contrôle de propriétaire pour les clients | Moyen | Vérifier les règles d'accès par ressource (IDOR) ; UUID/ULID si exposition publique, ou autorisation systématique |
| **D — Denial of service** | Brute force login → CPU (BCrypt) + lockout | BCrypt coûteux, pas de rate limiting | **Élevé** | Rate limiting par IP/compte, quotas, WAF, verrouillage temporaire, CAPTCHA adaptatif, protection proxy |
| **D** | Upload massif/illimité → disque plein | 5 Mo max, 6 Mo requête, contrôle taille | Faible à moyen | Quotas par utilisateur, surveillance disque, stockage objet, antivirus, limite de concurrence |
| **D** | Requêtes coûteuses (grandes pages, recherches LIKE, tri) | Pagination bornée (1–100), tri whitelisté, index | Moyen | Rate limiting, cache, timeouts DB (`statement_timeout`), surveillance p95/p99, limite profondeur |
| **D** | Saturation des threads/DB par appels lents | Hikari pool borné (10), timeouts configurés | Moyen | Timeouts HTTP, limite de connexions, virtual threads si mesuré + pools DB, load shedding, autoscaling |
| **D** | Déni de service interne / boucle infinie | Non traité | Moyen | Chaos tests, limites CPU/mémoire, timeouts, supervision |
| **E — Elevation of privilege** | Un `LECTEUR` accède à une fonction `GESTIONNAIRE`/`ADMIN` | `@PreAuthorize` par permission, tests RBAC, autorités rechargées à chaque requête | Faible | Revue exhaustive des endpoints, tests automatisés par rôle, scan/couverture, règle par défaut deny |
| **E** | Un admin se supprime ou retire le dernier admin | Garde-fous auto-suppression/dernier admin, testés | Faible | Vérifier aussi la suppression via cascade/scripts, audit |
| **E** | Défaut d'autorisation sur un endpoint oublié | Règles explicites par méthode, `anyRequest` deny | Faible à moyen | Test de revue exhaustif (matrice endpoint × rôle), test avec token anonyme, désactivation des endpoints non voulus |
| **E** | Élévation via désérialisation / SpEL / Actuator | Jackson 3 typé, pas d'usage SpEL sur entrée utilisateur | Faible | Ne pas accepter de types polymorphes, ne pas exposer `loggers`/`env`/`gateway` |
| **E** | Compromission de la chaîne CI/CD → code malveillant en prod | Pas de CI actuellement | **Élevé (à venir)** | Durcissement CI (permissions, secrets OIDC, actions épinglées, revue, signature, provenance SLSA), séparation des rôles, protection des branches |

### 2.3 Top 5 des actions de sécurité issues du threat model
1. **Rate limiting et protection du login** (Spoofing + DoS) — P1.
2. **Journal d'audit immuable** (Repudiation) — P1 pour l'audit.
3. **Rotation de clé JWT et gestion des secrets** (Spoofing + Information disclosure) — P1.
4. **Sécurité de la chaîne CI/CD et des dépendances** (Tampering + Elevation) — P1.
5. **Revue exhaustive de l'autorisation par endpoint et tests d'IDOR** (Elevation + Information disclosure) — P1/P2.

---

## Cas 3 — Audit de sécurité de `demo-rest-api` (niveau auditeur senior)

### 3.1 Fiche de mission
| Élément | Contenu |
|---|---|
| **Objectif** | Évaluer la conception et l'efficacité des contrôles de sécurité de l'API par rapport à OWASP ASVS niveau 2 (cible) et aux bonnes pratiques internes |
| **Périmètre** | Code applicatif, configuration des profils, dépendances, endpoints, tests automatisés, documentation ; **hors périmètre** : infrastructure de production (non fournie), CI/CD (non existant), poste client, sécurité physique |
| **Période** | Version courante du dépôt (revue statique et tests locaux) ; pas de test d'intrusion externe |
| **Critères** | OWASP ASVS L2, OWASP Top 10, politiques de sécurité internes types (moindre privilège, gestion des secrets, journalisation, protection des données), RGPD (principes de base) |
| **Méthode** | Revue documentaire, revue de code ciblée, revue de configuration, exécution des tests, tests manuels sur environnement local, entretien avec le développeur, analyse des dépendances |
| **Limites** | Pas de test en conditions réelles de production, pas de test de charge, pas de revue de l'infra, échantillon de code non exhaustif, résultats dépendants de la version auditée |
| **Équipe** | 1 auditeur (revue code/sécurité), relecture par un pair |

### 3.2 Programme de tests (extrait)
| Réf | Contrôle / exigence | Test | Preuve attendue | Résultat |
|---|---|---|---|---|
| A-01 | Politique de mot de passe robuste | Revue du validateur + tests | Code, tests, essais | Conforme (8–72, minuscule/majuscule/chiffre ; vérifier la liste de mots de passe compromis en amélioration) |
| A-02 | Mots de passe stockés hachés (BCrypt) | Revue entité/seed + test base | Code, test `$2a$`, requête SQL | Conforme |
| A-03 | 401 générique sans énumération | Tester email inconnu / mauvais mot de passe | Réponses identiques, logs sans mot de passe | Conforme (tests existants) |
| A-04 | JWT : signature, issuer, expiration, algorithme | Revue du parseur + tests token altéré/expiré/malformé | Code, tests `AuthSecuriteIntegrationTest` | Conforme ; vérifier l'algorithme attendu et l'absence de `alg=none` ; amélioration : `kid`/rotation |
| A-05 | Access token court (15 min) | Revue config + test expiration | Config, test | Conforme |
| A-06 | Refresh token : aléa fort, hachage, rotation, réutilisation | Revue code + tests | Code, tests (hash SHA-256, révocation en masse) | Conforme ; **écart** : pas de purge des expirés |
| A-07 | Révocation des sessions au changement de mot de passe/désactivation | Revue + tests | Tests `UtilisateurIntegrationTest` | Conforme |
| A-08 | Rechargement utilisateur + autorités à chaque requête | Revue filtre + test changement de rôle | Code, test | Conforme |
| A-09 | RBAC : chaque endpoint protégé par permission | Revue systématique endpoint × permission + tests | Matrice, tests par rôle | Conforme (à confirmer exhaustivement) ; vérifier les endpoints d'admin et fichiers |
| A-10 | IDOR : accès à la ressource d'autrui | Tests manuels/relecture des services | Preuves de test | À confirmer : le modèle mono-utilisateur/gestionnaire peut limiter l'exposition ; vérifier règles par ressource |
| A-11 | Inscription : rôle forcé | Revue DTO/service + test | Code, test | Conforme |
| A-12 | Garde-fous admin (auto-suppression, dernier admin) | Revue + tests | Code, tests | Conforme |
| A-13 | Rate limiting / anti-brute-force | Revue filtre/gateway | Absence de mécanisme | **Écart** (majeur) |
| A-14 | CSRF | Revue config : API stateless sans cookie d'auth | Config, justification | Conforme dans le contexte ; à revoir si refresh en cookie |
| A-15 | CORS | Revue `CorsConfigurationSource` + tests | Code, tests, en-têtes | Conforme (origines explicites, credentials=false) |
| A-16 | En-têtes de sécurité | Inspection des réponses | Captures/en-têtes | À confirmer (Spring Security par défaut ; HSTS/CSP à porter par le proxy) |
| A-17 | Validation des entrées | Revue DTO + tests de validation | Code, tests | Conforme ; vérifier les tailles max et les listes |
| A-18 | Injections SQL/JPQL | Revue des requêtes + tests | Code | Conforme (paramétré, échappement LIKE) |
| A-19 | Upload : taille, type réel, nom, stockage | Revue + tests (faux Content-Type) | Code, tests, essai | Conforme sur le type/taille ; **amélioration** : antivirus, stockage objet, quotas |
| A-20 | Téléchargement : `Content-Disposition`, `nosniff`, type | Revue + essai | En-têtes | Conforme/à vérifier |
| A-21 | Erreurs sans fuite technique | Revue handler + test 500 | Code, test JSON | Conforme |
| A-22 | Actuator/Swagger en prod | Revue profils + test profil prod | Config, captures | Conforme (health seul, Swagger off) ; vérifier l'accès réseau |
| A-23 | Secrets | Recherche dans le dépôt et l'historique | Scan, résultats | À confirmer ; **amélioration** : secret scanning CI, coffre |
| A-24 | Dépendances vulnérables | Analyse SCA (`dependency-check`/Trivy/Grype/Snyk) | Rapport, versions | **À faire** — pas de preuve à date ; versions récentes mais bibliothèques hors BOM (JJWT 0.13.0, springdoc 3.2.1) à suivre |
| A-25 | Journalisation des événements de sécurité | Revue config log + tests | Code | Partielle : logs applicatifs avec requestId, pas de journal d'audit dédié ni d'alerting → **écart** |
| A-26 | Protection des données (RGPD de base) | Revue modèle, rétention, logs, suppression | Code, docs | Partielle : pas de purge refresh, pas de politique de rétention documentée, pas de registre/AIPD → **écart** |
| A-27 | Sécurité de la chaîne CI/CD | Revue | — | **Écart** : pas de pipeline (hors périmètre immédiat mais risque majeur) |
| A-28 | Sauvegardes et restauration | Entretien/documentation | — | **Écart** : non documenté |
| A-29 | Tests de sécurité automatisés | Revue suite de tests | 15 tests auth + tests RBAC | Conforme, à étendre (IDOR, upload, CORS, rate limit) |
| A-30 | Documentation sécurité | Revue `docs/securite.md` | Document | Conforme, très bonne base |

### 3.3 Constats d'audit (format 5C)

**F-01 — Absence de limitation de débit sur les endpoints d'authentification**
- **Condition** : les endpoints `/api/v1/auth/connexion` et `/api/v1/auth/inscription` acceptent un nombre illimité de requêtes par IP ou par compte ; aucune trace de rate limiting dans le code ou la configuration (vérifié le [date] sur la version [commit]).
- **Critère** : OWASP ASVS V2 (anti-automation / protection contre le brute force) ; bonne pratique de sécurité des API ; politique interne de protection des comptes.
- **Cause** : non implémenté ; le projet est une API de référence sans gateway.
- **Effet / risque** : brute force et credential stuffing, déni de service par coût BCrypt, énumération de comptes par timing ; **risque élevé (P=4, I=3, score 12)**.
- **Recommandation** : mettre en place un rate limiting par IP et par compte (Bucket4j + Redis ou filtre au niveau gateway), un backoff progressif et un verrouillage temporaire après N échecs, des alertes sur pics ; conserver les réponses 401 génériques. Tester la montée en charge et l'effet sur les utilisateurs légitimes.

**F-02 — Absence de journal d'audit des actions sensibles**
- **Condition** : les actions d'administration (création/modification/suppression d'utilisateurs, rôles, permissions, changement de mot de passe, désactivation) sont journalisées dans les logs applicatifs (SLF4J, MDC `traceId`) mais il n'existe pas de journal d'audit dédié, immuable, conservé et interrogeable ; aucun événement d'audit structuré n'est produit (vérifié le [date]).
- **Critère** : ISO/IEC 27001:2022 Annexe A 8.15 (journalisation), 8.16 (surveillance), politique interne de traçabilité ; bonnes pratiques d'audit trail.
- **Cause** : absence de conception d'audit trail ; les logs applicatifs servent de journal technique.
- **Effet / risque** : impossibilité de reconstituer de manière fiable qui a fait quoi, contestation possible, investigation difficile, non-conformité en audit ; **risque élevé (P=3, I=4, score 12)**.
- **Recommandation** : produire des événements d'audit structurés (acteur, action, ressource, résultat, horodatage UTC, requestId, IP, valeurs avant/après pertinentes sans secrets), les stocker dans un magasin append-only à accès restreint (table dédiée, SIEM, stockage immuable), définir la rétention et les requêtes types, ajouter des tests et un dashboard.

**F-03 — Clé de signature JWT unique sans mécanisme de rotation**
- **Condition** : la configuration repose sur une seule clé symétrique HS512 (`app.jwt.secret` / variable d'environnement) ; il n'y a pas de `kid`, ni de support de plusieurs clés, ni de procédure de rotation documentée.
- **Critère** : bonne pratique de gestion des clés cryptographiques (cycle de vie, rotation), ISO 27001 A.8.24 ; OWASP ASVS sur la gestion des secrets.
- **Cause** : simplicité du monolithe ; non encore traité.
- **Effet / risque** : en cas de fuite de la clé, forge de tokens pour tout utilisateur jusqu'à changement manuel (qui invalide toutes les sessions) ; absence de procédure d'urgence testée ; **risque élevé (P=2, I=5, score 10)**.
- **Recommandation** : ajouter `kid` au header, accepter une clé courante et une clé précédente pendant la fenêtre de transition, documenter et tester la rotation ; stocker la clé dans un coffre (Vault/KMS) et restreindre les accès ; à terme, envisager RS256/ES256 + JWKS si plusieurs vérificateurs.

**F-04 — Absence de preuve de gestion des vulnérabilités des dépendances**
- **Condition** : aucun rapport d'analyse des dépendances (SCA) n'a été fourni pour la version auditée ; le projet n'a pas de pipeline automatisé ; certaines bibliothèques sont hors BOM Spring Boot (JJWT 0.13.0, springdoc 3.2.1, Maven wrapper 3.10.3) et doivent être suivies.
- **Critère** : OWASP ASVS V14 (configuration/ dépendances), NIST SSDF, politique interne de gestion des vulnérabilités.
- **Cause** : pas de CI, pas d'outil SCA.
- **Effet / risque** : exploitation de vulnérabilités connues (CVE) sans détection, délai de remédiation non maîtrisé ; **risque élevé (P=3, I=4, score 12)**.
- **Recommandation** : intégrer OWASP Dependency-Check/Trivy/Snyk au build, produire un SBOM, définir des seuils bloquants (critique/haute), un SLA de remédiation (critique < 7 j, haute < 30 j), une revue mensuelle des versions et Dependabot/Renovate.

**F-05 — Politique de rétention des refresh tokens non mise en œuvre**
- **Condition** : les refresh tokens expirés ou révoqués restent en base sans purge automatisée identifiée.
- **Critère** : RGPD article 5.1.e (limitation de la conservation), bonne pratique de minimisation.
- **Cause** : fonctionnalité non développée.
- **Effet / risque** : croissance inutile de la table, conservation de données au-delà du nécessaire, coût et risque de fuite accru ; **risque modéré (P=3, I=3, score 9)**.
- **Recommandation** : job planifié de purge (expirés depuis X jours), index sur expiration, métrique et alerte, documentation de la durée de conservation dans le registre RGPD.

**F-06 — Absence de pipeline CI/CD et de contrôles de sécurité de la chaîne d'approvisionnement**
- **Condition** : pas de configuration de CI/CD versionnée, pas de scan SAST/SCA/secrets, pas de build d'image ni de signature d'artefacts ; les tests requièrent un PostgreSQL local.
- **Critère** : NIST SSDF, SLSA (niveau de base), ISO 27001 A.8.25–8.32 (développement sécurisé et chaîne d'approvisionnement), politique interne.
- **Cause** : projet de référence sans infrastructure de livraison.
- **Effet / risque** : régressions, secrets commités, dépendances compromises, artefacts non traçables ; **risque élevé (P=4, I=4, score 16 — critique)**.
- **Recommandation** : pipeline CI avec build reproductible, tests Testcontainers, SAST/SCA/secrets/IaC, build image non-root scannée, SBOM, signature, provenance, protection des branches et approbation pour la production ; preuves conservées.

**F-07 — Sauvegardes et restauration non documentées**
- **Condition** : aucune procédure documentée de sauvegarde/restauration de la base et des fichiers ; pas de preuve de test de restauration.
- **Critère** : ISO 22301/27001 A.8.13 (sauvegardes), bonne pratique de continuité.
- **Cause** : hors périmètre du développement applicatif.
- **Effet / risque** : perte de données irréversible, RTO/RPO inconnus, incapacité à redémarrer après sinistre ; **risque élevé (P=2, I=5, score 10)**.
- **Recommandation** : définir RTO/RPO, sauvegardes chiffrées (base + fichiers) avec PITR, séparation des comptes, test de restauration périodique avec compte rendu, alertes sur échec.

**F-08 — Observabilité et détection insuffisantes**
- **Condition** : `X-Request-Id` et MDC `traceId` existent, Actuator expose `health`/`info` ; pas de métriques Prometheus, pas de traces, pas de logs structurés JSON, pas d'alertes, pas de SLO.
- **Critère** : ISO 27001 A.8.15/8.16, bonnes pratiques d'exploitation et de détection.
- **Cause** : projet centré sur l'API ; observabilité non outillée.
- **Effet / risque** : détection tardive des incidents et attaques, MTTR élevé, absence de preuve d'exploitation ; **risque modéré (P=3, I=3, score 9)**.
- **Recommandation** : Micrometer/Prometheus/Grafana, logs JSON (sans PII), traces OTel, dashboards RED/USE, SLO + alertes burn-rate, alertes sécurité (échecs de login, 401/403 anormaux, 5xx, latence).

**Synthèse des constats**
| Réf | Constat | Criticité | Priorité |
|---|---|---|---|
| F-06 | Pas de CI/CD ni sécurité chaîne d'approvisionnement | **Critique** | P1 |
| F-01 | Pas de rate limiting login/inscription | Élevé | P1 |
| F-02 | Pas de journal d'audit | Élevé | P1 |
| F-03 | Clé JWT unique sans rotation | Élevé | P1 |
| F-04 | Gestion des vulnérabilités dépendances non prouvée | Élevé | P1 |
| F-07 | Sauvegardes/restauration non documentées | Élevé | P1 |
| F-05 | Rétention refresh tokens non appliquée | Modéré | P2 |
| F-08 | Observabilité/détection insuffisantes | Modéré | P2 |

**Points forts relevés** : conception JWT/refresh solide et testée, RBAC fin, garde-fous admin, erreurs RFC 9457 sans fuite, validation/upload par magic bytes, tri en liste blanche, `open-in-view=false`, Flyway + validate, 68 tests dont scénarios sécurité, documentation de sécurité complète, profils prod durcis (Swagger/seed off, Actuator minimal), `X-Request-Id`.

**Opinion d'audit (exemple)** : *« Partiellement satisfaisant — les contrôles applicatifs cœur (authentification, autorisation, gestion des erreurs, validation) sont globalement bien conçus et testés ; le niveau d'assurance est toutefois limité par l'absence de contrôles d'exploitation et de chaîne de livraison (CI/CD, gestion des vulnérabilités, sauvegardes, journalisation d'audit, rate limiting). Les risques critiques et élevés doivent être traités avant une mise en production à grande échelle. »*

**Réponse de la direction (exemple)** : plan d'action sur 90 jours, acceptation temporaire du risque sur `F-03` avec surveillance renforcée en attendant la rotation, budget CI alloué, responsable sécurité désigné, revue trimestrielle des constats ouverts.

### 3.4 Tests manuels proposés (à exécuter sur un environnement local)
1. **Auth** : mauvais mot de passe × N (observer absence de blocage) ; email inexistant vs mauvais mot de passe (comparer corps, code, timing) ; token expiré, signature altérée, `alg=none`, token d'un autre issuer, token sans `sub`, token d'un compte désactivé.
2. **Autorisation** : appeler chaque endpoint avec un token LECTEUR, GESTIONNAIRE, ADMIN, sans token ; tenter une élévation de rôle via l'inscription ; tenter d'accéder/modifier la ressource d'un autre client si le modèle le permet (IDOR).
3. **Refresh** : utiliser deux fois le même refresh (vérifier révocation en masse + 401), vérifier la révocation après changement de mot de passe/désactivation, tester un refresh expiré, un refresh aléatoire.
4. **Upload** : envoyer un `.html` ou `.svg` renommé en `.png` (doit être rejeté par magic bytes), dépasser 5 Mo (413), nom de fichier avec `../`, télécharger et inspecter `Content-Disposition`/`Content-Type`, tester l'orphelin après échec métier.
5. **Erreurs** : provoquer un 500 (si possible), vérifier l'absence de stacktrace ; vérifier `X-Request-Id` en réponse et dans les logs ; `ProblemDetail` conforme (`application/problem+json`).
6. **CORS** : préflight depuis une origine autorisée et non autorisée, vérifier les en-têtes, l'absence de wildcard avec credentials.
7. **Config** : démarrer avec le profil `prod`, vérifier Swagger/seed/Actuator, logs, `show-sql`, stacktrace ; vérifier l'absence de secrets dans le dépôt et l'historique.
8. **Tri/pagination** : `sort=champInterne`, `sort=prix,desc`, `size=1000`, `page=-1` → 400 propre, pas de 500 ni de fuite de nom de colonne.
9. **Actuator** : `/actuator/env`, `/actuator/heapdump`, `/actuator/threaddump`, `/actuator/beans` → 404 en prod.
10. **Dépendances** : SCA, versions, CVE connues, licences.

### 3.5 Plan de remédiation (revue par le management)
| Constat | Action | Responsable | Échéance | Preuve de clôture |
|---|---|---|---|---|
| F-06 | CI GitHub Actions/GitLab : tests Testcontainers, SAST/SCA/secrets, image non-root scannée, SBOM | Dev + DevOps | 30 j | Pipeline vert, rapport de scan, image signée |
| F-01 | Rate limiting login/inscription + verrouillage + alertes | Dev | 15 j | Code, tests de charge, capture d'alerte |
| F-02 | Journal d'audit append-only + rétention + requêtes types | Dev | 45 j | Table/événements, test d'écriture, capture de requête |
| F-03 | Rotation de clé `kid` + procédure testée + coffre | Dev + Sécu | 45 j | Code, procédure, test de rotation |
| F-04 | SCA automatisé + seuils + SLA + SBOM | Dev | 30 j | Rapport SCA, politique de remédiation |
| F-07 | Sauvegardes chiffrées + PITR + test de restauration | DevOps | 60 j | Compte rendu de restauration, RTO/RPO mesurés |
| F-05 | Purge des refresh tokens + métrique | Dev | 60 j | Job, test, dashboard |
| F-08 | Micrometer/Prometheus + logs JSON + alertes | Dev + DevOps | 90 j | Dashboards, alertes, SLO |

---

## Cas 4 — Construire un programme d'audit annuel (exemple d'entreprise)

### 4.1 Contexte
Entreprise SaaS de 250 personnes, 12 millions d'euros de chiffre d'affaires, 5 équipes produit, 120 microservices et une application monolithe en migration cloud, données clients hébergées dans l'UE, exigence de certification ISO 27001 dans 9 mois, clients grands comptes demandant des SOC 2.

### 4.2 Étape 1 — Univers d'audit et évaluation des risques
Lister les processus et systèmes audités (applications critiques, infrastructures cloud, sécurité, données/RGPD, fournisseurs, RH/IT, continuité, développement, administration des accès) ; évaluer chaque objet selon : criticité métier, exposition externe, montant/volume, changements récents, historique d'incidents, résultats d'audits précédents, obligations réglementaires, dépendances fournisseurs, maturité des contrôles. Résultat : matrice de risques et cotation (élevé/moyen/faible).

### 4.3 Étape 2 — Plan annuel (exemple)
| Trimestre | Mission | Objectif | Risque couvert | Effort (j) | Référentiel |
|---|---|---|---|---|---|
| T1 | Gestion des accès et des identités (IAM) | Vérifier provisioning, MFA, revues, départs | Accès non autorisé / comptes orphelins | 15 | ISO A.5.15–5.18, 8.2 |
| T1 | Sécurité de la chaîne CI/CD et gestion des vulnérabilités | Vérifier pipeline, secrets, SAST/SCA, patch SLA | Compromission chaîne d'approvisionnement | 12 | NIST SSDF, SLSA, ISO A.8.25–8.32 |
| T2 | Sécurité applicative des 3 applications critiques | Revue ASVS L2, tests d'autorisation, IDOR | Fuite de données, prise de contrôle | 25 | OWASP ASVS, Top 10 |
| T2 | Sauvegardes, continuité et PRA | Tester restauration et bascule | Perte de données, indisponibilité | 10 | ISO 22301, A.8.13 |
| T3 | RGPD et protection des données | Registre, droits, DPA, transferts, rétention | Non-conformité, sanction | 15 | RGPD |
| T3 | Fournisseurs critiques et cloud | Due diligence, SOC 2/ISO, configuration, sortie | Dépendance, violation chez le tiers | 12 | ISO A.5.19–5.23 |
| T4 | Gestion des incidents et des changements | Tester le processus de bout en bout | Récurrence, changements non maîtrisés | 12 | ITIL, ISO A.5.24–5.26, A.8.32 |
| T4 | Audit de suivi et préparation certification | Vérifier clôture, gap assessment ISO 27001 | Échec de certification | 10 | ISO 27001 |
| Permanent | Suivi des recommandations, reporting comité | Tableau de bord, escalade | Constats non soldés | 2 j/mois | — |

**Ressources** : 3 auditeurs (dont 1 sécurité technique), 1 data/RGPD, co-sourcing externe pour la certification et les tests d'intrusion ; budget outils (scan, GRC, SIEM).
**Parties prenantes** : comité d'audit (direction), RSSI, DPO, CTO, responsables d'équipes, propriétaires de risques.
**Livrables** : programme d'audit validé, lettres de mission, rapports, synthèse comité (1 page), registre des constats et plans d'action, tableau de bord KRI.
**Indicateurs du programme** : % du plan réalisé, couverture des risques élevés, nb de constats critiques/élevés ouverts, % clôturés dans les délais, ancienneté moyenne, taux de récidive, satisfaction des parties prenantes.

### 4.4 Étape 3 — Calendrier type d'une mission (4 semaines)
| Semaine | Activités |
|---|---|
| S1 | Cadrage, périmètre, critères, demande de documents, plan de mission, réunion d'ouverture |
| S2 | Walkthroughs, entretiens, inspection, collecte de preuves, tests sur échantillon, dossier d'audit |
| S3 | Analyse, rédaction des constats, revue par le responsable de mission, contradiction avec les audités |
| S4 | Rapport provisoire, réunion de clôture, réponses management, rapport final, présentation au comité, plan de suivi |

### 4.5 Étape 4 — Reporting au comité d'audit (synthèse 1 page)
- **Opinion globale** et évolution vs trimestre précédent.
- **Top 5 des risques** avec criticité, tendance, échéance.
- **Constats critiques/élevés ouverts** : ancienneté, propriétaire, retard éventuel, escalade.
- **Activité du trimestre** : missions réalisées, couverture, ressources.
- **Décisions demandées** : arbitrages, budgets, acceptations de risque, priorités.
- **Indicateurs** : clôtures dans les délais, récidive, couverture, incidents marquants.

---

## Cas 5 — Matrice de risques et acceptation (exemple)

### 5.1 Échelle
| Niveau | Probabilité | Impact |
|---|---|---|
| 5 | Quasi certain (mensuel) | Critique : arrêt de l'activité, amende, fuite massive |
| 4 | Probable (annuel) | Majeur : perte financière significative, incident client |
| 3 | Possible (1–3 ans) | Modéré : dégradation, remédiation coûteuse |
| 2 | Peu probable | Mineur : impact local |
| 1 | Rare | Négligeable |

### 5.2 Matrice (P × I) et exemples
| | I=1 | I=2 | I=3 | I=4 | I=5 |
|---|---|---|---|---|---|
| **P=5** | 5 | 10 | 15 | 20 | 25 |
| **P=4** | 4 | 8 | 12 | 16 | 20 |
| **P=3** | 3 | 6 | 9 | 12 | 15 |
| **P=2** | 2 | 4 | 6 | 8 | 10 |
| **P=1** | 1 | 2 | 3 | 4 | 5 |

Bandes : **Critique ≥ 16** (rouge, action immédiate, direction), **Élevé 10–15** (orange, plan < 30–90 j), **Modéré 5–9** (jaune, plan < 6 mois), **Faible ≤ 4** (vert, accepter/surveiller).

**Exemple — registre de risques `demo-rest-api` :**
| ID | Risque | P | I | Score | Niveau | Réponse | Propriétaire | Échéance |
|---|---|---|---|---|---|---|---|---|
| R1 | Credential stuffing / brute force sur login | 4 | 3 | 12 | Élevé | Réduire (rate limit) | Dev lead | 30 j |
| R2 | Fuite de la clé JWT | 2 | 5 | 10 | Élevé | Réduire (rotation, coffre) | Sécu | 45 j |
| R3 | Perte de données (pas de sauvegarde testée) | 2 | 5 | 10 | Élevé | Réduire (sauvegardes, PITR) | DevOps | 60 j |
| R4 | Double commande / survente | 3 | 3 | 9 | Modéré | Réduire (idempotence) | Dev lead | 90 j |
| R5 | Indisponibilité en scale (fichiers locaux) | 3 | 3 | 9 | Modéré | Réduire (S3) | Archi | 90 j |
| R6 | Non-conformité RGPD (rétention) | 3 | 3 | 9 | Modéré | Réduire (purge) | DPO/Dev | 60 j |
| R7 | Dépendance critique CVE | 3 | 4 | 12 | Élevé | Réduire (SCA/SLA) | DevSecOps | 30 j |

**Acceptation formelle** : décision écrite du propriétaire du risque / direction (qui, quoi, pourquoi, durée, mesures compensatoires, date de réexamen). L'auditeur vérifie que l'acceptation est valide mais ne l'accorde pas lui-même.

---

## Cas 6 — Due diligence technique d'un fournisseur SaaS ou d'une cible d'acquisition

### 6.1 Grille de due diligence (fournisseur SaaS critique)
- **Sécurité et certifications** : ISO 27001, SOC 2 Type II (lire période, périmètre, exceptions, CUEC), pentest récent et lettre d'attestation, chiffrement (transit/repos, gestion des clés), segmentation, journalisation, gestion des vulnérabilités, réponse à incident et notification contractuelle, tests de restauration.
- **Données et conformité** : DPA, sous-traitants ultérieurs, localisation/résidence, transferts hors UE, rétention, droit à l'effacement, portabilité, propriété des données, IA/entraînement sur les données clients (oui/non, clauses).
- **Contrat** : SLA (disponibilité, RTO/RPO, crédits), obligations de sécurité, notification de violation (délai), droit d'audit, réversibilité/exit plan (formats, délais, coûts, suppression certifiée), assurances, limitation de responsabilité, résiliation.
- **Risque de concentration** : dépendance à un fournisseur unique, fournisseurs de rang 2 (cloud, IA), santé financière, continuité.
- **Sécurité de l'intégration** : SSO/OIDC/SAML, provisioning SCIM, MFA, rôles, journalisation exportable (SIEM), API sécurisée, webhooks signés, IP allowlist, taux/quotas.
- **Réversibilité testée** : export complet des données, documentation, migration.

### 6.2 Grille de due diligence d'une cible d'acquisition (tech)
- **Architecture et dette** : cartographie, dépendances, services critiques, ADR, dette technique quantifiée, coûts d'infrastructure.
- **Qualité et tests** : couverture mesurée, CI/CD, taux d'échec des changements, incidents, MTTR, post-mortems, sécurité du pipeline.
- **Sécurité** : vulnérabilités ouvertes, secrets exposés, conformité (ISO/SOC2/RGPD/PCI), accès, journalisation, réponse à incident, historiquement incidents.
- **Équipe et connaissance** : key people, bus factor, documentation, dépendance à des prestataires, turnover, compétences, culture d'ingénierie.
- **Coûts et contrats** : licences, cloud, engagements, fournisseurs, dettes contractuelles, coûts de remise à niveau.
- **Feuille de route d'intégration** : synergies, risques de migration, plan à 100 jours, quick wins, coûts de remédiation.

### 6.3 Exemple de synthèse (extrait)
> **Constats** : architecture bien documentée et sécurisée sur le cœur applicatif ; absence de CI/CD et de scans de dépendances → risque critique ; dépendance à une seule clé JWT sans rotation → risque élevé ; pas de journal d'audit ; équipe de 4 personnes dont 1 seul expert du domaine → bus factor critique.
> **Recommandations** : conditionner l'opération à un plan de remédiation à 90 jours (CI/CD, rotation de clés, audit trail), sécuriser contractuellement la rétention des talents clés, provisionner un budget de remise à niveau ; valorisation ajustée du coût de remédiation.

---

## Cas 7 — Scénarios d'audit / incidents à traiter à l'oral

### Scénario A — Fuite de secret dans le dépôt Git
**Contexte** : un développeur a poussé par erreur une clé AWS et un secret JWT dans un dépôt public ; le commit date de 3 semaines.
**Démarche attendue :**
1. **Confirmer et qualifier** : chercher le secret dans l'historique (pas seulement HEAD), identifier la portée (droits de la clé, environnements), vérifier les logs d'utilisation de la clé (CloudTrail) pour détecter une exploitation, date d'exposition, dépôt public/privé, forks/clones.
2. **Contenir** : révoquer/rotationner la clé immédiatement, invalider les sessions/tokens émis si le secret JWT est concerné, restreindre, activer les alertes.
3. **Éradiquer** : retirer le secret du code, utiliser un coffre de secrets, nettoyer l'historique (BFG/filter-repo) si nécessaire et faire réécrire les clones ; considérer que tout secret exposé est compromis même après nettoyage.
4. **Investiguer** : accès non autorisés, données exfiltrées, durée d'exposition, impact RGPD (notification 72 h si données personnelles concernées).
5. **Corriger durablement** : secret scanning pré-commit et CI, permissions minimales, pas de clés longue durée (rôles/OIDC), revue, formation, procédure de réponse.
6. **Documenter** : constat d'audit / post-mortem, actions, suivi.
**Erreur à éviter** : supprimer le commit et considérer que c'est réglé ; ne pas vérifier l'historique ni l'utilisation réelle de la clé.

### Scénario B — Audit d'une migration cloud en cours
**Contexte** : migration d'applications d'un datacenter vers AWS ; coexistence pendant 12 mois ; exigences de résidence UE et de continuité.
- **Périmètre** : double environnement, identités (SSO, rôles, fédération), réseau (VPN/Interconnect, segmentation), données (réplication, chiffrement, copie hors UE ?), journaux (centralisation, conservation), coûts, contrats, sécurité de la migration, plan de bascule et de rollback.
- **Risques classiques** : rôles IAM trop permissifs, buckets/stockages exposés, absence de MFA sur les comptes cloud, secrets dans les scripts de migration, logs non activés, perte de traçabilité pendant la transition, accès fournisseur, données résiduelles dans l'ancien environnement, coûts non maîtrisés.
- **Tests** : revue de configuration (CIS), échantillon IAM, logs d'audit CloudTrail, test d'accès cross-account, revue des flux réseau, restauration, contrôle des copies de données, vérification des clauses de résidence.
- **Recommandations** : landing zone sécurisée, IAM minimal + MFA + rôles, journalisation centralisée, CSPM, gates de migration (sécurité/coût/exploitation), critères de décommissionnement, plan de sortie.

### Scénario C — Gap assessment avant certification ISO 27001
**Démarche** :
1. **Périmètre du SMSI** : activités, sites, systèmes, interfaces, dépendances (cloud, sous-traitants).
2. **Analyse des écarts** : lire la politique, l'analyse de risques, la déclaration d'applicabilité (SoA), les procédures, les preuves d'application ; comparer aux exigences ISO 27001 (4–10) et à l'Annexe A.
3. **Prioriser** : risques majeurs d'abord (gouvernance, analyse de risques, accès, fournisseurs, incidents, continuité, développement sécurisé, conformité légale).
4. **Tester l'efficacité** sur échantillon (pas seulement la documentation) : revues d'accès, changements, incidents, sauvegardes, sensibilisation.
5. **Livrables** : rapport de gap, feuille de route (quick wins < 30 j, 30–90 j, 90–180 j), plan de pré-audit blanc, indicateurs.
**Piège** : produire 50 politiques sans preuve d'application → l'auditeur de certification teste l'efficacité, pas la bibliothèque de documents.

### Scénario D — Demande d'effacement RGPD dans un système avec sauvegardes, audit et microservices
**Contexte** : un client demande la suppression de ses données ; le système a des sauvegardes, des logs, un entrepôt analytique, des événements Kafka et une obligation de conservation comptable.
**Démarche :**
1. **Vérifier l'identité** du demandeur, la base légale et l'étendue (client, commandes, fichiers, logs, analytics, sauvegardes, sous-traitants).
2. **Cartographier la donnée** (lineage) et les rétentions obligatoires (facturation : conservation légale) ; distinguer suppression et anonymisation.
3. **Exécuter** : suppression/anonymisation dans le système source, propagation via événements/outbox aux projections, suppression des fichiers, purge des caches, suppression des données de test si présentes, instruction aux sous-traitants (DPA), documentation.
4. **Sauvegardes** : suppression immédiate impossible sans casser le RPO ; s'engager à ne pas restaurer les données sauf sinistre, et appliquer un processus de « re-suppression » après restauration (ou crypto-shredding) ; documenter la durée résiduelle et la justification.
5. **Audit/logs** : conserver la preuve de la demande et de l'exécution (anonymisée), ne pas conserver les données supprimées dans les logs.
6. **Répondre dans le délai** (1 mois), tracer, tester le processus.
**Piège** : répondre « c'est supprimé de la base » alors que les analytics, les sauvegardes, les logs et le broker contiennent encore les données.

### Scénario E — Audit post-incident (ransomware / intrusion)
- **Préservation** : isoler sans détruire les preuves (mémoire, disques, logs), chaîne de possession, horodatage.
- **Reconstitution** : vecteur d'entrée (phishing, VPN non patché, compte compromis, dépendance), latéralisation, élévation, exfiltration éventuelle, chiffrement, détection et délai de réaction.
- **Contrôles** : MFA, segmentation, EDR, sauvegardes immuables, tests de restauration, gestion des correctifs, sensibilisation, moindre privilège, journalisation, détection.
- **Conformité** : notification RGPD 72 h si données personnelles, NIS2/DORA selon secteur, communication, autorités, assurance.
- **Rapport** : chronologie, causes racines, impact, actions correctives priorisées, suivi.
- **Piège** : blâmer les utilisateurs au lieu de traiter les causes systémiques (contrôles absents, segmentation insuffisante, sauvegardes non isolées).

### Scénario F — Audit d'un legacy non documenté
**Contexte** : application critique de 15 ans, un seul développeur historique parti, pas de tests, pas de documentation, base Oracle, déploiements manuels.
**Démarche :**
1. **Cartographier** : interviews, logs, code, schéma DB, flux entrants/sortants, dépendances, utilisateurs, criticité métier, contrats.
2. **Évaluer les risques** : accès, secrets, sauvegardes, dépendances obsolètes non supportées, absence de séparation des environnements, changements non tracés, bus factor, conformité.
3. **Sécuriser immédiatement** : sauvegardes et restauration testées, accès restreints, gel des changements non contrôlés, correctifs critiques, journalisation minimale, documentation d'urgence.
4. **Construire un plan** : tests de caractérisation autour des fonctions critiques, refactoring ciblé, strangler progressif, extraction des données, plan de sortie.
5. **Rapport** : risques, quick wins, feuille de route, coût, décision (maintenir, migrer, remplacer), propriétaire.
**Piège** : proposer une réécriture totale sans avoir sécurisé ni compris le système.

### Scénario G — Revue d'architecture de microservices avant mise à l'échelle
**Contexte** : 20 services, appels synchrones en chaîne pour une requête utilisateur (5 sauts), base partagée entre 3 services, déploiements coordonnés, Kafka utilisé pour les notifications.
**Constats typiques** : monolithe distribué, couplage temporel, latence cumulée, pannes en cascade, absence de contrats/versioning, pas de sagas/outbox, observabilité partielle, coûts Kubernetes.
**Recommandations** : consolider les frontières (fusionner les services trop couplés), sortir la base partagée (propriétaire unique, API/événements), réduire les chaînes synchrones (agrégation/BFF, async), timeouts/CB/retry/bulkhead, contrats et tests de contrat, outbox/idempotence, SLO par parcours, journalisation/traces distribuées, revue des coûts.

### Scénario H — Audit d'un usage de l'IA générative en entreprise
**Contexte** : des équipes utilisent ChatGPT/Copilot pour du code et du support client ; des données clients pourraient être collées dans les prompts.
**Démarche** : inventaire des outils et usages (shadow AI), classification des données, politique d'usage, outils approuvés avec SSO/DPA/rétention désactivée, formation, DLP/contrôles, journalisation des prompts (sans PII), évaluation des fournisseurs (SOC 2/ISO, localisation, entraînement sur les données), revue des risques (prompt injection, fuite, hallucination, propriété intellectuelle, biais), validation humaine pour les décisions sensibles, conformité AI Act le cas échéant, plan de sortie.

---

## Cas 8 — Exercices corrigés (architecte & auditeur)

### Exercice 1 — Calcul de risque et priorisation
**Énoncé** : quatre risques sont identifiés :
A. Fuite de données clients via API publique (P=3, I=5).
B. Indisponibilité 4 h par mois du site marketing (P=4, I=2).
C. Compte admin partagé utilisé par 5 personnes (P=3, I=4).
D. Absence de documentation d'architecture (P=4, I=1).
**Questions** : scores, niveaux, ordre de traitement, mesures.
**Corrigé** :
- A : 15 → **Élevé** (à la limite de critique) ; B : 8 → Modéré ; C : 12 → Élevé ; D : 4 → Faible.
- Ordre : A (15) > C (12) > B (8) > D (4). Mais **A et C sont liés** : un compte admin partagé aggrave la fuite de données → traiter C en premier (réduction rapide : comptes nominatifs + MFA) pour réduire aussi A ; accepter/surveiller D (documenter au fil de l'eau, pas prioritaire) ; B : améliorer la disponibilité si impact commercial > coût, sinon accepter.
- Mesures : A → autorisation par ressource, rate limiting, chiffrement, journalisation, tests d'IDOR ; C → supprimer le compte partagé, comptes nominatifs, MFA, revue, JIT ; B → architecture statique/CDN/cache ; D → ADR et documentation générée.
- **Leçon** : la criticité ne suffit pas à prioriser ; il faut considérer les **dépendances entre risques**, le **coût/effort** et les **mesures compensatoires**.

### Exercice 2 — Rédiger un constat
**Faits** : sur 25 départs d'employés entre janvier et septembre, 7 comptes applicatifs étaient encore actifs plus de 30 jours après le départ (dont 1 compte administrateur). La politique IT indique une désactivation sous 24 h. Aucun responsable n'était clairement désigné pour la révocation ; la checklist RH n'est pas transmise à l'IT.
**Rédige le constat.**
**Corrigé (exemple)** :
> **Constat** : sur un échantillon de 25 départs entre le 1er janvier et le 30 septembre, 7 comptes applicatifs (28 %) étaient encore actifs 30 jours après le départ, dont un compte disposant de privilèges d'administration (test d'accès effectué le [date]). La politique IT « Gestion des accès » (réf. POL-SEC-04, §4.3) impose une désactivation dans les 24 h suivant le départ.
> **Cause** : le processus de départ ne prévoit pas de notification systématique et traçée du RH vers l'IT, et aucun responsable n'est désigné pour la révocation et son contrôle.
> **Risque** : accès non autorisé aux applications et données après le départ (y compris par un compte administrateur), fraude interne, non-conformité RGPD/ISO 27001 A.5.18 et A.5.15. **Criticité : élevée**.
> **Recommandation** : formaliser un workflow de départ déclenché par le RH (ticket), désigner un responsable de la révocation, cible < 24 h, ajouter un contrôle automatisé de rapprochement mensuel entre les dossiers RH et les comptes actifs, revoir immédiatement les 7 comptes.
> **Réponse management** : workflow Jira RH→IT d'ici 30 j, rapprochement mensuel automatisé d'ici 60 j, revue immédiate des comptes (fait le [date]).

### Exercice 3 — Choisir un ADR : base partagée vs base par service
**Contexte** : deux services (Commandes, Facturation) partagent la même base PostgreSQL ; l'équipe veut accélérer le time-to-market et éviter la duplication. **Rédige la décision.**
**Corrigé (structure)** :
- **Contexte** : deux équipes, couplage actuel par jointures entre tables commandes et factures ; besoin de déployer indépendamment dans 6 mois ; contrainte de coût et de compétences.
- **Options** : (1) conserver la base partagée avec schémas séparés et vues ; (2) base par service + API/événements ; (3) base partagée + CDC vers projections.
- **Critères** : autonomie de déploiement, cohérence des données, coût ops, complexité, réversibilité.
- **Décision** : conserver la base partagée à court terme (option 1), documenter la dette et préparer l'extraction ; interdire les nouvelles jointuresinter-domaines ; passer aux événements/outbox pour les échanges ; extraire la base de Facturation lors de la prochaine évolution majeure (option 2) avec synchronisation par événements. **Conséquences** : + simplicité immédiate, pas de migration risquée ; − couplage persistant, nécessite discipline et plan de sortie ; risque de dérive si non suivi → inscrire au registre de dette avec revue trimestrielle.
- **Leçon** : l'ADR peut acter une **dette assumée et datée** ; ce qui compte est de rendre le compromis explicite et réversible.

### Exercice 4 — Plan de remédiation d'un audit
**Énoncé** : constats critiques — (1) pas de MFA sur les comptes cloud admin ; (2) sauvegardes non testées ; (3) 15 CVE critiques ouvertes depuis 6 mois ; (4) pas de journalisation des actions d'admin. Budget limité, équipe de 4 personnes.
**Corrigé** :
1. **Mesures immédiates (0–7 j)** : activer MFA sur tous les comptes admin (bloquant, faible effort) ; vérifier qu'une sauvegarde récente existe et lancer une restauration dans un environnement isolé ; pour les CVE critiques : identifier exploitabilité/exposition, appliquer les correctifs disponibles ou désactiver les composants vulnérables ; activer les logs d'audit de la plateforme (souvent natifs) et les centraliser.
2. **30 jours** : MFA généralisé, revue des rôles admin ; política de sauvegarde avec test mensuel documenté ; processus de gestion des vulnérabilités avec SLA (critique 7 j, haute 30 j) et tableau de bord ; journal d'audit applicatif pour les actions sensibles manquantes.
3. **90 jours** : automatisation du scanning CVE (SCA + images) dans la CI ; tests de restauration trimestriels avec RTO/RPO mesurés ; rétention des logs, alertes, SIEM léger ; tableau de bord sécurité au comité.
4. **Mesure** : 100 % des admins avec MFA, 100 % des CVE critiques ≤ 7 j, restauration testée avec compte rendu, 100 % des actions admin journalisées.
5. **Priorisation** : les actions à fort impact/faible effort d'abord (MFA, logs natifs), puis les actions structurelles (CI, processus).

### Exercice 5 — Revue de code / configuration : identifier les failles
**Énoncé** : pour chaque extrait, dis ce qui est dangereux et corrige.

**Extrait 1**
```java
http.authorizeHttpRequests(a -> a
    .requestMatchers("/api/v1/auth/**", "/api/v1/articles/**", "/actuator/**").permitAll()
    .anyRequest().permitAll());
http.csrf(c -> c.disable());
```
→ `anyRequest().permitAll()` : tout est public ; `/api/v1/articles/**` inclut les méthodes d'écriture ; `/actuator/**` expose potentiellement env/heapdump/beans ; CSRF désactivé n'est acceptable que si l'auth est par header sans cookie (à justifier) et ne compense pas l'absence d'autorisation. Corriger : routes publiques limitées (auth connexion/inscription, GET articles si voulu), `anyRequest().authenticated()`, autorisations par méthode avec `@PreAuthorize`, Actuator limité à `health` (et `info`) ou port séparé, CSRF à réévaluer selon le mode d'auth.

**Extrait 2**
```java
@GetMapping("/recherche")
public List<Article> rechercher(@RequestParam String q) {
    String sql = "SELECT * FROM articles WHERE libelle LIKE '%" + q + "%'";
    return jdbcTemplate.query(sql, (rs, i) -> new Article(rs.getLong("id"), rs.getString("libelle")));
}
```
→ Injection SQL par concaténation ; retourne l'entité (fuite de champs) ; `SELECT *` ; pas de pagination. Corriger : requête paramétrée `WHERE libelle LIKE ? ESCAPE '\'` avec `%` échappé et paramètre `%q%`, ou JPA Specification ; retourner un DTO ; paginer/filtrer ; limiter la taille des résultats.

**Extrait 3**
```java
@Value("${jwt.secret}")
private String secret;
// ...
public String creerToken(String email, String role) {
    return Jwts.builder().subject(email).claim("role", role)
        .signWith(SignatureAlgorithm.HS256, secret.getBytes()).compact();
}
```
→ Secret possiblement faible (HS256 nécessite ≥ 256 bits, pas de validation), pas d'expiration, pas d'issuer, algorithme symétrique unique, pas de `jti`/`iat`, clé en clair dans la config (risque de fuite). Corriger : valider la clé au démarrage (≥ 32 octets pour HS256, ≥ 64 pour HS512), ajouter `exp`, `iss`, `iat`, `jti`, `sub` ; utiliser HS512 ou RS256/ES256 ; rotation `kid` ; secret dans un coffre ; ne pas mettre de rôles critiques dans le token comme seule source d'autorisation (recharger ou versionner).

**Extrait 4**
```java
@PostMapping("/upload")
public String upload(@RequestParam("fichier") MultipartFile fichier) throws IOException {
    Path dest = Paths.get("uploads", fichier.getOriginalFilename());
    fichier.transferTo(dest);
    return "OK";
}
```
→ Path traversal via nom d'origine (`../../etc/...`), pas de contrôle de taille/type/magic bytes, stockage dans le répertoire courant/webroot, pas de quota/antivirus, nom potentiellement conflictuel. Corriger : limiter taille, whitelist de types, vérifier magic bytes, générer un nom UUID, résoudre le chemin canonique et vérifier qu'il reste sous le répertoire racine, stockage hors webroot/objet, antivirus asynchrone, retourner un ID/métadonnées, ne pas exposer le chemin.

**Extrait 5**
```java
@Transactional
public void changerRole(Long id, String role) {
    Utilisateur u = repo.findById(id).orElseThrow();
    u.setRole(Role.valueOf(role));
    if (u.getEmail().equals("admin@demo.fr")) throw new IllegalStateException("interdit");
}
```
→ Rôle accepté comme chaîne non validée (enum), exception `IllegalStateException` → rollback OK mais code HTTP 500 si non gérée ; garde-fou codé en dur sur un email (fragile) ; pas de vérification du dernier admin ; pas d'audit ni de révocation des sessions ; `@Transactional` sur méthode publique appelée de l'extérieur OK mais vérifier le proxy. Corriger : valider l'entrée, règles métier génériques (dernier admin actif, auto-modification), exception métier → 400/403, révoquer les sessions, journaliser l'audit, tests.

**Extrait 6**
```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
  datasource:
    url: jdbc:postgresql://prod-db:5432/app
    username: app
    password: app123
```
→ `ddl-auto=update` en prod (dérive, pas de rollback), `show-sql` (volume, PII), mot de passe en clair et faible, pas de chiffrement/TLS, profil non isolé. Corriger : `ddl-auto=validate` + Flyway/Liquibase, `show-sql=false`, secrets via coffre/variables, TLS, utilisateur dédié à droits minimaux, profils et fichiers séparés.

**Extrait 7**
```java
@GetMapping("/fichiers/{id}")
public ResponseEntity<Resource> telecharger(@PathVariable Long id) {
    Fichier f = fichierService.findById(id); // aucun contrôle d'accès
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(f.getContentType()))
        .body(new FileSystemResource(f.getChemin()));
}
```
→ IDOR : tout utilisateur authentifié peut télécharger n'importe quel fichier ; `Content-Type` stocké/forgeable ; pas de `Content-Disposition` ; pas de `nosniff` ; chemin issu de la base (à protéger). Corriger : autorisation par ressource (`@PreAuthorize` + vérification d'appartenance/propriétaire), type déduit du stockage contrôlé (magic bytes), `Content-Disposition`, `X-Content-Type-Options: nosniff`, stockage objet + URL signées courte durée, journalisation des accès.

**Extrait 8**
```java
@GetMapping("/commandes")
public Page<Commande> lister(@RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size,
                             @RequestParam(defaultValue = "id") String sort) {
    return commandeRepository.findAll(PageRequest.of(page, size, Sort.by(sort)));
}
```
→ Pas de borne sur `page`/`size` (DoS mémoire), champ de tri non contrôlé (erreur 500 ou fuite de noms internes, voire injection selon l'implémentation), retour d'entité (fuite, lazy, cycles), pas de filtre. Corriger : `PageUtils` borné (1–100), tri en liste blanche, DTO `PageResponse`, specifications, `open-in-view=false`.

**Leçon** : une revue de code de sécurité cherche systématiquement : **qui peut appeler ? sur quoi ? avec quelles données ? quelles erreurs ? quels logs ?** et les contrôles par défaut (deny by default, validation, paramétrage, moindre privilège).

### Exercice 6 — Échantillonnage d'audit
**Énoncé** : population de 1 200 changements en production sur l'année, dont 180 changements d'urgence. L'auditeur veut tester l'approbation avant déploiement et la présence de tests. Quelle approche ?
**Corrigé** :
- Séparer les populations standard (1 020) et urgence (180) ; vérifier l'exhaustivité (source ticket/CI/CD).
- Risque plus élevé sur les urgences → tester 100 % des urgences si volume raisonnable (180) ou un échantillon stratifié important (ex. 60) ; pour les standards, tirage aléatoire (ex. 25–40) + ciblage des changements touchant les systèmes critiques (paiement, auth, données) et des changements manuels/directs.
- Documenter : population, période, méthode de sélection (aléatoire via script), taille, critères, résultats, exceptions, extrapolation prudente.
- **Piège** : laisser l'audité fournir « 20 changements représentatifs » ; ne pas vérifier que la liste est complète (comparer aux logs de déploiement/CI).

### Exercice 7 — RTO/RPO et sauvegardes
**Énoncé** : une entreprise accepte au maximum 2 h d'indisponibilité pour l'application de commandes et 15 min de perte de données. Les sauvegardes complètes sont faites chaque nuit à 2 h (rétention 7 jours), aucun WAL archiving, aucune restauration testée.
**Questions** : le dispositif respecte-t-il RTO/RPO ? Que recommander ?
**Corrigé** :
- **RPO** : sauvegarde quotidienne → perte possible jusqu'à 24 h > 15 min → **non conforme**. Solution : archivage WAL continu (PITR) pour un RPO de quelques minutes, réplication synchrone ou quasi-synchrone si nécessaire.
- **RTO** : restauration complète non testée ; avec une base volumineuse, le temps de restauration peut dépasser 2 h ; pas de procédure ni de site de repli → **non prouvé**. Solution : mesurer la restauration, réplique chaude/standby, procédure automatisée (IaC), bascule testée, runbooks, exercices.
- **Sauvegardes** : 7 jours de rétention peuvent être insuffisants face à un ransomware découvert tardivement → rétention plus longue, copies immuables/hors ligne, séparation des comptes, chiffrement, alertes sur échec.
- **Tests** : restauration mensuelle/trimestrielle documentée avec RTO/RPO mesurés, test de bascule, plan de communication.

### Exercice 8 — STRIDE express
**Énoncé** : pour un endpoint `POST /api/v1/fichiers` (upload d'image par un client authentifié, stockage S3, URL publique retournée), cite une menace par catégorie STRIDE et un contrôle.
**Corrigé** :
- **S** : un utilisateur usurpe l'identité d'un autre pour déposer un fichier → JWT validé + contrôle de propriétaire, journalisation.
- **T** : upload d'un fichier malveillant (SVG/HTML, polyglotte) ou modification après upload → vérification magic bytes, whitelist, antivirus, bucket non modifiable, checksum.
- **R** : l'utilisateur conteste l'upload → journal d'audit (qui, quand, quel fichier, hash).
- **I** : URL publique non devinable ? fuite d'images privées → bucket privé + URL signées courtes, contrôle d'accès, pas d'index public, pas de métadonnées EXIF sensibles.
- **D** : saturation par uploads volumineux/répétés → limite de taille, quotas par utilisateur, rate limiting, scan asynchrone, surveillance du stockage.
- **E** : contournement des quotas/accès via manipulation d'ID ou d'URL → autorisation par ressource, identifiants non prédictibles, validation côté serveur.

---

## Cas 9 — Banque de questions d'entretien (architecte & auditeur, appliquées)

### Architecture
1. « Auditez l'architecture de `demo-rest-api` en 5 minutes : forces, risques, priorités. » → Voir Cas 1.
2. « Faites le threat model STRIDE de son authentification. » → Voir Cas 2.
3. « Si l'API devait servir 10 000 requêtes/s, que changeriez-vous et dans quel ordre ? » → Mesurer, base (pool/index/réplicas), cache, async, rate limiting, gateway, scale horizontal, stockage objet, partitionnement ; chiffrer les coûts.
4. « Comment évolueriez-vous de ce monolithe vers des microservices ? » → Monolithe modulaire, frontières, extraction par strangler, données, contrats, observabilité, équipes, s'arrêter quand le bénéfice s'arrête.
5. « Quelles décisions structurantes sont absentes des ADR ? » → Les 10 ADR listées au Cas 1.10.
6. « Quel SLO donneriez-vous à cette API ? Comment le mesureriez-vous ? » → Parcours critiques (lecture catalogue, création commande, login), p95 < 300 ms, disponibilité 99,9 %, taux d'erreur < 0,1 %, mesure via métriques/traces, budget d'erreur 43 min/mois.
7. « Comment réduiriez-vous le coût de 30 % sans dégrader la fiabilité ? » → Visibilité (tags, coût par requête), right-sizing, autoscaling, environnements non prod éteints, réservations, cache/CDN, revue stockage/egress, arbitrages explicites avec le produit (SLO).
8. « Comment organiseriez-vous les équipes pour ce produit ? » → Stream-aligned pour le produit, platform pour CI/CD/observabilité, enabling sécurité/tests, complicated-subsystem si besoin ; Conway, modes d'interaction, éviter les dépendances bloquantes.
9. « Quelle dette technique traiteriez-vous en premier, et comment le justifier au produit ? » → CI/testcontainers, rotation JWT, rate limiting, audit trail, sauvegardes ; chiffrer le risque (probabilité × impact) et le coût de l'inaction, pas « c'est plus propre ».
10. « Qu'est-ce qui vous ferait dire que ce projet n'est pas prêt pour la production ? » → Absence de CI/CD, pas de sauvegardes testées, pas de rate limiting, pas d'observabilité, pas de rotation de clés, pas d'audit trail, pas de gestion des secrets en prod, pas de SLO.

### Audit
11. « Préparez le programme d'audit de sécurité de `demo-rest-api`. » → Voir Cas 3.2.
12. « Rédigez le constat sur l'absence de rate limiting. » → Voir F-01.
13. « Comment testeriez-vous la gestion des accès sur ce projet ? » → Matrice endpoints × rôles, tests avec chaque rôle et sans token, inscription avec rôle, IDOR, dernier admin, auto-suppression, révocation après changement de mot de passe, comptes désactivés, logs.
14. « Quelles preuves demanderiez-vous pour le contrôle "les tests sont exécutés avant mise en production" ? » → Configuration du pipeline, logs d'exécution, résultats des tests, protection de branche, traçabilité commit→build→déploiement, échantillon de changements.
15. « Comment auditeriez-vous les dépendances de ce projet ? » → `pom.xml`/wrapper, `dependency:tree`, SCA, SBOM, versions hors BOM (JJWT, springdoc), CVE, licences, politique de patch, Dependabot/Renovate, preuve des mises à jour.
16. « Un développeur vous dit que la clé JWT est en variable d'environnement, donc c'est sécurisé. Que répondez-vous ? » → C'est mieux que dans le code, mais il faut : stockage dans un coffre/KMS, accès restreint, rotation, `kid`, longueur suffisante, absence dans les logs/process/CI, procédure en cas de fuite, séparation par environnement.
17. « Comment testeriez-vous la restauration des sauvegardes ? » → Choisir une sauvegarde, restaurer dans un environnement isolé, vérifier l'intégrité et la complétude, mesurer le temps, documenter, comparer au RTO/RPO, répéter périodiquement.
18. « Que vérifiez-vous dans un rapport SOC 2 fourni par un fournisseur ? » → Type I/II, période, périmètre/services, critères, opinion, exceptions, CUEC, fraîcheur, adéquation aux services utilisés, sous-traitants.
19. « Comment auditeriez-vous l'usage de l'IA dans le développement ? » → Politique, outils approuvés, données envoyées (PII/secrets interdits), SSO/DPA, journalisation, revue du code généré (qualité, sécurité, licences), formation, fournisseurs, plan de sortie.
20. « Comment réagiriez-vous si la direction vous demandait de retirer un constat critique du rapport ? » → Discuter des faits et du critère, vérifier s'il y a une erreur, sinon maintenir le constat ; proposer de documenter la réponse et l'acceptation du risque par la direction ; en cas de pression, escalader au responsable de l'audit / comité d'audit ; ne jamais altérer une conclusion.
21. « Comment mesurez-vous l'efficacité de vos audits ? » → Couverture des risques, constats soldés dans les délais, récidive, risques évités, satisfaction, qualité des preuves, respect du programme.
22. « Quelles sont les limites de votre audit de `demo-rest-api` ? » → Revue statique/locale, pas de prod, pas de charge, pas d'infra, échantillon partiel, pas de pentest externe, pas de données réelles ; les résultats sont datés et liés à la version auditée.
23. « Comment intégreriez-vous les exigences RGPD dans la conception de l'API ? » → Minimisation, finalité, base légale, durées de rétention et purge, droits (accès/effacement/portabilité), registre, DPA, AIPD si risque, chiffrement, logs sans PII, anonymisation des tests, localisation.
24. « Comment auditeriez-vous un incident de sécurité récent ? » → Voir Scénario E.
25. « Quels sont les principaux risques de la chaîne d'approvisionnement logicielle et comment les réduisez-vous ? » → Dépendances compromises/typosquatting, secrets volés, CI/CD compromis, artefacts altérés, comptes mainteneurs compromis ; réduire par SCA, lockfiles, dépôts de confiance, actions épinglées, permissions minimales, OIDC, revue, signature/provenance SLSA, SBOM, 2FA mainteneurs, isolation des runners.

---

## Cas 10 — QCM final architecte/auditeur (20 questions, corrigé)

1. Dans une revue d'architecture, la première chose à clarifier est :
a) la technologie b) les exigences et les contraintes (ASR) c) le budget cloud d) le nombre de microservices
2. Une décision **réversible à faible coût** doit :
a) être documentée par un ADR complet et validée par un comité b) être prise rapidement par l'équipe, éventuellement notée en PR c) attendre l'accord de la direction d) être ignorée
3. L'attribut **RTO** mesure :
a) la perte de données max b) le temps de rétablissement max c) la rétention des logs d) le temps de build
4. Le **context mapping** en DDD décrit :
a) le schéma de base de données b) les relations entre bounded contexts c) le routage réseau d) les tests de contrat
5. Un **anti-corruption layer** sert à :
a) bloquer les attaques b) isoler le domaine du modèle d'un système externe en le traduisant c) chiffrer les données d) supprimer les événements
6. La **loi de Conway** implique qu'un architecte doit :
a) ignorer l'organisation b) aligner l'architecture et l'organisation (ou l'inverse) c) imposer des microservices d) centraliser les décisions
7. Le **Strangler Fig** nécessite notamment :
a) une réécriture complète b) des tests de caractérisation et un routage progressif c) l'arrêt du legacy avant de commencer d) l'abandon de la base existante
8. Une **fitness function** est utile pour :
a) remplacer les tests d'intégration b) automatiser la vérification d'une règle d'architecture ou d'un attribut c) générer les ADR d) auditer les fournisseurs
9. Le **coût unitaire** en FinOps est :
a) le coût du serveur le plus cher b) le coût par requête/tenant/transaction c) le budget annuel d) le coût du support
10. Le **R** de STRIDE signifie :
a) Repudiation b) Recovery c) Replication d) Risk
11. Dans un audit, une preuve de **qualité** doit être :
a) fournie par l'audité sous forme de déclaration b) suffisante, appropriée, fiable, datée et traçable c) uniquement un fichier PDF d) gardée secrète
12. Le **principe de séparation des tâches** dans le développement logiciel implique :
a) un développeur peut approuver et déployer son propre changement b) la demande, l'approbation et le déploiement ne sont pas concentrés sur une seule personne sans contrôle c) les tests sont faits par le client d) les logs sont supprimés après lecture
13. Un **contrôle compensatoire** :
a) remplace définitivement le contrôle manquant b) réduit temporairement le risque en attendant la remédiation c) est un contrôle exécuté par l'auditeur d) ne nécessite aucune documentation
14. Dans un constat, la **cause** est :
a) ce que l'on a observé b) la règle attendue c) pourquoi l'écart existe d) le montant de l'amende
15. Pour une violation de données personnelles, le RGPD impose une notification à l'autorité de contrôle :
a) sous 24 h b) sous 72 h c) sous 15 jours d) uniquement si plus de 1 000 personnes
16. Le **SOC 2 Type II** est préférable au Type I quand on veut :
a) une opinion à une date b) une assurance sur l'efficacité des contrôles sur une période c) éviter de lire les exceptions d) un avis financier
17. La **piste d'audit** doit être :
a) modifiable par les administrateurs b) conservée, protégée en intégrité, horodatée et exploitable c) seulement sur 24 h d) stockée dans le navigateur
18. La sécurisation de la chaîne CI/CD inclut :
a) des actions épinglées, des permissions minimales, des secrets via coffre/OIDC, des artefacts signés et un SBOM b) uniquement un antivirus c) uniquement un mot de passe fort d) la désactivation des tests
19. Face à un constat critique contesté par la direction, l'auditeur doit :
a) le supprimer pour garder la relation b) le maintenir s'il est fondé, documenter le désaccord et escalader c) l'ignorer d) modifier la preuve
20. La **matrice de risques** sert à :
a) attribuer des responsabilités b) prioriser les risques et les plans d'action c) chiffrer les tests d'intrusion d) remplacer l'analyse d'impact

### Corrigé
1. **b** — Clarifier les exigences/contraintes (ASR) avant toute solution.
2. **b** — Les décisions réversibles et peu coûteuses sont prises au niveau de l'équipe ; l'ADR complet est réservé aux décisions structurantes/coûteuses à inverser.
3. **b** — RTO = durée max de rétablissement (RPO = perte max de données).
4. **b** — Relations entre contextes bornés (partenariat, client/fournisseur, conformiste, ACL, shared kernel, published language, open host service).
5. **b** — Traduction explicite pour protéger le domaine du modèle externe/legacy.
6. **b** — L'architecture d'un système reflète les structures de communication ; on peut exploiter cela par l'« inverse Conway ».
7. **b** — Strangler : envelopper, basculer progressivement, tester la parité, décommissionner ; pas de big-bang.
8. **b** — Vérification automatisée (ArchUnit, tests de charge, budgets) d'une propriété architecturale.
9. **b** — Coût rapporté à l'unité de valeur (requête, tenant, commande) ; utile pour arbitrer.
10. **a** — Spoofing, Tampering, Repudiation, Information disclosure, Denial of service, Elevation of privilege.
11. **b** — Qualités d'une preuve : suffisante, appropriée, fiable, contemporaine, traçable.
12. **b** — Empêcher les conflits de rôles ; approbation indépendante, pipeline protégé, accès séparés.
13. **b** — Mesure temporaire réduisant le risque en attendant la remédiation ; documentée et suivie.
14. **c** — Condition = fait observé ; critère = règle attendue ; cause = pourquoi ; effet = risque ; recommandation = action.
15. **b** — 72 h après prise de connaissance (information aux personnes si risque élevé).
16. **b** — Type II = efficacité sur une période ; Type I = à une date.
17. **b** — Intégrité, horodatage fiable, conservation, exploitation, accès restreint.
18. **a** — Épinglage, permissions minimales, secrets OIDC/coffre, signature, SBOM, provenance, séparation des environnements.
19. **b** — Rester factuel, documenter le désaccord et l'acceptation formelle du risque, escalader si pression ; ne jamais altérer un constat.
20. **b** — Prioriser les risques (probabilité × impact) et orienter les plans d'action ; elle ne remplace ni l'analyse d'impact ni les décisions de traitement.

---

## Cas 11 — Checklist finale « architecture & audit » à réciter

**Architecture**
- [ ] Je pars des **exigences et attributs de qualité mesurables**, pas de la solution.
- [ ] Je donne **2–3 options** et je compare sur des critères explicites (coût, risque, réversibilité, compétences, exploitation).
- [ ] Je sais **documenter une décision** (ADR : contexte, options, décision, conséquences, statut).
- [ ] Je distingue **ce qui est réversible** de ce qui ne l'est pas.
- [ ] Je pense **données** (propriété, cohérence, rétention, sauvegardes) autant que services.
- [ ] Je pense **pannes** : timeouts, retries, circuit breakers, files, dégradation, RTO/RPO, tests de restauration.
- [ ] Je pense **sécurité et vie privée par défaut** (STRIDE, moindre privilège, secrets, supply chain, minimisation).
- [ ] Je pense **exploitation** : observabilité, SLO, alertes, runbooks, capacité, FinOps.
- [ ] Je pense **organisation** : Conway, Team Topologies, dette technique, gouvernance utile, ADR.
- [ ] Je sais **mesurer** (DORA, SLO, coût unitaire) et **réviser** mes décisions.

**Audit**
- [ ] Je commence par **cadrer** : objectif, périmètre, exclusions, critères, période, parties prenantes, risques.
- [ ] Je construis un **programme par les risques** et je cible les contrôles clés.
- [ ] Je collecte des **preuves suffisantes et appropriées** (pas des déclarations), je vérifie l'exhaustivité des populations et je documente mes échantillons.
- [ ] Je teste **la conception et l'efficacité opérationnelle**, sur la période.
- [ ] Je rédige des **constats factuels** (condition, critère, cause, effet, recommandation) priorisés et contradictoires.
- [ ] Je distingue **audit, pentest, revue de code, revue d'architecture, audit de configuration** et je montre leur complémentarité.
- [ ] Je suis **indépendant, objectif, discret et proportionné** ; je documente mes limites.
- [ ] Je **fais valider les plans d'action** et je **clôture par un test de remédiation**.
- [ ] Je traduis chaque constat en **risque métier** pour la direction.
- [ ] Je me souviens : **pas de preuve = pas de constat** ; **risque résiduel accepté par la direction, pas par l'auditeur**.
