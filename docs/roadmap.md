# Feuille de route

> Pistes d'évolution classées par priorité et par horizon. Chaque proposition indique le
> bénéfice attendu, les points d'attention et un critère d'acceptation. Dernière mise à jour :
> 20 décembre 2026.

---

## 1. Principes

- **Pas de fonctionnalité sans test** : toute évolution suit la Definition of Done de
  [`guide-reference-futurs-projets.md`](guide-reference-futurs-projets.md).
- **Pas de migration modifiée** : toute évolution de schéma passe par `V2`, `V3`…
- **Pas de secret dans le dépôt**.
- Priorité aux évolutions qui renforcent la **sécurité**, l'**exploitabilité** et la
  **transmissibilité**, avant les ajouts cosmétiques.

---

## 2. Court terme (prochaines semaines)

### 2.1 Couverture de tests mesurée

| | |
|---|---|
| **Bénéfice** | Rendre visible ce qui n'est pas testé, prévenir les régressions |
| **Mise en œuvre** | Plugin JaCoCo, rapport HTML, seuil de build |
| **Points d'attention** | Exclure les `record`/DTO triviaux ; viser 80 % de lignes sur `service` et `security` |
| **Acceptation** | `mvnw.cmd verify` produit `target/site/jacoco/index.html`, seuil respecté |

### 2.2 Tests de contrat OpenAPI

| | |
|---|---|
| **Bénéfice** | Garantir que le contrat publié correspond au comportement réel |
| **Mise en œuvre** | Export de `/v3/api-docs`, validation des réponses (Schemathesis ou test custom) |
| **Acceptation** | Les 45 endpoints sont validés contre le schéma, en succès et en erreur |

### 2.3 Pagination par curseur pour les grosses listes

| | |
|---|---|
| **Bénéfice** | Performances stables sur les volumes élevés (au-delà de quelques milliers de lignes) |
| **Mise en œuvre** | Paramètre `apres=<id|date>` + `size`, réponse `{contenu, curseurSuivant}` |
| **Points d'attention** | Conserver la pagination par page pour la compatibilité ; index adaptés |
| **Acceptation** | Aucune requête `OFFSET` sur les listes à fort volume ; tests de non-régression |

### 2.4 Audit des actions d'administration

| | |
|---|---|
| **Bénéfice** | Tracer qui a créé/modifié/supprimé un utilisateur, un rôle, une permission |
| **Mise en œuvre** | Table `journal_audit` (`acteur`, `action`, `cible`, `avant`, `apres`, `requestId`, `date`) + service |
| **Points d'attention** | Ne jamais journaliser de mot de passe ni de jeton ; purge/rotation |
| **Acceptation** | Chaque écriture d'administration produit une ligne consultable par un ADMIN |

---

## 3. Moyen terme (1 à 3 mois)

### 3.1 Rafraîchissement et rotation côté client

| | |
|---|---|
| **Bénéfice** | Réduire les déconnexions et la charge de connexion |
| **Mise en œuvre** | Intercepteur front (401 → un seul `rafraichir` → rejeu), verrou pour éviter les appels concurrents |
| **Points d'attention** | Un refresh token ne sert qu'une fois ; prévoir la course entre onglets |
| **Acceptation** | Aucune boucle de refresh, aucune révocation involontaire en cas d'onglets multiples |

### 3.2 Rate limiting et protection anti-bruteforce

| | |
|---|---|
| **Bénéfice** | Protéger `/auth/connexion` et `/auth/rafraichir` |
| **Mise en œuvre** | Bucket4j (en mémoire ou Redis), limite par IP + email, en-têtes `Retry-After` |
| **Points d'attention** | Ne pas révéler l'existence d'un compte ; réponse 429 au format `ProblemDetail` |
| **Acceptation** | Au-delà de N tentatives, 429 `TROP_DE_REQUETES` avec `requestId` |

### 3.3 Cache des lectures

| | |
|---|---|
| **Bénéfice** | Accélérer les listes et référentiels peu changeants (rôles, permissions, catégories) |
| **Mise en œuvre** | `@Cacheable` (Caffeine en local, Redis en multi-instances), invalidation sur écriture |
| **Points d'attention** | Ne jamais mettre en cache une réponse dépendante de l'utilisateur sans clé adaptée |
| **Acceptation** | Test de fraîcheur après modification ; latence mesurée avant/après |

### 3.4 Observabilité de production

| | |
|---|---|
| **Bénéfice** | Diagnostiquer vite, alerter utile |
| **Mise en œuvre** | Micrometer + Prometheus, logs JSON, métriques HTTP (`http.server.requests`), tableau de bord |
| **Points d'attention** | Ne pas exposer `/actuator/*` publiquement hors `health` |
| **Acceptation** | Métriques disponibles, alerte sur taux d'erreur 5xx et latence p95 |

### 3.5 Tests de charge

| | |
|---|---|
| **Bénéfice** | Connaître les limites avant la production |
| **Mise en œuvre** | Gatling ou JMeter : listes paginées, création de commandes, upload |
| **Points d'attention** | Base et disque isolés ; ne pas polluer la base de dev |
| **Acceptation** | Rapport de charge avec débit, p95, taux d'erreur, goulots identifiés |

---

## 4. Long terme (3 à 12 mois)

### 4.1 Déploiement conteneurisé

| | |
|---|---|
| **Bénéfice** | Reproductibilité, scalabilité, intégration CI/CD |
| **Mise en œuvre** | `Dockerfile` multi-étapes (build Maven + runtime JRE), `docker-compose` (API + PostgreSQL), healthcheck |
| **Points d'attention** | Utilisateur non root, volume pour `uploads`, secrets par variables |
| **Acceptation** | `docker compose up` démarre une API fonctionnelle, healthcheck vert |

### 4.2 CI/CD

| | |
|---|---|
| **Bénéfice** | Empêcher les régressions, automatiser les livraisons |
| **Mise en œuvre** | GitHub Actions/GitLab CI : `mvnw verify`, PostgreSQL en service, publication du JAR/image |
| **Points d'attention** | Secrets CI, base de test éphémère, cache Maven |
| **Acceptation** | Pipeline vert sur chaque PR, artefact publié sur tag |

### 4.3 Multi-tenant ou multi-organisations

| | |
|---|---|
| **Bénéfice** | Servir plusieurs clients avec isolation des données |
| **Mise en œuvre** | Colonne `organisation_id` + filtre Hibernate, ou schéma par tenant |
| **Points d'attention** | Impact fort sur toutes les requêtes, les index et les tests ; à décider tôt |
| **Acceptation** | Aucune fuite de données entre organisations (tests dédiés) |

### 4.4 Messagerie et traitement asynchrone

| | |
|---|---|
| **Bénéfice** | Découpler les traitements longs (génération de factures, notifications, miniatures) |
| **Mise en œuvre** | Événements Spring (`ApplicationEventPublisher`) puis broker (RabbitMQ/Kafka) |
| **Points d'attention** | Idempotence des consommateurs, gestion des échecs, ordre |
| **Acceptation** | Un échec de traitement n'affecte pas la réponse HTTP ; reprise possible |

### 4.5 Recherche plein texte

| | |
|---|---|
| **Bénéfice** | Recherche pertinente sur de gros catalogues |
| **Mise en œuvre** | Index PostgreSQL `tsvector` + `GIN`, ou moteur externe (OpenSearch) |
| **Points d'attention** | Accents, langue française, synonymes |
| **Acceptation** | Recherche classée par pertinence, temps de réponse mesuré |

### 4.6 Génération de documents

| | |
|---|---|
| **Bénéfice** | Factures/PDF de commandes |
| **Mise en œuvre** | OpenPDF ou iText, gabarit, stockage via le pipeline `Fichier` |
| **Points d'attention** | Numérotation légale, conservation, droits d'accès |
| **Acceptation** | PDF téléchargeable, métadonnées cohérentes, test de contenu |

---

## 5. Dette technique et qualité continue

| Sujet | Priorité | Action |
|---|---|---|
| Couverture non mesurée | Haute | JaCoCo + seuil |
| Smoke test hors dépôt | Moyenne | Versionner dans `scripts/` avec variables d'environnement |
| Analyse de vulnérabilités | Haute | OWASP Dependency-Check ou Dependabot |
| Formatage automatique | Moyenne | Spotless + google-java-format ou palantir-java-format |
| Analyse statique | Moyenne | SpotBugs + PMD, règles adaptées |
| Tests de mutation | Basse | PITest sur les services critiques |
| Documentation des décisions | Moyenne | ADR (`docs/adr/`) pour les choix structurants |
| Accessibilité / i18n des messages | Basse | Externaliser les messages d'erreur si multi-langue |

---

## 6. Ce qui n'est **pas** prévu

- Microservices : le périmètre ne le justifie pas ; un monolithe modulaire bien testé est plus
  simple à exploiter.
- Refonte GraphQL : REST couvre les besoins et le contrat OpenAPI est déjà exploitable.
- Base NoSQL : les relations et contraintes sont fortement relationnelles.
- Authentification par session serveur : le modèle stateless JWT + refresh est assumé.

---

## 7. Critères de passage en production

- [ ] `mvnw.cmd clean verify` vert, couverture ≥ seuil.
- [ ] Smoke test complet sur une base recréée.
- [ ] Sauvegarde/restauration testées.
- [ ] `JWT_SECRET` et identifiants fournis par l'environnement.
- [ ] Swagger et seed désactivés (`SPRING_PROFILES_ACTIVE=prod`).
- [ ] CORS limité aux origines réelles.
- [ ] Logs et métriques collectés, alertes configurées.
- [ ] Procédure de rotation de `JWT_SECRET` et de révocation des sessions documentée.
- [ ] Runbook d'incident (base indisponible, disque plein, fuite de secret).
