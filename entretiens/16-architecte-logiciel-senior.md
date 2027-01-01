# 16 — Architecte logiciel senior

> Ce module prépare aux entretiens de **Tech Lead / Architecte logiciel / Architecte solution** (et à la partie « architecture » des entretiens senior).
> Un architecte n'est pas celui qui dessine le plus de boîtes : c'est celui qui **prend et documente des décisions techniques sous contraintes**, en maximise la valeur métier, la qualité et la soutenabilité, et qui **fait adopter** ces décisions par les équipes.
> Réflexe attendu en entretien : **contexte → exigences (qualité/SLO) → options → compromis → décision (ADR) → conséquences → mesure → évolution**.

---

## 1. Le rôle et la posture

### Q1. Qu'est-ce qu'un architecte logiciel ? Comment le distinguer d'un développeur senior, d'un tech lead, d'un architecte solution ou d'un architecte d'entreprise ?
| Rôle | Périmètre | Question à laquelle il répond | Horizon |
|---|---|---|---|
| **Développeur senior** | Un composant / un service / une feature complexe | « Comment bien construire ceci ? » | Semaines–mois |
| **Tech lead** | Une équipe et son périmètre technique | « Quelle est la meilleure décision technique au quotidien pour l'équipe ? » | Mois–trimestres |
| **Architecte logiciel** | Un produit applicatif ou un système, ses **attributs de qualité** et son évolution | « Quelles structures et quels compromis permettent de tenir les exigences (perf, sécu, dispo, coût, maintenabilité) ? » | Trimestres–années |
| **Architecte solution** | Un projet/client, intégration d'applications hétérogènes et de fournisseurs | « Comment faire tenir ce projet dans le SI existant ? » | Projet |
| **Architecte d'entreprise** | Le SI dans son ensemble, cartographie, standards, portefeuille | « Le SI est-il aligné avec la stratégie et cohérent globalement ? » | Années |
| **Architecte technique / cloud / data / sécurité** | Spécialisation transversale | Domaine dédié | Variable |

**Ce qu'un architecte logiciel fait :**
- Traduire les exigences fonctionnelles et non fonctionnelles en **structures** (modules, services, couches, données, APIs, événements) et en **contraintes**.
- **Décider** et **documenter** (ADR) : alternatives, compromis, conséquences, réversibilité.
- **Évaluer** : revues d'architecture, analyses de risques, ATAM, PoC/spikes, prototypes jetables.
- **Accompagner** : conseil, revue de code ciblée, pair design, montée en compétence, alignement des équipes.
- **Surveiller** : dette technique, métriques (DORA, SLO, coût), dérives, dette de documentation, veille.
- **Arbitrer** en cas de désaccord, avec des faits et des critères, pas à l'autorité.

**Ce qu'il ne fait pas :**
- Dessiner à l'avance tous les détails d'un système qu'il ne comprend pas.
- Décider seul sans consulter ceux qui feront tourner le système.
- Imposer des technologies à la mode sans lien avec le contexte.
- Rester un « comité » déconnecté du code (ivory tower).
- Faire le travail de chef de projet ou de manager d'équipe (même s'il collabore).

### Q2. Quelles compétences doit avoir un architecte logiciel senior ?
| Dimension | Compétences clés | Preuves attendues en entretien |
|---|---|---|
| **Technique** | Java/Spring expertise, données, SQL, sécurité, réseaux, cloud, conteneurs, messaging, perf, observabilité | Explique les mécanismes sous-jacents (pas seulement les noms d'outils) |
| **Architecturale** | Attributs de qualité, styles, DDD stratégique, patterns distribués, évolution, intégration | Sait comparer 2–3 options et expliciter les compromis |
| **Systémique** | Pense en système : flux, dépendances, boucles de rétroaction, défaillances en cascade, coûts | Raisonne en « qu'est-ce qui casse ? » avant « quelle techno ? » |
| **Business** | Comprend le domaine, le modèle économique, les contraintes réglementaires, la priorité de la valeur | Relie chaque choix à un impact métier/risque/coût |
| **Leadership** | Influence sans autorité, communication écrite et orale, coaching, gestion des parties prenantes | Exemples de décisions adoptées, d'équipes accompagnées, de conflits résolus |
| **Gouvernance** | ADR, revues, standards, dette, risques, conformité, mesure | Sait dire comment il suit et fait évoluer les décisions |
| **Éthique** | Sécurité, vie privée, sobriété, accessibilité, usage responsable | Intègre ces dimensions par défaut, pas en annexe |

### Q3. Comment un architecte passe-t-il d'une idée à une décision retenue par les équipes ?
Processus type (à adapter à la taille) :
1. **Écouter et cadrer** : quel problème métier/technique ? Qui sont les parties prenantes ? Quelles sont les contraintes (budget, délais, réglementation, compétences, existant) ?
2. **Rendre les exigences explicites** : exigences fonctionnelles clés, **attributs de qualité mesurables** (SLO, RTO, RPO, latence, débit, sécurité, coût), contraintes techniques, hypothèses, risques.
3. **Explorer les options** (au moins 2, idéalement 3) : ne pas tomber amoureux de la première. Pour chacune : avantages, inconvénients, coût, risques, réversibilité.
4. **Prototyper si l'incertitude est forte** : spike limité dans le temps, critères de sortie explicites, résultat documenté (ce n'est pas un projet caché).
5. **Décider et documenter** : ADR avec contexte, décision, alternatives, conséquences. Faire relire par les parties concernées (dont les équipes qui l'implémenteront et l'exploiteront).
6. **Communiquer** : expliquer le **pourquoi**, pas seulement le **quoi** ; adapter le message à l'audience (direction : coût/risque/délai ; équipe : design concret).
7. **Accompagner l'implémentation** : revues, archivage des règles de dépendance (ArchUnit), exemples, pair design, checklists.
8. **Mesurer et réviser** : les décisions ont une durée de vie ; revoir quand les hypothèses changent, documenter les décisions remplacées (*superseded*).

**⚠️ Piège classique :** l'architecte qui produit un document de 80 pages et le jette par-dessus le mur. Un ADR de 1 page relu par l'équipe vaut mieux qu'un « blueprint » que personne ne lit.

---

## 2. Exigences et attributs de qualité

### Q4. Quels attributs de qualité (NFR) faut-il considérer, et comment les rendre **mesurables** ?
Un attribut non mesuré n'est pas une exigence, c'est un vœu. Formule toujours un **scénario de qualité** avec 6 éléments : **source → stimulus → artefact → environnement → réponse → mesure**.

| Attribut | Question | Exemples de métriques / cibles | Piège |
|---|---|---|---|
| **Disponibilité** | Le service est-il là quand on en a besoin ? | 99,9 % sur 30 jours glissants ; RTO/RPO ; taux d'erreur | Confondre disponibilité technique et disponibilité perçue (SLO par parcours) |
| **Performance** | Répond-il assez vite ? | Latence p95/p99 < 300 ms ; débit 500 req/s ; temps de traitement batch | Moyenne au lieu de p95/p99 ; ignorer la charge de pointe |
| **Scalabilité** | Tient-il la croissance ? | Passage de X à 10× en ajoutant des instances ; coût marginal par requête | Confondre scalabilité et performance ; ignorer la base |
| **Sécurité** | Résiste-t-il aux menaces ? | Couverture des contrôles (ASVS), temps de remédiation CVE critiques < 7 j, 0 secret dans le code | La traiter après le développement |
| **Confidentialité / vie privée** | Les données sont-elles protégées et utilisées conformément ? | Chiffrement, minimisation, durée de conservation, traçabilité des accès | Journaliser des PII |
| **Fiabilité / intégrité** | Les données sont-elles exactes et cohérentes ? | Taux de perte de messages = 0 ; réconciliation ; idempotence | Confondre avec la disponibilité |
| **Maintenabilité** | Peut-on le faire évoluer sans casser ? | Temps de mise en œuvre d'un changement type ; couverture ciblée ; complexité ; DORA lead time | Mesurer la couverture globale sans regarder le code critique |
| **Testabilité** | Peut-on le vérifier ? | Tests automatisés par exigence ; temps de la suite ; tests de contrat | Tests e2e fragiles en unique filet |
| **Observabilité** | Peut-on comprendre ce qui se passe ? | % de requêtes tracées, temps médian de diagnostic, qualité des dashboards | Instrumenter à la fin |
| **Évolutivité / extensibilité** | Peut-on ajouter des fonctionnalités ? | Délai d'ajout d'un champ/endpoint/services ; nombre de points de modification | Sur-abstraction « au cas où » |
| **Interopérabilité** | S'intègre-t-il facilement ? | Contrats stables, standards ouverts, versioning | Formats propriétaires sans raison |
| **Coût (FinOps)** | Combien coûte-t-il à l'usage ? | Coût par requête/tenant/mois ; % de gaspillage ; coût de sortie | Optimiser le serveur et ignorer le stockage/egress |
| **Soutenabilité / Green IT** | Quel est son empreinte ? | kWh / 1 000 requêtes ; intensité carbone ; durée de vie du matériel | Effet de mode sans mesure |
| **Conformité / auditabilité** | Respecte-t-il les obligations ? | Preuves disponibles, séparation des tâches, piste d'audit, DPA | Découvrir les obligations à l'audit |
| **Ergonomie / accessibilité** (si front) | Utilisable par tous ? | WCAG 2.2 AA, temps de parcours | Ignorer l'accessibilité |

**Exemple de scénario de qualité bien formé :**
> « Lors d'un pic de trafic de 3× la charge nominale (source : marketing, stimulus), le service de commandes (artefact), en production (environnement), doit maintenir un taux d'erreur < 0,5 % et une latence p95 < 500 ms (réponse) et un débit de 1 500 req/s (mesure) ; en cas de dépassement, il rejette proprement en 429/503 avec `Retry-After` sans perdre les commandes déjà acceptées. »

### Q5. Quels attributs se **opposent** typiquement ? Comment arbitrer ?
| Paire en tension | Exemple | Arbitrage possible |
|---|---|---|
| **Sécurité ↔ ergonomie** | MFA obligatoire vs friction | MFA adaptatif (risque), passkeys, sessions courtes, SSO |
| **Cohérence forte ↔ disponibilité/latence** | Stock exact vs promesse de vente | Baisser le niveau de cohérence là où le métier l'accepte ; sinon changer les frontières de service |
| **Performance ↔ coût** | Cache Redis + réplicas vs budget | Mesurer le p95, dimensionner sur la vraie courbe de charge, cache seulement là où il y a un gain prouvé |
| **Time-to-market ↔ dette technique** | MVP rapide | Dette explicite, bornée, suivie ; remboursement planifié ; feature flags |
| **Simplicité ↔ évolutivité** | Monolithe modulaire vs microservices | Extraire seulement le module qui a un besoin démontré (scaling, équipe, cycle de vie) |
| **Flexibilité ↔ complexité** | Abstraction pour changer de DB | YAGNI : une abstraction coûte ; ne la faire que si le changement est plausible et coûteux |
| **Observabilité ↔ coût/confidentialité** | 100 % des traces | Échantillonnage (tête/queue), logs structurés sans PII, rétention différenciée |
| **Isolation ↔ mutualisation (multi-tenant)** | Base par tenant vs pool | Segmentation par risque/coût ; RLS + tests ; isoler les gros comptes |
| **Résilience ↔ coût** | Multi-région actif-actif | Définir RTO/RPO et le coût de l'indisponibilité ; multi-AZ par défaut, multi-région si justifié |

**Méthode d'arbitrage :** quantifier l'impact de chaque option sur les attributs **prioritaires** (les ASR — *Architecturally Significant Requirements*), expliciter ce qu'on **sacrifie**, tester la **réversibilité** (coût du changement d'avis), consulter les parties prenantes, décider et documenter. Ne pas chercher l'optimum théorique : chercher la **meilleure décision dans le contexte**.

### Q6. Qu'est-ce qu'une *Architecturally Significant Requirement* (ASR) ?
C'est une exigence qui a un **impact structurant** sur l'architecture : elle force un choix de style, de technologie, de découpage, de déploiement ou de contrat. Exemples :
- « 99,99 % de disponibilité » → multi-AZ, redondance, pas de point unique, tests de bascule.
- « Les données des clients européens ne quittent pas l'UE » → régions, chiffrement, fournisseurs, DPA.
- « Traiter 50 000 messages/s » → partitioning, broker, backpressure, batch.
- « L'auditeur doit prouver qui a modifié quoi pendant 7 ans » → piste d'audit immuable, rétention, horodatage.
- « Les équipes doivent déployer indépendamment » → un découpage par domaine, CI/CD, contrats.
- « Migration d'un système en 12 mois sans interruption » → strangler, coexistence, compatibilité de schéma.

**Méthode :** lister les exigences, marquer celles qui changent l'architecture, les transformer en scénarios de qualité mesurables, vérifier que l'architecture y répond (traçabilité). Les exigences non structurantes sont traitées au niveau de la conception détaillée.

### Q7. Quels sont les pièges des exigences non fonctionnelles en entretien ?
- **Répondre avec des technologies au lieu de qualités** : « j'utilise Kafka » n'est pas une réponse à « comment tenez-vous la charge ? ».
- **Ne pas chiffrer** : « ça doit être rapide » → demande : « combien, pour quel volume, à quel percentile, en pointe ? »
- **Confondre objectif et moyen** : « il faut du microservice » n'est pas un objectif ; l'objectif est peut-être « déployer sans coordination entre 4 équipes ».
- **Oublier les contraintes non techniques** : compétences de l'équipe, budget, legacy, délais, réglementation, culture. Une architecture techniquement parfaite que l'équipe ne peut pas maintenir est un échec.
- **Traiter la sécurité, la conformité et l'exploitation comme des « après »**.

---

## 3. Méthodes, documentation et évaluation d'architecture

### Q8. Quelles vues d'architecture présenter ? (C4, 4+1, arc42, diagrammes)
**Modèle C4 (Simon Brown)** — 4 niveaux, adaptés à l'audience :
1. **Context** : le système dans son environnement (utilisateurs, autres systèmes). Vue direction.
2. **Container** : applications, services, bases, brokers, front, stockage (unités déployables). Vue équipe/architecte.
3. **Component** : composants internes à un conteneur (contrôleurs, services, repositories, gateways). Vue développeur.
4. **Code** : classes/diagrammes UML si nécessaire (souvent généré, rarement maintenu à la main).

Compléter par : **vues dynamiques** (séquences des parcours critiques : login, commande, paiement), **vue de déploiement** (environnements, zones, nœuds, réseau, observabilité), **vue des données** (modèle, flux, propriété, rétention), **vue de sécurité** (zones de confiance, flux, contrôles), **vue des décisions** (ADR).

**4+1 (Kruchten)** (vocabulaire académique/entreprise) : logique, processus, développement, physique + scénarios. Proche de C4 mais moins répandu dans les équipes agiles.

**arc42** : template de documentation structuré en 12 sections (introduction, objectifs, contraintes, contexte, building blocks, runtime, déploiement, concepts transverses, décisions, qualité, risques, glossaire). Utile comme trame pour un document d'architecture complet.

**Bonnes pratiques :**
- **Une vue = une question** de l'audience ; pas de diagramme fourre-tout.
- Légender : périmètre, source, date, statut, décisions associées.
- **Diagrammes as code** (Structurizr DSL, PlantUML, Mermaid) versionnés dans le dépôt, générés en CI → pas de dérive, revue en PR.
- Durée de vie : un diagramme non daté est un piège ; mets à jour ou marque obsolète.
- **Éviter** : le diagramme qui ne correspond pas au code, les boîtes sans responsabilité, les flèches sans protocole, les diagrammes « décoratifs ».

### Q9. Qu'est-ce qu'un ADR ? Comment l'écrire et le gouverner ?
**ADR (Architecture Decision Record)** : document court (1–2 pages) qui capture **une** décision structurante et son contexte. Rend les décisions traçables pour l'onboarding, les revues et les audits.

**Format courant (MADR / Nygard) :**
```markdown
# ADR-004 : JWT court + refresh token opaque haché plutôt que session serveur

- Statut : Accepté (remplace ADR-002) — 2026-01-15
- Décideurs : équipe API, architecte, RSSI
- Contexte : API stateless, clients SPA/mobile, exigence de révocation rapide
- Options envisagées :
  1. Session serveur en Redis — révocation immédiate, mais dépendance Redis, états serveur
  2. JWT long sans refresh — simple, mais révocation impossible et vol long
  3. JWT court 15 min + refresh opaque haché, rotation, détection de réutilisation
- Décision : option 3.
- Conséquences :
  + API scalable sans état de session, révocation via refresh, rotation en base
  - Rechargement utilisateur par requête (coût DB accepté), nécessite une purge des refresh expirés
  - Une seule clé JWT aujourd'hui → prévoir `kid`/rotation (ADR-007)
- Suivi : tests d'intégration AuthSecuriteIntegrationTest ; métrique de temps de login.
```

**Gouvernance légère :**
- Dépôt `docs/adr/` versionné, numérotation séquentielle (`0001-...`), statut (`proposé`, `accepté`, `rejeté`, `remplacé`, `obsolète`).
- Un ADR par décision **structurante** (pas chaque choix de libellé de méthode).
- Les décisions **faibles** (réversibles à faible coût) n'ont pas besoin d'ADR complet : une note de PR suffit.
- Les ADR sont **relus** par les parties concernées ; les ADR remplacés restent dans l'historique (traçabilité).
- Revue périodique : les hypothèses ont-elles changé ? (`superseded` par un nouvel ADR, jamais réécrire l'ancien).

**⚠️ Pièges audit :** décisions non tracées, ADR jamais relus, ADR qui n'explique pas les **alternatives** ni les **conséquences négatives**. Un ADR sans inconvénients est un argumentaire commercial, pas une décision.

### Q10. Qu'est-ce que la méthode ATAM ? Comment évaluer une architecture ?
**ATAM (Architecture Tradeoff Analysis Method)** — SEI/CMU. Objectif : évaluer une architecture au regard des exigences de qualité, identifier les risques et les compromis, **tôt**, avant que le coût des erreurs soit élevé.

**Étapes simplifiées (1–2 jours) :**
1. **Présenter la méthode et les parties prenantes** (métier, exploitation, sécurité, dev).
2. **Présenter le contexte métier et les objectifs** (ce qui est important, contraintes).
3. **Présenter l'architecture** (vues C4, flux, déploiement).
4. **Identifier les approches et utilités architecturales** (tactiques : réplication, cache, file, circuit breaker, chiffrement, découplage).
5. **Générer des arbres d'utilité** (utilities trees) : attribut → sous-attributs → scénarios concrets mesurables.
6. **Analyser des scénarios** : pour chaque scénario de qualité, décrire la réponse de l'architecture, identifier **risques** (R), **points de sensibilité** (S — un élément qui affecte un attribut), **compromis** (T — deux attributs dépendant du même choix).
7. **Brainstorm d'évaluation** : scénarios proposés par les parties prenantes (pas seulement l'équipe).
8. **Présenter les résultats** : risques, points de sensibilité, compromis, scénarios non satisfaits, recommandations.

**Alternatives :**
- **SAAM** : plus léger, scénarios et modifications.
- **CBAM** : ajoute une analyse coût/bénéfice économique.
- **Lightweight Architecture Evaluation** : 2–4 h, 10–15 scénarios, adapté aux équipes agiles.
- **Revue d'architecture** en PR/document (pair review, checklist) pour les évolutions courantes.

**En entretien :** ne récite pas les 9 étapes ; explique **à quoi ça sert** (révéler les risques tôt, aligner les parties prenantes, objectiver les compromis) et donne un exemple de scénario analysé.

### Q11. Quels outils maintiennent l'architecture alignée avec le code ?
- **ArchUnit** : tests unitaires qui vérifient les règles de dépendance (« le domaine ne dépend pas de Spring », « les contrôleurs n'accèdent pas aux repositories », « les modules n'ont pas de cycles »). Rapide, dans la CI, très efficace.
- **Spring Modulith** : vérifie les frontières des modules, génère la documentation (C4/PlantUML) et gère les événements inter-modules.
- **Analyse de dépendances** : `mvn dependency:tree`, `jdeps`, Dependency-Cruiser (JS), SonarQube (couplage, cycles, complexité), CodeScene (hotspots).
- **Architecture as code** : Structurizr DSL, PlantUML/Mermaid générés, diagrammes versionnés et relus en PR.
- **Fitness functions** : règles automatisées qui mesurent le respect des attributs de qualité (taille des modules, temps de build, latence p95 en test de charge, budget mémoire, nombre de dépendances vulnérables, couverture des règles critiques).
- **Tech radar** : tableau `Adopt / Trial / Assess / Hold` des technologies, mis à jour et partagé, pour cadrer l'innovation et éviter le chaos.

**⚠️ Piège :** confondre la documentation et la réalité. Un diagramme qui n'est pas généré ou vérifié dérive en quelques semaines. Préfère **peu de documents, générés ou testés**.

### Q12. Comment documenter les décisions et l'architecture d'un projet existant comme `demo-rest-api` ?
- **README** : pitch, stack, démarrage, endpoints, comptes de démo.
- **docs/** : `architecture.md` (contexte, conteneurs, flux requête, choix), `securite.md` (modèle de menaces, JWT, RBAC, CORS), `tests-et-qualite.md`, `erreurs.md`, `dependances.md`, `guide-de-lecture.md`.
- **ADR** : ajouter les décisions structurantes (JWT/refresh, Flyway + `validate`, ProblemDetail, OSIV off, tri whitelist, stockage fichiers). Ton projet a déjà des choix justifiés dans les docs ; les formaliser en ADR est un excellent exercice pour un entretien architecte.
- **Diagrammes** : C4 niveau contexte/conteneur + séquence login / requête protégée / création de commande.
- **Traçabilité exigences → architecture** : montrer comment chaque exigence de sécurité/qualité est couverte (tableau).
- **Limites connues** : documenter la dette et les évolutions (voir fichier 10 et fichier 18).

---

## 4. DDD stratégique, styles et évolution

### Q13. Explique le DDD stratégique (sous-domaines, bounded contexts, context mapping).
**Domain-Driven Design** distingue le stratégique (le découpage du problème) du tactique (entités, agrégats, repositories, etc.).

- **Domaine** : le métier. **Sous-domaines** :
  - **Core domain** : le cœur différenciant (à développer en interne, avec les meilleurs experts) — ex. le moteur de tarification d'une compagnie.
  - **Supporting subdomain** : nécessaire mais pas différenciant (à construire ou adapter, souvent sur mesure).
  - **Generic subdomain** : problème connu (auth, facturation, e-mail) → acheter/réutiliser.
  Focus d'investissement : le core.
- **Bounded Context (contexte borné)** : frontière dans laquelle un modèle et un **langage ubiquitaire** (ubiquitous language) sont cohérents. « Client » n'a pas le même sens dans Ventes, Facturation, Support : ce sont plusieurs contextes, donc plusieurs modèles.
- **Context Mapping** : relations entre contextes :
  - **Partnership** : deux équipes coordonnent leurs évolutions.
  - **Customer/Supplier** : un contexte amont fournit, l'aval influence (idéalement en priorité).
  - **Conformist** : l'aval accepte le modèle amont sans le transformer.
  - **Anti-Corruption Layer (ACL)** : l'aval traduit le modèle amont dans le sien, protège son domaine.
  - **Shared Kernel** : modèle partagé entre deux contextes (couplage fort, à limiter).
  - **Published Language** : contrat public formalisé (API, schéma d'événements).
  - **Open Host Service** : un service public stable exposé à tous.
- **Event Storming** : atelier collaboratif (domaine + tech) pour explorer le domaine : événements métier (passé), commandes, agrégats, politiques, acteurs, hotspots ; sert à découvrir les bounded contexts et les flux.
- **Application** : un **monolithe modulaire** avec des modules alignés sur les contextes (Spring Modulith), ou des services si l'autonomie d'équipes/scaling le justifie. Ne pas découper par couche technique.

**⚠️ Pièges :** confondre bounded context et service ; lier un contexte à une entité (trop fin) ; le **shared kernel** déguisé en « base partagée » ; un modèle unique pour tout le SI ; ignorer le langage des métiers.

### Q14. Comment choisir un style architectural ? (tableau de décision)
| Style | Forces | Faiblesses | Quand le choisir |
|---|---|---|---|
| **Monolithe en couches** | Simple, debug facile, transactionnel | Couplage si mal discipliné, un seul rythme de déploiement | Petite équipe, domaine simple, démarrage |
| **Monolithe modulaire** (Spring Modulith) | Frontières explicites, transactions locales, un seul déploiement | Scalabilité indépendante limitée ; nécessite discipline | La plupart des cas ; alternative raisonnable aux microservices |
| **Microservices** | Déploiement/scaling indépendants, autonomie d'équipes, isolation des pannes | Complexité distribuée, cohérence éventuelle, coûts ops, contrats | Plusieurs équipes autonomes, domaines bien bornés, besoins différenciés |
| **Hexagonale / ports & adaptateurs** | Domaine isolé du framework et des IO, testable, remplaçable | Plus de classes/mappings, sur-ingénierie sur du CRUD | Domaine riche, plusieurs canaux d'entrée/sortie, longue durée de vie |
| **Clean / Onion** | Dépendances vers l'intérieur, cas d'usage explicites | Coût de structure, risque de dogmatisme | Grande longévité, beaucoup de règles métier |
| **Event-Driven** | Découplage, extensibilité, réactivité, audit naturel | Éventuel, debug/traçage, schémas, idempotence, ordering | Intégration de domaines, flux, notifications, temps réel |
| **Serverless / FaaS** | Scaling à zéro, pas d'infra, événementiel | Cold starts, limites d'exécution, lock-in, debug, coûts imprévisibles | Charges sporadiques, glue, traitement d'événements |
| **BFF / API Gateway** | Contrats adaptés aux clients, centralisation | Risque de monolithe, duplication | Plusieurs clients (web/mobile/partenaires) |
| **Cell-based** | Limite de rayon de souffle, isolation par tenant/région | Complexité de routage/exploitation | SaaS à grande échelle, exigences d'isolation fortes |
| **Service mesh** | mTLS, observabilité, trafic (canary), politiques sans code | Complexité, latence, compétences | Beaucoup de services, exigences sécurité/réseau fortes |

**Réponse attendue :** « Le style se choisit en fonction des **attributs de qualité prioritaires**, du **degré d'incertitude**, de la **taille et de l'autonomie des équipes**, de la **maturité opérationnelle** et du **coût**. Je commence simple et réversible (monolithe modulaire), et j'extrais quand un besoin démontré (scaling, équipe, cycle de vie, isolations réglementaires) le justifie. »

### Q15. Comment passer d'un monolithe aux microservices sans big-bang ?
1. **Comprendre et mesurer** : cartographier les modules, dépendances, flux, hotspots, SLO ; identifier le **candidat à l'extraction** (forte charge, équipe dédiée, cycle de vie distinct, besoin de scaling isolé, exigence réglementaire).
2. **Consolider les frontières dans le monolithe** : packages/modules explicites (Spring Modulith), API internes, événements internes, pas d'accès direct aux tables d'un autre module.
3. **Préparer la sortie** : API/événements stables, outbox si publication vers l'extérieur, contrat versionné.
4. **Extraire par strangler** : nouveau service + **anti-corruption layer** + routage progressif (gateway/feature flag). Pour les données : propriétaire unique, synchronisation par CDC/Debezium ou double écriture temporaire contrôlée, pas de base partagée à terme.
5. **Sécuriser la migration** : tests de contrat, canary, observabilité, plan de rollback, réconciliation des données, critères de succès.
6. **Décommissionner** l'ancien code, retirer le routage, simplifier.
7. **Répéter** — et s'arrêter quand le bénéfice marginal ne justifie plus le coût. Tout n'a pas besoin d'être un microservice.

**⚠️ Pièges :** extraire par entité (« service Client », « service Article ») sans comportement ; extraire un service qui a besoin de jointures synchrones avec les autres → appels en cascade ; oublier que l'équipe qui possède le service doit aussi l'exploiter ; sous-estimer les données (le vrai sujet).

### Q16. Qu'est-ce qu'une architecture événementielle ? Quels types d'événements ?
- **Event notification** : « CommandeCréée { id } » — léger, le consommateur rappelle le service (couplage temporel).
- **Event-carried state transfer** : l'événement porte les données nécessaires (moins de rappels, mais volumineux, risque de PII et de schéma figé).
- **Event sourcing** : les événements sont la **source de vérité**, l'état est reconstruit par replay (audit complet, temporalité, projections ; complexité de versionnement, snapshots, RGPD).
- **Domain event** vs **integration event** : interne au contexte (peut évoluer) vs externe (contrat public, versionné, stable).
- **Bonnes pratiques** : schéma compatible (registre Avro/JSON Schema/Protobuf ; règles de compatibilité), **outbox** pour la publication fiable, **idempotence**, **ordre par clé**, gestion du **replay**, **DLQ** et surveillance du **lag**, traçabilité (traceId propagé), sécurité (TLS, ACL par topic, pas de secrets/PII dans les payloads), **propriété du topic** (une équipe productrice).
- **Patterns associés** : CQRS (lecture/écriture séparées), saga (orchestration/chorégraphie), event storming, materialized views/projections, dead letter, claim check pour gros payloads.

**⚠️ Piège :** « événementiel » ne veut pas dire « temps réel » ni « gratuit » : cohérence éventuelle, debugging plus difficile (corrélation), rejeu à tester, versioning du schéma. Être event-driven est un choix à justifier.

### Q17. Comment concevoir une architecture multi-tenant ?
| Modèle | Isolation | Coût | Complexité | Usage |
|---|---|---|---|---|
| **Silo** (stack/DB par tenant) | Très forte | Élevé | Moyenne (provisioning, upgrade) | Grands comptes, exigences réglementaires, données sensibles |
| **Pool** (base commune, colonne `tenant_id`) | Faible à moyenne | Faible | Logique applicative + tests | Beaucoup de petits tenants, SaaS standard |
| **Bridge / hybride** | Variable selon le tenant | Optimisé | Élevée | Quelques gros comptes isolés, le reste mutualisé |
| **Schéma par tenant** | Moyenne | Moyen | Migrations multi-schémas | Offre intermédiaire |

**Points de conception :**
- **Contexte tenant** : résolu à l'entrée (sous-domaine, JWT/claim, header authentifié), propagé dans le thread (et dans les appels async/Kafka : en-tête), jamais accepté aveuglément d'un client non authentifié.
- **Défense en profondeur** : `tenant_id` dans le JWT + filtre applicatif systématique + **Row Level Security PostgreSQL** (défense en profondeur), **tests d'isolation** (un tenant ne voit jamais les données d'un autre), contraintes uniques incluant le tenant, clés d'index commençant par le tenant.
- **Fuites cross-tenant** : caches (clé tenant), logs, métriques (étiquettes), événements, exports, pièces jointes, recherche. Tester explicitement.
- **Bruit voisin** : quotas/rate limits par tenant, files et pools séparés ou pondérés pour les gros comptes, observabilité par tenant.
- **Cycle de vie** : onboarding, migration, export (portabilité RGPD), suppression complète (droit à l'effacement, sauvegardes), facturation/mesure d'usage.
- **Montée en charge** : sharding par tenant (cell-based), routage, Kafka par tenant/clé.
- **Souveraineté** : région par tenant, résidence des données.

**Exemple pour `demo-rest-api` (exercice d'entretien) :** aujourd'hui mono-organisation. Pour le multi-tenant, ajouter l'identité du tenant dans le contexte de sécurité, un filtre JPA/Hibernate ou RLS, des tests d'isolation, et revoir toutes les requêtes, caches et stockages de fichiers (chemin par tenant). Discuter du modèle silo/pool selon le besoin.

### Q18. Comment migrer un système legacy (ou un module) sans tout réécrire ?
- **Éviter la réécriture big-bang** : elle dure, elle coûte, elle tombe souvent dans le « second-system effect » (on refait les mêmes erreurs, en plus ambitieux).
- **Strangler Fig** : envelopper le legacy (gateway/proxy), extraire fonctionnalité par fonctionnalité, basculer le trafic (routing/feature flag/canary), décommissionner petit à petit.
- **Branch by Abstraction** : introduire une abstraction dans le legacy, changer l'implémentation derrière, supprimer l'ancienne. Idéal pour remplacer une lib/techno à l'intérieur d'une base existante.
- **Anti-Corruption Layer** : isoler le nouveau modèle du modèle legacy (traduction explicite).
- **Tests de caractérisation** : écrire des tests autour du comportement **existant** (même imparfait) avant de modifier, pour détecter les régressions.
- **Données** : **expand-contract** pour le schéma ; CDC/Debezium ou événements pour synchroniser ; double écriture temporaire explicitement encadrée (risque de divergence) ou meilleure approche : faire du **nouveau** système la source de vérité d'un sous-domaine et projeter vers le legacy ; réconciliation et contrôles de cohérence (jobs).
- **Migration progressive du trafic** : par pourcentage (canary), par tenant, par fonctionnalité ; critères de sortie mesurables (taux d'erreur, latence, parité fonctionnelle) ; plan de rollback.
- **Archéologie** : documentation, interviews, cartographie des flux, analyse du code et des logs, inventaire des données et de leurs usages.
- **Sécurité et conformité pendant la transition** : ne pas dupliquer les accès, gérer les secrets, tracer l'audit, tenir les engagements RGPD.
- **Mesurer** : définir la cible et des jalons, suivre la dette résiduelle, célébrer la suppression de code.

**⚠️ Pièges :** « on réécrit tout en 18 mois » ; sécuriser partiellement ; oublier les consommateurs inconnus du legacy ; sous-estimer les données et les intégrations ; créer un « legacy bis » ; ne pas prévoir la décommission (le code mort reste 5 ans).

---

## 5. Résilience, sécurité et données par conception

### Q19. Comment concevoir la résilience et la continuité d'activité ?
1. **Partir du métier** : quelles fonctions sont critiques ? Quel est le **coût** d'une indisponibilité ou d'une perte de données ? → définit les SLO, **RTO** (temps de rétablissement max) et **RPO** (perte de données max).
2. **Identifier les défaillances** (FMEA / failure modes) : composants, dépendances, modes de panne (arrêt, lenteur, erreur, corruption, partition, saturation), effets en cascade. Cartographier le **rayon de souffle** (blast radius).
3. **Concevoir pour la panne** : timeouts, retries avec backoff+jitter, circuit breakers, bulkheads, load shedding, files bornées, dégradation gracieuse, idempotence, absence de point unique, réplication, multi-AZ, partitionnement par cellules.
4. **Données** : sauvegardes **chiffrées**, **testées par restauration**, PITR, réplication, cohérence, plan de reprise, procédures de bascule (runbooks), exercices de bascule réels.
5. **Observabilité et réponse** : SLO/alertes sur symptômes (burn rate), traces, logs, dashboards, **astreinte**, gestion d'incident (rôles, communication, statut), **post-mortems sans blâme** avec actions suivies.
6. **Tester la résilience** : tests de charge, chaos engineering (latence, perte de nœuds, coupure de dépendance), game days, tests de restauration, tests de bascule, simulation de sinistre.
7. **Documenter** : PCA (plan de continuité d'activité, mode dégradé, organisation) et PRA (plan de reprise technique, procédures, RTO/RPO, contacts). Mettre à jour après chaque exercice/incident.

**Exemple de formulation attendue :** « Si la base primaire tombe, le service passe en lecture seule sur les réplicas en moins de 60 s (RTO 5 min pour l'écriture), avec une perte maximale de 0–30 s de données (RPO) ; les commandes déjà acceptées sont conservées dans le journal/outbox. Cette bascule est testée trimestriellement. »

### Q20. Comment intégrer la sécurité et la vie privée dès la conception ?
- **Threat modeling (STRIDE)** : modéliser le système (diagramme de flux + frontières de confiance), identifier les menaces par catégorie — **S**poofing, **T**ampering, **R**epudiation, **I**nformation disclosure, **D**enial of service, **E**levation of privilege —, évaluer risque et contre-mesures, prioriser, tracer.
- **Exigences de sécurité** : authentification, autorisation par ressource (anti-IDOR), validation des entrées, chiffrement en transit et au repos, gestion des secrets (Vault/KMS, jamais dans Git), journalisation d'audit, rate limiting, protection contre les abus, configuration durcie, dépendances scannées.
- **Principes** : moindre privilège, séparation des tâches, défense en profondeur, **secure by default**, **fail secure**, **zero trust** (vérifier chaque requête, ne pas faire confiance au réseau interne), surface d'attaque minimale, **privacy by design/default** (minimisation, finalité, rétention, pseudonymisation, consentement).
- **Référentiels** : **OWASP Top 10**, **OWASP ASVS** (exigences vérifiables par niveau), **OWASP SAMM** (maturité des pratiques), **NIST SSDF / CSF**, **CIS Benchmarks**, **SLSA** (intégrité de la chaîne de build), **SBOM** (CycloneDX/SPDX).
- **Cycle de vie** : revue de menace à la conception, SAST/SCA/secrets scanning en CI, tests de sécurité, DAST/pentest avant les lancements critiques, gestion des vulnérabilités avec SLA par criticité, veille CVE, réponse à incident sécurité, notification de violation (RGPD 72 h).
- **Chaîne d'approvisionnement** : dépendances épinglées, dépôts de confiance, artefacts signés (cosign/Sigstore), provenance de build, revue des nouvelles dépendances, licences.
- **Deadlines réglementaires** : AIPD/DPIA pour les traitements à risque, DPA avec les sous-traitants, transferts hors UE, registre des traitements, droits des personnes.

**⚠️ Pièges d'entretien :** « on met un WAF, donc c'est sécurisé » ; « HTTPS suffit » ; considérer la sécurité comme l'affaire du RSSI ; oublier les accès internes, les secrets, les logs, la chaîne CI/CD et les dépendances ; ne pas tester les autorisations par ressource (IDOR) ; ignorer le volet vie privée.

### Q21. Comment raisonner sur l'architecture des données ?
- **Choisir la persistance par usage** : relationnel (transactions, contraintes, jointures, cohérence forte), document (structure variable, agrégats), clé-valeur/cache (latence, sessions, compteurs), recherche (plein texte, facettes), colonne/timeseries (analytique, métriques), graphe (relations complexes), stockage objet (fichiers, sauvegardes, lacs). **Polyglot persistence** : justifié seulement si le besoin est réel (sinon coût opérationnel).
- **Propriété des données** : chaque donnée a **un propriétaire** (un service/contexte) et une source de vérité ; les autres obtiennent des copies par API/événements/projections. Pas de base partagée entre services.
- **Modélisation** : modèle transactionnel normalisé d'un côté, modèles de lecture dénormalisés de l'autre (CQRS/projections) ; index et requêtes conçus à partir des accès réels ; migrations versionnées ; contraintes d'intégrité dans la base ; rétention/PITR.
- **Cohérence** : ACID local ; cohérence éventuelle entre contextes ; idempotence, outbox, sagas ; définir ce que le métier accepte (ex. stock légèrement différé vs survente interdite).
- **Gouvernance** : catalogue de données, lignage (lineage), qualité (règles, alertes), classification (PII, secrets, données régulées), accès (IAM, masquage, rôles), jeu de données de test anonymisé, conservation et suppression, souveraineté.
- **Analytique** : séparer OLTP/OLAP (réplica, CDC vers entrepôt/lac), data mesh (propriété par domaine, contrats de données) ou entrepôt centralisé selon l'organisation ; éviter d'interroger la base de prod pour du reporting lourd.
- **IA/données non structurées** : embeddings, vector stores, RAG, gouvernance des prompts/données envoyées à des tiers, confidentialité, évaluation qualité, traçabilité.

**⚠️ Pièges :** choisir NoSQL parce que « c'est scalable » sans comprendre les requêtes ; jointuresinter-services à l'exécution ; « event sourcing » pour du CRUD ; duplication non maîtrisée sans propriétaire ; PII dans les environnements de test ; rétention infinie « au cas où » (risque RGPD/coût).

### Q22. Comment raisonner performance, scalabilité et capacité ?
1. **Définir les cibles et le profil de charge** : requêtes/s moyenne et pointe, ratio lecture/écriture, taille des payloads, latence cible (p95/p99), taux d'erreur acceptable, parcours critiques. Modéliser : utilisateurs actifs × actions/jour, pics saisonniers, tests de charge réalistes.
2. **Mesurer avant d'optimiser** : profiler (JFR, async-profiler), traces, `EXPLAIN ANALYZE`, métriques JVM/DB/pool, USE/RED. Trouver le goulot réel (CPU, mémoire, I/O, réseau, locks, GC, sérialisation, base).
3. **Connaître les lois** : **loi d'Amdahl** (le gain est limité par la partie non parallélisable), **loi de Little** (concurrence = débit × latence), **USL** (contention et cohérence limitent le scaling). En pratique : la base et les verrous sont souvent le facteur limitant.
4. **Scaler** : vertical d'abord (souvent suffisant et simple), puis horizontal pour les services **stateless** ; réplicas de lecture (accepter le lag) ; sharding/partitionnement quand une seule base ne suffit plus (choisir la clé avec soin, éviter les hotspots) ; caches (local + distribué, TTL, invalidation) ; files/async pour lisser les pointes ; CDN pour les contenus statiques.
5. **Protéger** : limites de ressources, rate limiting, quotas par tenant, load shedding, backpressure, files bornées, timeouts, circuit breakers, dégradation gracieuse (réponses simplifiées/cache).
6. **Tester** : tests de charge (montée, palier, pic, soak), critères de passage, suivi en continu des performances (budget de performance en CI pour les régressions critiques), game days.
7. **Capacité et coût** : modèle de capacité (headroom, N+1 pour la redondance), planification des pics, autoscaling avec des métriques pertinentes (pas seulement CPU), revue de coût.

**⚠️ Pièges :** optimiser sans mesure ; « horizontal scaling » sans rendre le service stateless ; base unique non traitée ; cache qui masque un bug de cohérence ; autoscaling qui réagit trop tard ou qui fait trembler la base ; ignorer les p99 et les files d'attente ; oublier que la latence réseau et les retries s'amplifient.

### Q23. Qu'est-ce que le FinOps et le Green IT pour un architecte ?
- **FinOps** : discipline de gestion des coûts cloud en continu et en équipe. Pratiques :
  - **Visibilité** : tags/étiquettes (équipe, produit, environnement, coût), allocation des coûts, dashboards, budgets et alertes, revue mensuelle.
  - **Optimisation** : right-sizing, autoscaling, arrêt des environnements non prod hors heures, réservations/engagements (savings plans), stockage et rétention adaptés, réduction de l'egress, choix de services managés vs auto-gérés selon le coût total (TCO).
  - **Unit economics** : coût par requête, par tenant, par commande, par utilisateur actif — ce qui relie le coût à la valeur.
  - **Culture** : chaque équipe voit et comprend sa facture ; les décisions d'architecture intègrent le coût comme attribut de qualité.
- **Green IT / sobriété** : réduire la consommation (CPU, mémoire, stockage, réseau), mesurer l'empreinte (kWh, intensité carbone par région), choisir des régions bas carbone, prolonger la durée de vie du matériel, éviter le sur-dimensionnement et les données inutiles, favoriser la performance par watt, optimiser les requêtes et la mise en cache, arbitrer la sobriété comme un attribut de qualité.
- **⚠️ Pièges** : réduire la facture en dégradant la fiabilité/sécurité sans arbitrage ; ignorer les coûts de sortie et de stockage ; « éteindre les environnements de test » sans impact sur les équipes ; greenwashing sans mesure.

---

## 6. Cloud-native, exploitation et organisation

### Q24. Qu'est-ce que « cloud-native » ? Quelles sont les briques et les pièges ?
Cloud-native = concevoir des applications **pensées pour le cloud** : conteneurs, orchestration, services managés, automatisation, élasticité, résilience, observabilité, livraison continue.
- **12-factor** : config dans l'environnement, stateless, logs comme flux, build/release/run, dev/prod parity, admin processes, disposability.
- **Conteneurs + orchestration** : Docker/Kubernetes/ECS/Cloud Run ; Déploiements, Services, Ingress/Gateway, ConfigMaps/Secrets, HPA, PDB, NetworkPolicy, RBAC, Pod Security.
- **Services managés** : bases, files, brokers, stockage objet, secrets, observabilité — externaliser ce qui n'est pas différenciant (mais attention au lock-in et au coût).
- **Platform engineering / IDP** : plateforme interne qui fournit des « golden paths » (templates, CI/CD, observabilité, sécurité par défaut) pour réduire la charge cognitive des équipes.
- **Service mesh / API gateway** : mTLS, retry/timeout, canary, politiques réseau, observabilité — uniquement si la complexité est justifiée.
- **GitOps / IaC** : infrastructure déclarative versionnée (Terraform, Pulumi, Helm, Kustomize, ArgoCD/Flux), revue en PR, dérive détectée.
- **FinOps et sécurité intégrés** : politique par défaut (admission control, Kyverno/OPA), images minimales/non-root, secrets externes, scan, signatures, SBOM.

**⚠️ Pièges :** « lift and shift » déguisé ; complexité K8s pour 3 services (serverless/containers managés suffisent) ; coûts non maîtrisés ; dépendance forte à un fournisseur sans stratégie de sortie ; secrets dans ConfigMaps ; liveness qui redémarre en boucle quand la DB est down ; migrations Flyway sur toutes les instances sans coordination.

### Q25. Comment l'architecte intègre-t-il l'observabilité dès la conception ?
- **Définir les signaux métier** (commandes/min, taux de paiement, latence de parcours) et techniques (RED/USE) avant de coder ; choisir les SLO par parcours utilisateur.
- **Instrumentation standardisée** : OpenTelemetry (traces, métriques, logs), Micrometer (Spring Boot), propagation du contexte W3C (`traceparent`), corrélation logs↔traces via traceId, `X-Request-Id` pour le support.
- **Logs structurés** (JSON), niveaux cohérents, pas de PII/secrets, rétention et coût maîtrisés, logs d'audit séparés et immuables.
- **Traces distribuées** avec échantillonnage adapté (100 % en dev, échantillonnage par tête/queue en prod, 100 % des erreurs si possible).
- **Dashboards par audience** : direction (SLO, coût, incidents), équipe (latence, erreurs, saturation, lag, DB), astreinte (alertes actionnables, runbooks).
- **Alerting sur symptômes** (burn rate du budget d'erreur) plutôt que sur causes ; éviter l'alert fatigue ; chaque alerte a un runbook et un propriétaire.
- **Coût** : cardinalité des métriques, volume de logs, rétention, échantillonnage ; arbitrer observabilité vs coût.
- **Auditabilité** : piste d'audit fiable, immuable, horodatée, consultable par les auditeurs.

**Dans `demo-rest-api`** : `X-Request-Id` + MDC `traceId` = base de corrélation ; Actuator health/info. Évolutions : Micrometer/Prometheus, traces OTel, logs JSON, dashboards SLO, métriques métier.

### Q26. Comment mesurer la performance d'une équipe et d'une architecture ? (DORA, SPACE, DevEx)
- **DORA (4 clés)** : *Deployment Frequency*, *Lead Time for Changes*, *Change Failure Rate*, *Mean Time to Restore* (ou *Failed Deployment Recovery Time*). Elles relient pratiques techniques et performance organisationnelle ; à mesurer par équipe, dans le temps, sans en faire une arme de punition.
- **SPACE** : Satisfaction, Performance, Activity, Communication & collaboration, Efficiency & flow — pour éviter de réduire la productivité à un seul chiffre.
- **DevEx** : friction, charge cognitive, boucles de feedback, flow.
- **Mesures d'architecture** : respect des frontières (ArchUnit/Modulith), dette technique suivie, temps de mise en œuvre d'un changement, nombre de services/modules, couplage, SLO atteints, coût par unité, incidents liés à l'architecture (couplages, migrations), taux de réutilisation.
- **⚠️ Pièges** : vanity metrics (lignes de code, nombre de commits, couverture globale), mesurer les individus au lieu des systèmes, comparer des équipes entre elles, ignorer les effets de bord (accélérer un flux en créant un goulot ailleurs).

### Q27. Comment l'architecte travaille-t-il avec les équipes et l'organisation ? (Team Topologies, Conway)
- **Loi de Conway** : l'architecture d'un système reflète la structure de communication de l'organisation. **Inverse Conway** : organiser les équipes pour obtenir l'architecture souhaitée (ou adapter l'architecture à l'organisation réelle).
- **Team Topologies** :
  - **Stream-aligned team** : alignée sur un flux de valeur métier, responsable de bout en bout.
  - **Platform team** : fournit une plateforme interne (CI/CD, observabilité, templates, infra) en self-service.
  - **Enabling team** : aide temporairement les autres équipes à acquérir une compétence (sécurité, tests, cloud).
  - **Complicated-subsystem team** : possède un composant nécessitant une expertise rare.
  - **Modes d'interaction** : collaboration, X-as-a-service, facilitating ; ils évoluent dans le temps.
- **Architecte** : influence sans autorité ; construit des **alliances** (tech leads, SRE, sécurité, produit), facilite les décisions, documente, arbitre avec des critères, fait circuler l'information (décisions et **pourquoi**), évite de créer des silos, encourage la rotation et le partage.
- **Communication par audience** : direction (cohérence stratégique, risques, coûts, délais, options) ; managers (capacité, dépendances, planning) ; équipes (design concret, conventions, exemples) ; audit/conformité (preuves, décisions, contrôles).
- **Gestion de la dette et du changement** : rendre visible, prioriser avec le produit, intégrer la dette dans le backlog, réserver une capacité, célébrer les suppressions.

**⚠️ Pièges :** architecture imposée par un comité déconnecté ; équipe plateforme qui devient un goulot ; multiplier les équipes transverses ; ignorer les compétences réelles ; réorganiser tous les six mois.

### Q28. Qu'est-ce que la gouvernance d'architecture ? Comment la rendre utile (et pas bureaucratique) ?
**Objectif** : aligner les décisions techniques avec la stratégie, gérer les risques et la dette, diffuser les pratiques, sans ralentir les équipes.

**Mécanismes utiles :**
- **Principes d'architecture** peu nombreux, formulés avec leur raison d'être et leurs exceptions.
- **ADR** et **decision log** accessibles à tous.
- **Revues d'architecture** proportionnées au risque : légère (checklist/PR) pour les changements courants, complète (ATAM/lightweight eval) pour les systèmes critiques ou les innovations.
- **Tech radar** et **standards** (versions, libs, patterns) : recommander plutôt qu'interdire ; prévoir un chemin d'exception documenté.
- **Fitness functions** automatisées (ArchUnit, tests de charge, scans sécurité) : la gouvernance « par le code ».
- **Exceptions** : processus clair, limité dans le temps, approuvé, revu.
- **Indicateurs** : dette, vulnérabilités, SLO, DORA, coûts, incidents, temps de revue ; pas de tableau de bord sans décision associée.
- **Revue de portefeuille** : quels systèmes sont stratégiques, à investir, à maintenir, à décommissionner.

**Anti-patterns :** comité qui approuve tout et ne décide rien ; standards sans exceptions ; revues qui retardent de plusieurs semaines ; documents jamais relus ; gouvernance perçue comme une police ; gouvernance qui ne mesure rien.

### Q29. Comment gérer la dette technique au niveau architectural ?
- **Définir et rendre visible** : registre de dette (description, impact, risque, coût estimé, propriétaire, échéance), distinction **dette de code** / **architecture** / **données** / **infrastructure** / **tests** / **documentation** / **sécurité**.
- **Classifier** (Fowler) : *prudent/délibéré* (compromis assumé et documenté), *prudent/involontaire* (découvert après coup), *imprudent/délibéré* (raccourci « on verra plus tard »), *imprudent/involontaire* (méconnaissance). Toutes ne se traitent pas pareil.
- **Prioriser** par **impact × probabilité × coût de retard**, pas par « c'est moche ». Distinguer :
  - dette qui **ralentit chaque changement** (couplage, absence de tests, build lent) ;
  - dette qui **menace la sécurité/conformité** (dépendances vulnérables, secrets, absence d'audit) ;
  - dette qui **limite la scalabilité** (absence de partitionnement, base saturée) ;
  - dette cosmétique (à ignorer ou traiter au passage).
- **Décider** : rembourser maintenant, planifier, accepter explicitement (documenté), ou supprimer le code concerné (le meilleur remboursement est parfois la suppression d'une fonctionnalité inutile).
- **Financer** : règle du boy-scout (au fil de l'eau), pourcentage de capacité par sprint, thèmes trimestriels, « dette » explicite dans les critères d'acceptation, négociation avec le produit en montrant le coût de l'inaction.
- **Prévenir** : revues, ADR, règles d'architecture automatisées, définition de « fini », formation, éviter la dette par conception (frontières, tests, modularité).
- **Mesurer** : évolution du registre, temps de cycle, incidents, couverture ciblée, complexité, vulnérabilités, coût d'infrastructure, satisfaction des équipes.

**Exemple concret (`demo-rest-api`)** : absence de CI/CD et de conteneurisation → risque de dérive et de déploiement manuel ; pas de rate limiting sur login → risque de brute force ; clé JWT unique sans rotation → risque opérationnel ; stockage local des fichiers → limite de scalabilité ; pas de métriques Prometheus/traces → difficulté de diagnostic. Prioriser selon le risque et la valeur, pas tout d'un coup.

### Q30. Comment gérer les risques et les hypothèses d'architecture ?
- **Registre des risques** : description, probabilité, impact, criticité (P×I), mitigation, propriétaire, échéance, statut. Revoir à chaque jalon.
- **Hypothèses** : expliciter ce qui doit être vrai pour que la décision tienne (ex. « le volume restera < 1 To pendant 2 ans », « l'équipe maîtrisera Kubernetes », « le fournisseur respecte la résidence UE »). Les valider par des **spikes** ou des PoC avec critères de succès **avant** d'engager le budget.
- **Risques typiques** : verrouillage fournisseur, pénurie de compétences, dépendance à une équipe, dette de données, incertitude réglementaire, charge non modélisée, intégration d'un système externe, migration de données.
- **Réversibilité** : privilégier les décisions réversibles à faible coût ; pour les décisions coûteuses à inverser (choix de base, de cloud, de protocole public), prendre plus de temps et documenter davantage.
- **Architecture « evidence-based »** : étayer les décisions par des mesures, benchmarks, retours d'expérience, PoC plutôt que des opinions.

---

## 7. Pièges, questions d'entretien et QCM

### Q31. Quels sont les pièges de raisonnement d'un (futur) architecte ?
1. **Résumé-driven development** : choisir la techno parce qu'elle est à la mode / pour son CV.
2. **Over-engineering** : abstractions, microservices, event sourcing, multi-région pour un besoin qui n'existe pas encore.
3. **Cargo cult** : copier l'architecture de Google/Netflix sans leurs contraintes ni leurs équipes.
4. **Big-bang rewrite** : réécriture complète plutôt que migration incrémentale.
5. **Monolithe distribué** : services découplés en apparence, couplés par la base ou par des déploiements synchrones.
6. **Base partagée** entre services : couplage par schéma, migrations coordonnées, perte d'autonomie.
7. **Ignorer Conway / l'organisation** : une architecture que l'équipe ne peut pas soutenir.
8. **Optimisation locale** : optimiser un composant en dégradant le système global (latence, coût, fiabilité).
9. **NFR non mesurées** : « haute dispo », « scalable », « sécurisé » sans chiffres ni preuves.
10. **Sécurité et conformité après coup** : coûteuses à rattraper, parfois impossibles.
11. **Pas de décisions tracées** : ADR absents, on refait les mêmes débats, l'audit ne trouve pas de preuves.
12. **Ignorer l'exploitation** : pas d'observabilité, de runbook, d'astreinte, de sauvegardes testées.
13. **Golden hammer** : tout résoudre avec la même techno (Kafka, Kubernetes, microservices, IA).
14. **Analyse paralysante** : vouloir la solution parfaite et ne rien livrer.
15. **Nier le coût** : architectures somptueuses sans conscience du TCO et de la valeur.
16. **Confondre architecture et diagramme** : le beau schéma jamais confronté au code.
17. **Copier les compromis d'un autre contexte** : « chez nous on fait comme ça » sans réexaminer.
18. **Décider seul** : sans les équipes, sans l'exploitation, sans la sécurité, sans le métier.

### Q32. Questions d'entretien typiques — niveau architecte
1. **« Racontez-moi une décision d'architecture que vous avez prise et défendue. »** → Utilise un ADR : contexte, options, critères, décision, conséquences, retour d'expérience (voir le modèle JWT/refresh du projet).
2. **« Comment décidez-vous entre monolithe et microservices ? »** → Attributs de qualité, taille/autonomie des équipes, maturité ops, coût ; monolithe modulaire par défaut, extraire sur preuve.
3. **« Quels attributs de qualité priorisez-vous pour une API publique ? »** → Sécurité, disponibilité, latence p95/p99, compatibilité/évolution, observabilité, coût ; les chiffrer avec le métier.
4. **« Comment garantissez-vous l'évolutivité d'une API ? »** → Versioning, compatibilité rétroactive, contrats, dépréciation, tests de contrat, documentation OpenAPI, gouvernance des changements.
5. **« Comment intégrer un système legacy dont on ne connaît pas le code ? »** → Cartographie, interviews, logs, tests de caractérisation, strangler/ACL, données, critères de sortie.
6. **« Comment assurez-vous la cohérence des données entre services ? »** → Propriété des données, sagas/outbox/idempotence, projections, acceptation de l'éventuel, réconciliation, pas de 2PC par défaut.
7. **« Comment justifiez-vous un investissement dans l'observabilité ? »** → Coût de l'aveuglement (MTTR, incidents), SLO, budget d'erreur, économies de debugging, exigence d'audit ; mesurer MTTR avant/après.
8. **« Comment gérez-vous la dette technique face à un produit qui veut tout livrer ? »** → Registre, chiffrage du coût de l'inaction, arbitrage risque/valeur, pourcentage de capacité, dette explicite, prévention.
9. **« Comment concevez-vous une architecture multi-tenant ? »** → Modèles silo/pool/bridge, isolation (RLS, tests), contexte, fuites, bruit voisin, cycle de vie, RGPD.
10. **« Comment préparez-vous un système à une panne de région ? »** → RTO/RPO, multi-AZ puis multi-région, réplication, bascule, runbooks, tests de restauration et game days, coût justifié.
11. **« Qu'est-ce qui vous fait changer d'avis sur une décision ? »** → Faits nouveaux, mesures, changement d'hypothèses, retour des équipes ; nouvel ADR qui remplace l'ancien, sans ego.
12. **« Comment faites-vous adopter une pratique par des équipes réticentes ? »** → Comprendre leurs problèmes, démontrer par l'exemple (PoC/pilote), mesurer, accompagner, laisser la décision à l'équipe, éviter le mandat descendant.
13. **« Comment évaluez-vous la qualité d'une architecture existante en une journée ? »** → C4/documentation, ADR, flux critiques, tests automatisés, SLO/incidents, dette, sécurité, coûts, entretiens avec l'équipe, lecture ciblée du code, synthèse risques/quick wins.
14. **« Parlez-moi d'un échec architectural. »** → Un choix trop complexe/anticipé, une migration sous-estimée, un standard non adopté ; ce que tu as appris et changé dans ta méthode.
15. **« Quelle est votre position sur l'IA générative en architecture ? »** → Opportunités (assistance, RAG documentaire, génération de tests, analyse) et risques (confidentialité, prompts malveillants, hallucination, coût, dépendance, sécurité de la chaîne, données d'entraînement) ; gouvernance, évaluation, garde-fous, humain dans la boucle.

### Q33. QCM architecte (20 questions, corrigé en fin)

1. Un attribut de qualité doit être :
a) cité dans un slogan b) mesurable par un scénario c) déterminé par la techno d) voté en comité
2. La méthode ATAM sert à :
a) générer du code b) évaluer les compromis d'architecture via des scénarios c) chiffrer une migration d) tester la charge
3. Le niveau « container » de C4 correspond à :
a) une classe b) une unité déployable c) l'entreprise d) un module Maven
4. Un ADR doit contenir :
a) uniquement la décision b) contexte, options, décision, conséquences, statut c) le code complet d) le budget
5. La loi de Conway dit que :
a) les microservices battent les monolithes b) l'architecture reflète les structures de communication c) la latence double tous les ans d) Kafka scale linéairement
6. Une **stream-aligned team** est :
a) une équipe infra b) une équipe alignée sur un flux de valeur c) une équipe sécurité d) un comité
7. Le **R** de STRIDE signifie :
a) Replay b) Repudiation c) Replication d) Resilience
8. Le RTO est :
a) la perte de données max b) le temps de rétablissement max c) la rétention des logs d) le taux d'erreur
9. Le plus **faible** des attributs pour décider d'une architecture multi-tenant « silo » est :
a) l'isolation forte b) le coût par tenant c) la conformité d) la collaboration entre équipes
10. Le **Strangler Fig** consiste à :
a) réécrire tout le système b) migrer progressivement en entourant l'ancien système c) supprimer le legacy d'un coup d) externaliser l'infrastructure
11. **L'event-carried state transfer** :
a) porte les données nécessaires dans l'événement b) remplace l'outbox c) garantit la transaction distribuée d) supprime le besoin d'idempotence
12. Une **fitness function** est :
a) un test fonctionnel métier b) une mesure automatisée du respect d'un attribut/architecture c) un outil de facturation d) une revue trimestrielle
13. Le **coût de sortie (egress)** fait partie :
a) de la sécurité b) du FinOps c) du DDD d) de la loi d'Amdahl
14. Le **principe de moindre privilège** signifie :
a) donner tous les droits puis surveiller b) donner uniquement les droits nécessaires, pour la durée nécessaire c) supprimer les comptes d'admin d) chiffrer toutes les données
15. Une **dette technique prudente et délibérée** est :
a) un bug d'inattention b) un raccourci assumé et documenté pour livrer plus vite c) une erreur de compilateur d) une faille de sécurité
16. La **loi d'Amdahl** :
a) décrit la limite du gain d'une parallélisation partielle b) est une loi sur les coûts cloud c) interdit les microservices d) remplace CAP
17. **GitOps** consiste à :
a) gérer les tickets dans Git b) définir l'état désiré de l'infrastructure dans Git et synchroniser automatiquement c) coder dans GitLab d) exclure Git de la CI
18. Un **monolithe distribué** est :
a) un bon compromis b) des services couplés qui se déploient ensemble ou partagent la base c) un monolithe conteneurisé d) un cluster Kafka
19. La **défense en profondeur** consiste à :
a) un contrôle unique très fort b) empiler des contrôles indépendants c) chiffrer en AES-512 d) utiliser un WAF suffit
20. Le **DORA *change failure rate*** mesure :
a) le nombre de bugs par ligne b) le pourcentage de changements causant une dégradation en production c) le temps de build d) la couverture de tests

#### Corrigé QCM
1. **b** — Un attribut de qualité doit être mesurable (scénario de qualité avec réponse et mesure).
2. **b** — ATAM évalue les compromis à partir de scénarios de qualité (risques, sensibilités, trade-offs).
3. **b** — Un conteneur C4 est une unité déployable/exécutable (application, service, base, broker).
4. **b** — Contexte, options, décision, conséquences (positives/négatives), statut, date, suivi.
5. **b** — L'architecture reflète les structures de communication ; l'« inverse Conway » utilise ce fait pour structurer.
6. **b** — Équipe responsable d'un flux de valeur ; la platform team fournit la plateforme, l'enabling aide temporairement.
7. **b** — Spoofing, Tampering, Repudiation, Information disclosure, Denial of service, Elevation of privilege.
8. **b** — RTO = Recovery Time Objective (durée max d'indisponibilité) ; RPO = perte de données max.
9. **b** — Le silo isole très fort mais coûte cher par tenant ; le coût est sa faiblesse principale.
10. **b** — Migration progressive en enveloppant le legacy et en basculant fonctionnalité par fonctionnalité.
11. **a** — L'événement porte l'état nécessaire, réduisant les rappels ; il ne remplace ni outbox ni idempotence.
12. **b** — Règle/mesure automatisée (ArchUnit, tests, budgets) qui vérifie la conformité aux attributs/structures.
13. **b** — C'est un poste de coût cloud majeur, souvent oublié ; à suivre en FinOps.
14. **b** — Droits strictement nécessaires, durée limitée, revus et révoqués.
15. **b** — Compromis éclairé, assumé, documenté, à rembourser/traiter ; s'oppose à la dette imprudente.
16. **a** — Le gain d'une parallélisation est borné par la portion séquentielle.
17. **b** — Infrastructure/configuration déclarative dans Git, réconciliée par un opérateur (ArgoCD/Flux).
18. **b** — Services fortement couplés (base partagée, déploiement coordonné, appels synchrones en chaîne) : le pire des deux mondes.
19. **b** — Plusieurs couches de contrôles indépendants pour qu'une défaillance n'ouvre pas tout.
20. **b** — % de déploiements causant un incident/dégradation ; les 4 DORA sont fréquence, lead time, CFR, MTTR.

### Q34. Mini-exercice : critique architecturale en 5 minutes d'un projet
On te donne `demo-rest-api` (API REST monolithe Spring Boot, JWT/RBAC, PostgreSQL, Flyway, 68 tests d'intégration sur PostgreSQL local, fichiers sur disque local, logs texte avec X-Request-Id, Actuator health/info, pas de CI/CD ni de conteneurs).
**Réponse structurée attendue :**
1. **Forces** : architecture en couches claire, DTO records, sécurité stateless avec refresh rotatif et détection de réutilisation, erreurs normalisées RFC 9457 + requestId, `open-in-view=false`, validation et tri listés blancs, Flyway + validate, tests d'intégration sur PostgreSQL réel, documentation abondante.
2. **Risques** : tests dépendants d'un PostgreSQL local (pas de CI reproductible) ; pas de conteneurisation/CI/CD ; pas de rate limiting login/inscription ; une seule clé JWT sans rotation (`kid`) ; stockage fichiers local non scalable ; pas de métriques Prometheus/traces ; logs texte non structurés ; pas d'idempotence de création de commande ; purge des refresh expirés absente ; en-têtes de sécurité dépendants du proxy ; pas de multi-tenant si visé.
3. **Priorisation (impact × effort)** : (a) CI + Testcontainers (risque qualité/dérive), (b) rate limiting login + rotation de clé JWT (risque sécurité), (c) métriques Micrometer/Prometheus + logs JSON (exploitation), (d) S3/MinIO pour les fichiers si multi-instances (scalabilité), (e) idempotence des commandes (intégrité métier), (f) Dockerfile non-root + pipeline (livraison).
4. **Décision et suivi** : ADR pour chaque point, plan par jalons, critères de succès mesurables, budget de capacité.

> Le fichier 18 reprend cette revue en détail, avec findings, matrice de risques, plan d'action et threat model STRIDE.

### Q35. Derniers réflexes pour un entretien architecte
- Commence toujours par **les exigences et les contraintes**, pas par la solution.
- Donne **le critère** avant la conclusion : « Si la contrainte est la cohérence forte, alors… si c'est la disponibilité, alors… ».
- Parle en **compromis**, **coût**, **risque**, **réversibilité**, **exploitation**, **sécurité**, **mesure**.
- Utilise des **exemples vécus** (projet, migration, incident) plus un **contre-exemple**.
- Termine par **comment tu mesurerais** que la décision était bonne, et **quand tu la réviserais**.
- Dis « je ne sais pas » quand c'est le cas, en proposant une manière de le savoir (PoC, mesure, consultation).
- Montre que tu sais **dire non** aux bonnes personnes avec des faits, et **changer d'avis** devant de meilleurs arguments.
