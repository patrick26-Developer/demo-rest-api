# 11 — Scénarios pratiques, system design, debug & SQL

> Les entretiens senior comportent souvent : un **design d'architecture** (« concevez un … »), un **debug d'incident** (« l'API est lente, que faites-vous ? »), un **exercice SQL** ou un **exercice de code**.
> Entraîne-toi à voix haute : structure → hypothèses → calculs → schéma → points chauds → compromis.

---

## 1. System design — méthode générale

**Framework en 6 étapes (à annoncer au recruteur) :**
1. **Clarifier** les exigences fonctionnelles (cas d'usage clés) et non fonctionnelles (échelle, latence, dispo, cohérence, sécurité, coût). Poser des questions, proposer des hypothèses chiffrées.
2. **Estimer** : utilisateurs, requêtes/s, volume de données, bande passante, rétention (ordres de grandeur, calculs simples).
3. **API / contrat** : endpoints ou événements principaux, schémas.
4. **Modèle de données** : entités, stockage (SQL/NoSQL/cache/search), clés, index, partitionnement.
5. **Architecture de haut niveau** : composants (clients, CDN/WAF, gateway, services, cache, DB, broker, workers, stockage objet), flux principaux (écriture, lecture, asynchrone).
6. **Approfondir & fiabiliser** : goulots, scalabilité, pannes (timeouts, CB, retry), cohérence (idempotence, outbox), sécurité, observabilité, coût, évolutions ; **trade-offs explicites**.

**Ordres de grandeur utiles :**
- 1 M requêtes/jour ≈ 12 req/s en moyenne ; pointe ×3–10.
- 1 M utilisateurs actifs/jour, 10 actions chacun ≈ 100 req/s moyen.
- 1 req/s × 86 400 = 86 400 req/jour.
- Stockage : 1 M lignes × 1 Ko ≈ 1 Go (sans index ni réplication).
- Latences : mémoire ns, SSD µs, réseau local ms, disque ms, requête DB ms, appel HTTP inter-service ms, Internet dizaines de ms ; viser p95/p99.
- 99,9 % dispo = ~8,76 h/an d'indisponibilité (43,2 min/mois) ; 99,99 % = ~52 min/an.

---

## 2. Cas de system design

### Cas 1 — Raccourcisseur d'URL (type bit.ly)
**Exigences :** créer un lien court, rediriger, statistiques de clics ; 100 M liens, 1 Md redirections/mois ; lecture très majoritaire ; latence faible ; haute dispo.
**Estimations :** redirections ≈ 1e9/30/86400 ≈ 400/s moyen, pointe ~2 000/s ; écritures ~40/s ; stockage : 100 M × ~500 o ≈ 50 Go (+ index).
**API :** `POST /urls {longUrl, expiresAt?}` → `{shortUrl, code}` ; `GET /{code}` → 302/301 ; `GET /urls/{code}/stats`.
**Génération du code :** base62 de 7 caractères = 62^7 ≈ 3,5e12 combinaisons ; options : compteur distribué (Snowflake/segment) encodé base62 (court, pas de collision, prévisible mais non devinable si on ajoute un sel/obfuscation ou des IDs aléatoires), hash de l'URL tronqué + collision check, ou key generation service pré-générant des codes. Éviter les codes séquentiels si sécurité (énumération) → ajouter de l'aléa.
**Stockage :** table `urls(code PK, long_url, created_at, expires_at, owner_id, clicks)` + index unique sur code ; `clicks` via compteur asynchrone (Kafka → agrégation) pour ne pas écrire en DB à chaque clic ; cache Redis code→longUrl (LRU/TTL, lecture ultra-rapide, 80–90 % hit) ; éventuellement stockage partitionné/shardé par hash du code ; analytics dans un entrepôt/ClickHouse/TimescaleDB.
**Flux :** création → API → DB (unique) + cache ; redirection → CDN/gateway → cache Redis → si miss DB → mise en cache → 302 (ou 301 si lien permanent, attention au cache navigateur pour les stats ; 302/307 pour tracer les clics) ; stats → événement asynchrone (Kafka) → agrégateur → dashboard.
**Fiabilité/perf :** cache devant la DB, rate limiting, protection contre le scan massif de codes, expiration (TTL + job de purge), multi-région/anycast, réplication DB, sauvegardes.
**Trade-offs :** cohérence forte sur création (unicité du code) ; compteurs de clics éventuels (exactitude différée acceptable) ; 301 vs 302 (cache/perf vs tracking) ; suppression/RGPD.

### Cas 2 — Service de commandes e-commerce (microservices)
**Exigences :** passer commande, réserver le stock, payer, expédier, annuler ; pas de survente, pas de double paiement ; cohérence éventuelle acceptée entre domaines.
**Décomposition :** Catalogue (lecture produits), Panier, Commandes (agrégat Commande, machine à états), Stock (par entrepôt), Paiement, Livraison, Notification, Clients/Auth ; chacun sa base ; événements Kafka ; API Gateway.
**Flux nominal (orchestration ou chorégraphie) :** `POST /commandes` (clé d'idempotence) → commande `EN_ATTENTE` + événement outbox `CommandeCreee` → Stock réserve (atomique `UPDATE stock ... WHERE qte >= n`, ou saga) → `StockReserve` → Paiement (idempotency key vers PSP) → `PaiementAccepte` → commande `CONFIRMEE` → Livraison → `Expediee`/`Livree` → Notification. Échec paiement → `PaiementRefuse` → commande `ANNULEE`, libération stock (compensation). Timeout paiement → statut `EN_ATTENTE_PAIEMENT`, job de relance/expiration → annulation + libération.
**Cohérence :** outbox dans chaque service (transaction locale donnée + événement), consommateurs idempotents (`processed_messages`), clés de partition par `commandeId` pour l'ordre, DLQ + alerting, saga avec états et timeouts, pas de 2PC.
**API :** `POST /commandes` (Idempotency-Key header), `GET /commandes/{id}`, `POST /commandes/{id}/annulation`, gestion admin statuts ; réponses 201/202/409.
**Paiement :** jamais stocker de numéro de carte (PCI DSS) → PSP (Stripe/Adyen) avec tokenisation/3DS ; idempotence côté PSP ; webhooks signés + vérification signature + idempotence ; réconciliation.
**Lecture :** vues/projections pour l'historique client, cache catalogue ; recherche via Elasticsearch éventuellement.
**Sécurité :** auth OIDC/JWT, autorisation par ressource (client ne voit que ses commandes), validation, rate limiting, chiffrement, audit.
**Observabilité :** trace distribuée (corrélation commande), métriques (commandes/min, taux d'échec paiement, sagas bloquées, lag), dashboards, alertes.
**Tests :** unitaires domaine (transitions), composants (DB/Kafka Testcontainers), contrats (producteur/consommateur), e2e parcours critique, chaos (broker/PSP down).
**Trade-offs :** cohérence éventuelle vs transaction unique (accepter statuts intermédiaires) ; orchestration (visibilité) vs chorégraphie (découplage) ; Kafka vs RabbitMQ selon débit/replay.

### Cas 3 — Service de notifications multi-canaux (email/SMS/push)
**Exigences :** envoyer des notifications déclenchées par des événements métier ; templates ; préférences utilisateur ; fiabilité (retries), pas de spam (rate limiting/dedup), traçabilité ; haut volume.
**Architecture :** producteurs publient des événements génériques (`NotificationDemandee`) ou des événements métier ; service Notification consomme (Kafka), enrichit (préférences, template), rend le message (template engine), envoie via providers (SMTP/SendGrid/SES, Twilio, FCM/APNs) ; files par canal/priorité ; workers ; DLQ ; statut de livraison (webhooks providers).
**Fiabilité :** idempotence (clé eventId), retries exponentiels avec jitter, DLQ, circuit breaker par provider, fallback provider secondaire, outbox côté producteur, déduplication (même événement rejoué), ordre non critique.
**Sécurité/conformité :** pas de PII dans les logs, consentement/préférences, désinscription, RGPD (rétention, effacement), anti-phishing (SPF/DKIM/DMARC), rate limiting par utilisateur/tenant, templates échappés.
**Perf :** envoi asynchrone, batch, pools de connexions, providers scalables, cache templates/préférences, partition par canal.
**Observabilité :** taux d'envoi/échec par canal/provider, latence, profondeur DLQ, taux de rebond, plaintes.

### Cas 4 — Rate limiter distribué
**Exigences :** limiter N requêtes par fenêtre par clé (utilisateur/IP/API key) sur plusieurs instances ; faible latence ; précision acceptable.
**Algorithmes :**
- **Fixed window** : compteur par fenêtre → simple mais effet de bord (2× la limite à la frontière des fenêtres).
- **Sliding window log** : stocke les timestamps → précis, coûteux en mémoire.
- **Sliding window counter** : pondération fenêtre précédente/courante → bon compromis.
- **Token bucket** : jetons ajoutés à taux constant, capacité = burst ; autorise des rafales contrôlées ; standard (Gateway RedisRateLimiter, Bucket4j).
- **Leaky bucket** : file/lissage à débit constant.
**Implémentation distribuée :** Redis avec script **Lua atomique** (INCR+EXPIRE pour fixed window, ou ZSET pour sliding log, ou hash token bucket) ; clé `rate:{apiKey}:{window}` ; TTL ; gérer l'horloge (utiliser l'horloge Redis) ; fallback si Redis down (fail-open ou fail-closed selon criticité) ; en gateway (Spring Cloud Gateway `RequestRateLimiter`) pour centraliser.
**Réponse :** `429` + `Retry-After` + headers `X-RateLimit-Limit/Remaining/Reset` ; distinguer quotas journaliers et débit ; limiter aussi par endpoint coûteux (login, recherche, upload).
**Pièges :** X-Forwarded-For spoofable (faire confiance au proxy), NAT/IP partagée, fairness multi-tenant, bursts légitimes, Redis SPOF, précision vs coût, ne pas limiter les health checks.

### Cas 5 — Service d'upload/partage de fichiers (images)
**Exigences :** upload jusqu'à X Mo, téléchargement/affichage, sécurité (types, virus), stockage scalable, CDN, suppression, quotas.
**Architecture :** client → API (auth, validation métadonnées) → stockage objet (S3/MinIO) ; deux approches : (a) upload via API (stream vers S3, limite taille, scan) ; (b) **URL pré-signée** : l'API génère une URL d'upload direct vers S3 (PUT), le client envoie directement, puis confirme ; téléchargement via CDN + URL signées ou bucket privé + API.
**Validation :** magic bytes côté serveur (ou fonction Lambda/worker post-upload), taille, extension whitelist, antivirus (ClamAV) en quarantaine avant publication, analyse d'image (dimensions, decompression bomb), métadonnées EXIF nettoyées (géoloc !), renommage UUID, pas de path traversal.
**Sécurité :** buckets privés par défaut, IAM minimal, chiffrement (SSE), URLs signées courtes, `Content-Type` sûr, `Content-Disposition`, `nosniff`, CSP pour les images servies, quotas par utilisateur, rate limiting, scan malware, journalisation/audit, rétention/RGPD.
**Scalabilité/coût :** stockage objet + CDN, lifecycle policies (archivage/suppression), redimensionnement asynchrone (thumbnails via worker/queue), pas de BLOB en DB, éviter de servir via l'application.
**Cohérence :** métadonnées en DB + objet en S3 → risque d'orphelins (upload sans confirmation, suppression échouée) → jobs de réconciliation, événements S3, soft delete, idempotence.

### Cas 6 — Fil d'actualité / chat / temps réel (survol)
- **Fil d'actualité** : fan-out à l'écriture (précalcul des fils, coûteux pour gros comptes) vs fan-out à la lecture (agrégation à la demande, latence) ; hybride (push pour utilisateurs normaux, pull pour célébrités) ; cache Redis, stockage objet, pagination par curseur, classement (ranking) asynchrone.
- **Chat** : WebSocket/SSE, présence, stockage des messages (Cassandra/DynamoDB/ScyllaDB pour écriture massive, ordre par conversation), fan-out via pub/sub Redis/Kafka, accusés de réception, chiffrement de bout en bout (complexe), notifications push, modération.
- **Points communs** : pagination par curseur (pas offset), idempotence, ordre par conversation/canal, backpressure, scaling des connexions (nombre de WebSockets par instance, sticky vs broker), observabilité.

---

## 3. Debug d'incidents (questions « que faites-vous ? »)

### Incident 1 : l'API renvoie des 500 en production depuis 10 minutes.
1. Vérifier dashboards/alertes : depuis quand, quels endpoints, % d'erreurs, corrélation avec un déploiement/config/dépendance (DB, broker, certificat expiré, disque plein).
2. Logs corrélés (`requestId`/`traceId`) : trouver l'exception racine et le chemin ; vérifier le dernier déploiement (rollback si évident).
3. Causes fréquentes : DB inaccessible/pool épuisé (timeouts Hikari), migration Flyway échouée au démarrage d'une instance, secret/credential expiré, NPE sur donnée inattendue, disque plein pour uploads, dépendance externe en erreur non gérée, expiration de certificat, changement de schéma non compatible.
4. Mitiger (rollback, redémarrage si fuite, scale, désactivation feature flag), puis corriger proprement + test + post-mortem.

### Incident 2 : latence qui augmente progressivement (p95 ×5), pas d'erreur.
- Vérifier métriques : GC (pauses, fréquence, heap), CPU, threads, pool DB (actifs/en attente), temps de réponse par endpoint et par requête DB, cache hit, taille des files, Kafka lag, trafic (pic ou fuite), dépendances externes.
- Causes classiques : N+1 déclenché par un nouveau champ, index manquant, requête lente (plan changé/statistiques), épuisement du pool Hikari (requêtes longues/OSIV/fuite), fuite mémoire → GC de plus en plus fréquent puis OOM, saturation CPU/threads (boucle, regex), augmentation du volume, cache froid après déploiement, verrou DB/deadlocks, saturation réseau/disque, retry storm sur une dépendance lente.
- Actions : thread dump (threads bloqués), heap dump si GC suspect, `pg_stat_activity`/`pg_stat_statements`/`EXPLAIN`, profiler (JFR/async-profiler), réduire/limiter/scale, corriger la cause, ajouter une alerte sur p99/SLO.

### Incident 3 : CPU à 100 % sur une instance.
- `top -H` → thread coupable → `jstack`/`jcmd Thread.print` à plusieurs reprises → identifier le code (boucle infinie, sérialisation massive, regex catastrophique, JSON géant, chiffrement BCrypt trop coûteux, GC).
- Si GC : GC logs/heap dump, chercher allocation excessive/fuite ; si thread applicatif : stack trace, corréler avec les requêtes en cours (access logs/tracing) ; si JIT/compilation : normal au démarrage.
- Mitigation immédiate : retirer l'instance du LB/redémarrer, limiter le trafic, rollback ; correction + test de charge/reproduction.

### Incident 4 : mémoire qui monte jusqu'à `OutOfMemoryError` / `OOMKilled`.
- Distinguer heap Java (`OutOfMemoryError: Java heap space`, GC overhead) vs limite conteneur (`OOMKilled` = processus tué par cgroup, souvent heap + metaspace + threads + direct > limite) vs Metaspace vs direct buffers vs threads natifs.
- Heap dump (`-XX:+HeapDumpOnOutOfMemoryError`, `jcmd GC.heap_dump`), analyser avec MAT (histogramme, dominators, chaînes de références GC roots) : collections statiques/caches non bornés, listeners, `ThreadLocal` non retiré, sessions en mémoire, streams non fermés, chargement massif de données (`findAll`, export), classes générées (proxies/CGLIB), `intern()`.
- Vérifier `MaxRAMPercentage` vs limite K8s, nombres de threads/pools, taille des buffers/direct memory, métaspace. Corriger la fuite (pas seulement augmenter la RAM) ; ajouter métriques/alerte.

### Incident 5 : deadlock ou timeouts de base de données.
- Symptômes : timeouts Hikari, requêtes bloquées, `deadlock detected` PostgreSQL (40P01), `lock_timeout`, transactions très longues.
- Diagnostic : `pg_stat_activity` (état `idle in transaction`, `wait_event_type = Lock`), `pg_locks`, logs PostgreSQL, identifier les transactions qui se croisent.
- Causes : ordre d'accès aux lignes différent entre transactions, transactions longues (appel HTTP dans une transaction), verrous pessimistes, `REQUIRES_NEW` imbriqués, batchs massifs, index manquants (verrous plus larges), OSIV.
- Correction : transactions courtes, accès ordonné, éviter les appels distants en transaction, verrous optimistes, retry sur deadlock (avec backoff), index, `lock_timeout`/`statement_timeout`, monitoring.

### Incident 6 : messages Kafka en retard (consumer lag) / DLQ qui se remplit.
- Vérifier lag par partition/consumer group (`kafka-consumer-groups --describe`, métriques), débit du consommateur (temps de traitement, appels externes lents, N+1, GC), nombre de partitions vs concurrency, rebalances fréquents (consumers qui dépassent `max.poll.interval.ms`, crashes, déploiements), messages poison bloquant une partition.
- Actions : augmenter concurrency/partitions (si possible), optimiser traitement (batch, parallélisme interne borné), éviter les appels synchrones lents, retry non bloquant/`@RetryableTopic`, DLQ + alerte + procédure de replay, scaler les consommateurs, vérifier producteur (pic/retry storm), monitoring lag et time.
- DLQ : ne jamais ignorer ; catégoriser les erreurs (bug/données/dépendance), corriger, rejouer de manière idempotente, alerter sur la profondeur.

### Incident 7 : 401/403/CORS aléatoires.
- 401 : token expiré (refresh mal géré), horloge décalée (NTP) entre émetteur et vérificateur, clé JWT différente entre instances (config non uniforme après déploiement/rotation), token tronqué/copié sans `Bearer`, expiration, filtre qui ne s'exécute pas sur un chemin, en-tête supprimé par un proxy. Vérifier logs (DEBUG sur JWT), comparer config entre instances, tester avec un token frais, vérifier `exp`/`iss`/signature/audience.
- 403 : autorité manquante (`ROLE_` vs pas de préfixe), règle `@PreAuthorize` ou URL mal ordonnée (`anyRequest` avant des règles spécifiques), compte désactivé, cache de permissions obsolète.
- CORS : origine non autorisée, préflight OPTIONS bloqué par l'auth, en-têtes non autorisés/exposés, gateway + service qui dupliquent les headers, credentials + `*`, port/schéma différent (`http` vs `https`), cache navigateur.

### Incident 8 : après déploiement, erreurs de schéma / Flyway / Hibernate.
- `Schema-validation: missing table/column` → migration non appliquée sur cet environnement, mauvaise base, profil erroné, Flyway désactivé.
- `FlywayValidateException: checksum mismatch` → migration modifiée après application → ne jamais éditer ; créer une nouvelle migration (ou `repair` si fichier corrigé sciemment, avec procédure/revue).
- `FlywayException: Found non-empty schema without schema history table` → `baseline-on-migrate` manquant/config mal ordonné.
- Migration bloquée/verrouillée (plusieurs instances?) → Flyway verrouille la table d'historique ; vérifier connexions, `flyway.lock-retry-count`, job de migration dédié.
- Déploiement progressif : l'ancienne version et la nouvelle doivent être compatibles avec le schéma (expand/contract) sinon erreurs 500 sur colonnes supprimées/renommées.

---

## 4. Exercices SQL corrigés (PostgreSQL)

### Schéma d'exemple
```sql
CREATE TABLE clients (
  id BIGSERIAL PRIMARY KEY,
  nom VARCHAR(100) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  vip BOOLEAN NOT NULL DEFAULT FALSE,
  cree_le TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE commandes (
  id BIGSERIAL PRIMARY KEY,
  client_id BIGINT NOT NULL REFERENCES clients(id),
  statut VARCHAR(30) NOT NULL,
  montant_total NUMERIC(12,2) NOT NULL,
  cree_le TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE lignes_commande (
  id BIGSERIAL PRIMARY KEY,
  commande_id BIGINT NOT NULL REFERENCES commandes(id) ON DELETE CASCADE,
  article_id BIGINT NOT NULL,
  quantite INT NOT NULL CHECK (quantite > 0),
  prix_unitaire NUMERIC(12,2) NOT NULL
);
CREATE INDEX idx_commandes_client ON commandes(client_id);
CREATE INDEX idx_commandes_statut_date ON commandes(statut, cree_le DESC);
```

### Exercice 1 — Top 3 des clients par montant total de commandes (fenêtres)
```sql
SELECT nom, total
FROM (
  SELECT c.nom,
         SUM(cmd.montant_total) AS total,
         ROW_NUMBER() OVER (ORDER BY SUM(cmd.montant_total) DESC) AS rn
  FROM clients c
  JOIN commandes cmd ON cmd.client_id = c.id
  GROUP BY c.id, c.nom
) t
WHERE rn <= 3;
```
Variante « top 3 par pays/ville » : `PARTITION BY ville`. `RANK()` laisse les ex æquo avec trous, `DENSE_RANK()` sans trous, `ROW_NUMBER()` arbitraire — savoir les distinguer.

### Exercice 2 — Clients sans commande
```sql
SELECT c.*
FROM clients c
LEFT JOIN commandes cmd ON cmd.client_id = c.id
WHERE cmd.id IS NULL;
-- ou
SELECT c.* FROM clients c
WHERE NOT EXISTS (SELECT 1 FROM commandes cmd WHERE cmd.client_id = c.id);
```
⚠️ `NOT IN (SELECT client_id FROM commandes)` est dangereux si `client_id` peut être NULL (renvoie 0 ligne) ; préférer `NOT EXISTS` ou `LEFT JOIN ... IS NULL`. `NOT EXISTS` est généralement bien optimisé (anti-join).

### Exercice 3 — Dernière commande par client (et son montant)
```sql
SELECT DISTINCT ON (client_id)
       client_id, id AS commande_id, statut, montant_total, cree_le
FROM commandes
ORDER BY client_id, cree_le DESC, id DESC;
```
Alternative portable avec fenêtre :
```sql
SELECT client_id, id AS commande_id, statut, montant_total, cree_le
FROM (
  SELECT cmd.*, ROW_NUMBER() OVER (PARTITION BY client_id ORDER BY cree_le DESC, id DESC) AS rn
  FROM commandes cmd
) t
WHERE rn = 1;
```
Index idéal : `(client_id, cree_le DESC, id DESC)`.

### Exercice 4 — Chiffre d'affaires mensuel et cumulé
```sql
WITH mensuel AS (
  SELECT date_trunc('month', cree_le) AS mois,
         SUM(montant_total) AS ca
  FROM commandes
  WHERE statut <> 'ANNULEE'
  GROUP BY 1
)
SELECT mois, ca,
       SUM(ca) OVER (ORDER BY mois) AS ca_cumule
FROM mensuel
ORDER BY mois;
```
Alternative `generate_series` pour inclure les mois sans commande (jointure externe + `COALESCE(ca, 0)`).

### Exercice 5 — Doublons d'emails (insensibles à la casse)
```sql
SELECT lower(trim(email)) AS email_norm, COUNT(*) AS nb
FROM clients
GROUP BY lower(trim(email))
HAVING COUNT(*) > 1;
```
Pour prévenir : index unique sur expression `CREATE UNIQUE INDEX ux_clients_email_lower ON clients (lower(email));`.

### Exercice 6 — Détection d'un N+1 et correction (JPA)
Requête initiale : `SELECT * FROM commandes WHERE statut = 'CONFIRMEE'` (1 000 lignes), puis pour chaque commande `SELECT * FROM clients WHERE id = ?` (1 000 requêtes) → 1 001 requêtes.
Correction SQL : `JOIN`. En JPA : `@EntityGraph(attributePaths = "client")` sur la méthode repository ou `select cmd from Commande cmd join fetch cmd.client where cmd.statut = :statut` ; ou projection DTO `select new CommandeDto(cmd.id, cmd.client.nom, cmd.montantTotal) ...` (une requête, colonnes utiles).

### Exercice 7 — Mise à jour atomique de stock (anti-survente)
```sql
UPDATE articles
SET stock = stock - :quantite
WHERE id = :articleId AND stock >= :quantite;
-- vérifier en Java : nombre de lignes mises à jour == 1, sinon 409/400
```
Alternative verrou pessimiste : `SELECT stock FROM articles WHERE id = :id FOR UPDATE;` dans une transaction courte. Comparer : atomique sans verrou explicite, meilleure concurrence, pas de lecture préalable nécessaire ; `FOR UPDATE` utile si logique complexe entre lecture et écriture. `SKIP LOCKED` pour consommer une file de jobs (`SELECT ... FOR UPDATE SKIP LOCKED LIMIT 10`).

### Exercice 8 — Upsert (idempotence d'un traitement)
```sql
INSERT INTO traitements (message_id, statut, traite_le)
VALUES (:messageId, 'OK', now())
ON CONFLICT (message_id) DO NOTHING;
-- si 0 ligne insérée → message déjà traité → ignorer
```
Contrainte unique sur `message_id` = socle de l'idempotent consumer.

### Exercice 9 — Analyse de requête lente
```sql
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM commandes
WHERE lower(statut) = 'confirmee' AND cree_le > now() - interval '30 days'
ORDER BY cree_le DESC
LIMIT 20;
```
Constats probables : `Seq Scan` sur `commandes` (pas d'index sur `lower(statut)`, faible sélectivité), `Sort` coûteux. Solutions : index sur expression `(lower(statut), cree_le DESC)` ou normaliser `statut` (valeurs déjà en majuscules), index partiel `WHERE statut = 'CONFIRMEE'`, éviter les fonctions sur colonne indexée, sélectionner seulement les colonnes utiles (pas `*`), vérifier les statistiques (`ANALYZE`).

### Exercice 10 — Modèle & migration sans downtime
Ajouter `date_livraison` nullable à `commandes` :
```sql
-- V2 (expand)
ALTER TABLE commandes ADD COLUMN date_livraison TIMESTAMPTZ;
CREATE INDEX CONCURRENTLY idx_commandes_date_livraison ON commandes(date_livraison)
  WHERE date_livraison IS NOT NULL;
```
Déployer le code qui lit/écrit la colonne si présente (rétrocompatible), backfill par lots, puis plus tard (V3 contract) ajouter contrainte/défaut/supprimer l'ancien si besoin. `CONCURRENTLY` ne peut pas être dans une transaction → config Flyway/script séparé (`flyway` exécute chaque migration dans une transaction par défaut ; utiliser `executeInTransaction=false` ou script hors transaction).

---

## 5. Exercices de code à blanc (Java / Spring)

### Ex. 1 — Écrire un endpoint REST de création avec validation et 201 + Location
```java
@RestController
@RequestMapping("/api/v1/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService service;
    @PostMapping
    @PreAuthorize("hasAuthority('ARTICLE_CREATE')")
    public ResponseEntity<ArticleResponse> creer(@Valid @RequestBody ArticleRequest req) {
        ArticleResponse cree = service.creer(req);
        return ResponseEntity.created(URI.create("/api/v1/articles/" + cree.id())).body(cree);
    }
}
```
Savoir expliquer chaque annotation, pourquoi pas d'entité en entrée/sortie, `@Valid`, le statut 201, le `Location`.

### Ex. 2 — `@RestControllerAdvice` avec ProblemDetail
```java
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            "La requête contient des champs invalides.");
        pd.setTitle("Validation échouée");
        pd.setProperty("code", "VALIDATION_ECHOUEE");
        pd.setProperty("requestId", MDC.get("traceId"));
        pd.setProperty("erreurs", ex.getBindingResult().getFieldErrors().stream()
            .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage,
                (a, b) -> a)));
        return pd;
    }
}
```
Savoir : RFC 9457, pas de stacktrace, `@ResponseStatus` ou `ResponseEntity`, cohérence du format 401/403, gestion des autres exceptions.

### Ex. 3 — Configuration Spring Security stateless avec filtre JWT
Voir fichier 04 Q2/Q16 ; savoir écrire `SecurityFilterChain`, `PasswordEncoder`, `AuthenticationManager` (`AuthenticationConfiguration`), placer le filtre, gérer entry point/access denied, `@EnableMethodSecurity`.

### Ex. 4 — `Specification` + pagination + tri whitelist
Voir fichier 03 Q12/Q13 ; savoir écrire une `Specification`, un `Pageable` validé, retourner `PageResponse`.

### Ex. 5 — Consumer Kafka idempotent
```java
@KafkaListener(topics = "commandes", groupId = "facturation")
@Transactional
public void consommer(ConsumerRecord<String, CommandeCreeeEvent> rec) {
    if (!processedMessageRepository.enregistrerSiAbsent(rec.value().messageId())) {
        return; // déjà traité (ON CONFLICT DO NOTHING)
    }
    facturationService.facturer(rec.value());
}
```
Savoir : idempotence en base (unique + même transaction), commit d'offset après traitement (ack mode), DLQ pour les échecs définitifs, ordre par clé.

### Ex. 6 — Implémenter un cache LRU thread-safe (classique)
```java
public class LruCache<K, V> {
    private final int capacity;
    private final Map<K, V> map;
    public LruCache(int capacity) {
        this.capacity = capacity;
        this.map = new LinkedHashMap<>(16, 0.75f, true) { // accessOrder = true
            @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }
    public synchronized V get(K key) { return map.get(key); }
    public synchronized void put(K key, V value) { map.put(key, value); }
}
```
Ou `Collections.synchronizedMap(new LinkedHashMap<>(..., true) {...})` ; pour la concurrence : `ConcurrentHashMap` + file d'ordre, ou Caffeine. Savoir expliquer l'ordre d'accès, l'éviction, la synchronisation.

### Ex. 7 — Producteur-consommateur avec `BlockingQueue`
```java
BlockingQueue<Tache> file = new ArrayBlockingQueue<>(100);
// producteur
file.put(tache); // bloque si pleine (backpressure)
// consommateur
Tache t = file.take(); // bloque si vide
```
Savoir expliquer `put`/`offer(timeout)` vs `add` (exception), `take`/`poll`, arrêt propre (poison pill/interruption), plusieurs consommateurs, différences avec `ExecutorService`.

### Ex. 8 — Fusionner deux listes triées / inverser une liste / détecter un cycle (classiques algo)
- Fusion : deux pointeurs O(n+m) ; inversion in-place : deux pointeurs ; cycle liste chaînée : Floyd (tortue/lapin) O(n) O(1) ; anagrammes : compteur/fréquences ; deux sommes : HashMap O(n) ; top K fréquents : PriorityQueue/HashMap ; BFS/DFS graphe ; DP simple (fibonacci, escaliers, sac à dos) — révise les bases si l'entretien comporte un live coding.

### Ex. 9 — Requête JPA avec `@EntityGraph` et DTO (sans N+1)
```java
@EntityGraph(attributePaths = {"client", "lignes"})
@Query("select c from Commande c where c.statut = :statut")
Page<Commande> findByStatutAvecDetails(@Param("statut") StatutCommande statut, Pageable pageable);
```
⚠️ Attention : `@EntityGraph` avec collection + pagination génère un count + requêtes séparées (vérifier avec logs SQL) ; pour un DTO pur, préférer `select new ...`.

### Ex. 10 — Test d'intégration MockMvc sécurisé (extrait)
```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ArticleIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper; // Jackson 3 si tools.jackson
    @Test
    @WithMockUser(authorities = "ARTICLE_CREATE")
    void creer_article_retourne_201() throws Exception {
        mvc.perform(post("/api/v1/articles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"libelle":"Stylo","prix":1.50,"categorie":"PAPETERIE","stock":10}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.libelle").value("Stylo"));
    }
}
```
Savoir expliquer `@WithMockUser` vs JWT réel, `@Transactional` rollback, `ObjectMapper` de Jackson 3 (`tools.jackson.databind.ObjectMapper` dans Boot 4 — vérifier l'import exact de ton projet), `jsonPath`, `header`.
