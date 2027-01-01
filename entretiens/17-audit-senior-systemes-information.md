# 17 — Audit senior des systèmes d'information

> Ce module prépare aux entretiens et missions d'**auditeur SI / auditeur sécurité / auditeur interne informatique** (niveau senior), et à la partie « audit, conformité, risque » des postes d'architecte ou de RSSI.
> Un auditeur senior ne se contente pas de cocher une liste : il **définit le périmètre et les critères**, **évalue les risques**, **teste les contrôles**, **collecte des preuves suffisantes et appropriées**, **rédige des constats factuels et hiérarchisés**, et **suit la remédiation**.
> Réflexe attendu : **critère → risque → contrôle → test → preuve → constat → recommandation → suivi**.

---

## 1. Les fondamentaux de l'audit

### Q1. Qu'est-ce que l'audit des systèmes d'information ? Quels types d'audit existent ?
**Audit SI** : examen indépendant et objectif des systèmes, processus, contrôles et données d'une organisation, par rapport à des **critères** (normes, réglementation, politiques internes, bonnes pratiques, contrats), afin de donner une **assurance raisonnable** sur :
- la **sécurité** (confidentialité, intégrité, disponibilité),
- la **fiabilité et l'intégrité** des données et traitements,
- la **conformité** aux exigences légales, réglementaires et contractuelles,
- l'**efficacité** des contrôles et l'alignement sur les objectifs.

**Types d'audit :**
| Type | Objet | Exemple |
|---|---|---|
| **Audit interne** | Fonction indépendante dans l'organisation, évalue les risques et les contrôles, conseille et suit les plans d'action | Audit du processus de gestion des accès |
| **Audit externe / certification** | Organisme indépendant, opinion ou certificat | Audit de certification ISO 27001, SOC 2, PCI DSS |
| **Audit de conformité** | Conformité à une loi, norme, règlement, contrat | RGPD, NIS2, SOX, PCI DSS |
| **Audit de sécurité** | Sécurité technique et organisationnelle | Revue d'architecture, configuration, accès, code |
| **Audit opérationnel / IT** | Efficacité des processus et des services | Gestion des changements, incidents, capacité |
| **Revue de code / revue d'architecture** | Qualité et conformité des pratiques de conception et de développement | Revue statique, analyse de menaces |
| **Test d'intrusion (pentest)** | Évaluation offensive par exploitation contrôlée | Trouver et démontrer des vulnérabilités exploitables |
| **Audit de configuration / cloud / K8s** | Durcissement et conformité des configurations (CIS, benchmarks) | Scan et revue IAM, réseau, stockage |
| **Due diligence** | Évaluation d'un tiers (fournisseur, cible d'acquisition) | Sécurité, continuité, conformité, coûts |
| **Forensic / audit d'incident** | Reconstitution d'un incident, collecte de preuves | Intrusion, fraude, fuite de données |

**⚠️** Un audit n'est pas un contrôle opérationnel : l'auditeur **évalue** les contrôles, il ne les exécute pas à la place de l'audité. Il ne doit pas non plus se transformer en consultant qui conçoit la solution qu'il audite ensuite (menace d'indépendance).

### Q2. Définis : actif, menace, vulnérabilité, risque, impact, probabilité, contrôle, risque résiduel.
| Terme | Définition | Exemple (contexte `demo-rest-api`) |
|---|---|---|
| **Actif** | Ce qui a de la valeur et doit être protégé | Données clients, comptes utilisateurs, secrets JWT, disponibilité de l'API, images |
| **Menace** | Acteur ou événement susceptible de nuire | Attaquant externe, employé malveillant, erreur humaine, panne, ransomware, inondation |
| **Vulnérabilité** | Faiblesse exploitable par une menace | Absence de rate limiting sur le login, clé JWT unique sans rotation, dépendance CVE, stockage disque non sauvegardé |
| **Risque** | Combinaison de la probabilité qu'une menace exploite une vulnérabilité et de l'impact | « Compromission de comptes par brute force → accès aux données clients » |
| **Probabilité / vraisemblance** | Chance que l'événement se produise | Fréquence de l'attaque, facilité d'exploitation, expositions |
| **Impact** | Conséquence (financière, opérationnelle, réglementaire, réputationnelle, humaine) | Amende RGPD, perte de chiffre d'affaires, arrêt de service, atteinte à la réputation |
| **Criticité / niveau de risque** | Résultat de la combinaison probabilité × impact (matrice 3×3, 5×5) | Élevé / critique / majeur / modéré / faible |
| **Contrôle** | Mesure qui prévient, détecte ou corrige un risque | Validation, autorisation, chiffrement, journal d'audit, sauvegardes, revue de code |
| **Risque résiduel** | Risque qui subsiste après application des contrôles | Risque accepté par la direction, documenté, avec surveillance |

**Formule de risque** : `Risque = Probabilité × Impact` (la plupart des matrices) ou `Risque = Menace × Vulnérabilité × Impact` (approche type EBIOS/DREAD simplifié). Retiens surtout la **logique** : actif → menace → vulnérabilité → scénario → impact → mesures.

**Traitement du risque** (ISO 31000) : **réduire** (contrôles), **accepter** (décision formelle de la direction, dans un délai), **transférer** (assurance, contrat, externalisation — sans transférer la responsabilité légale), **éviter** (renoncer à l'activité). Toujours suivre et réévaluer.

### Q3. Qu'est-ce que le contrôle interne ? Comment le classer ?
**Contrôle interne** : ensemble des dispositifs (organisation, politiques, procédures, contrôles techniques) mis en place pour maîtriser les risques et atteindre les objectifs.

**Classifications utiles :**
| Axe | Catégories | Exemples |
|---|---|---|
| **Moment** | **Préventif** (empêche l'événement) / **détectif** (le découvre) / **correctif** (limite/repair l'impact) | Préventif : validation, autorisation, chiffrement, séparation des tâches. Détectif : logs, alertes, réconciliation, revue des accès. Correctif : sauvegarde/restauration, plan d'incident, rollback |
| **Nature** | **Manuel** / **automatisé** / **semi-automatique** | Revue d'un rapport vs contrôle d'accès applicatif vs rapprochement assisté par script |
| **Portée** | **Général** (ITGC) / **spécifique** (processus, application) | Gestion des changements (général) / Autorisation de paiement (spécifique) |
| **Criticité** | **Clé** (sans lui le risque est inacceptable) / **compensatoire** | MFA pour les admins ; surveillance renforcée en attendant le correctif |

**Bonnes pratiques de conception :** un contrôle a un **propriétaire**, une **fréquence**, un **critère** vérifiable, une **preuve** attendue, un **responsable de la remédiation** en cas d'échec. **Un contrôle non testé ou sans preuve est un contrôle qui n'existe pas pour l'auditeur.**

**Distinction importante :**
- **Conception (design effectiveness)** : le contrôle est-il bien conçu pour couvrir le risque ?
- **Efficacité opérationnelle (operating effectiveness)** : a-t-il réellement fonctionné sur la période testée ?
Un contrôle bien conçu mais jamais exécuté échoue à l'audit. On teste **les deux** : walkthrough (comprendre et vérifier la conception sur un cas) + tests d'efficacité sur un échantillon (ou en totalité si automatisé/volume faible).

### Q4. Cite les grands référentiels et normes, et leur usage.
| Référentiel | Objet | Pour qui / quand |
|---|---|---|
| **COSO 2013** | Cadre de contrôle interne : 5 composantes (environnement de contrôle, évaluation des risques, activités de contrôle, information & communication, surveillance), 17 principes | Audit interne, contrôle interne, SOX, gouvernance |
| **COSO ERM 2017** | Gestion des risques d'entreprise intégrée à la stratégie | Direction générale, ERM |
| **COBIT 2019 (ISACA)** | Gouvernance et management des SI : objectifs de gouvernance/management répartis en domaines (EDM, APO, BAI, DSS, MEA), conception d'un système de gouvernance | Gouvernance SI, audit SI, alignement stratégique |
| **ITIL 4** | Gestion des services IT : service value system, pratiques (gestion des incidents, problèmes, changements, niveaux de service, etc.) | Exploitation, service management |
| **ISO/IEC 27001:2022** | Système de management de la sécurité de l'information (SMSI) : exigences + Annexe A (93 mesures réparties en 4 thèmes : organisationnelles, humaines, physiques, technologiques) | Certification de sécurité, mise en place d'un SMSI |
| **ISO/IEC 27002:2022** | Guide de mise en œuvre des mesures de sécurité de l'Annexe A | Référence pratique pour les contrôles |
| **ISO/IEC 27005** | Gestion des risques de sécurité de l'information | Analyse de risques |
| **ISO 22301** | Système de management de la continuité d'activité (SMCA) | PCA/PRA, continuité |
| **SOC 2** (AICPA) | Rapport d'assurance sur les contrôles d'un prestataire, selon les Trust Services Criteria : sécurité (obligatoire), disponibilité, intégrité du traitement, confidentialité, vie privée. **Type I** = à une date ; **Type II** = sur une période | Évaluation des fournisseurs cloud/SaaS |
| **RGPD** (UE 2016/679) | Protection des données personnelles : principes, bases légales, droits des personnes, obligations (registre, DPA, AIPD, violations, transferts) | Tout traitement de données personnelles de personnes UE |
| **PCI DSS** | Sécurité des données de cartes bancaires (12 exigences) | Tout acteur qui stocke, traite ou transmet des données de carte |
| **SOX** (US) | Contrôle interne sur l'information financière (ICFR), section 404, ITGC | Sociétés cotées aux États-Unis |
| **NIS2** (UE 2022/2555) | Cybersécurité des entités essentielles et importantes : gouvernance, gestion des risques, notification d'incidents (24 h alerte précoce, 72 h notification, 1 mois rapport final), chaîne d'approvisionnement, responsabilité des dirigeants | Opérateurs de services essentiels/importants (énergie, santé, transport, numérique, finance, eau, administration…) |
| **DORA** (UE 2022/2554) | Résilience opérationnelle numérique du secteur financier : gestion du risque TIC, incidents, tests de résilience (y compris TLPT), risque tiers | Entités financières (banques, assurances, prestataires TIC critiques) |
| **HIPAA** (US) | Confidentialité et sécurité des données de santé | Santé aux États-Unis |
| **NIST CSF 2.0** | Cadre de cybersécurité : fonctions **Gouverner, Identifier, Protéger, Détecter, Répondre, Rétablir** | Structuration d'un programme sécurité |
| **NIST SP 800-53** | Catalogue de contrôles de sécurité (fédéral US) | Référence de contrôles |
| **NIST SSDF (SP 800-218)** | Développement logiciel sécurisé | Sécurisation du SDLC |
| **OWASP Top 10** | 10 risques applicatifs web les plus critiques | Sensibilisation, revue de code |
| **OWASP ASVS** | Exigences de vérification de sécurité applicative, par niveau (L1, L2, L3) | Cahier des charges et audit d'applications/API |
| **OWASP SAMM** | Modèle de maturité des pratiques de sécurité logicielle (5 fonctions métier) | Évaluation/amélioration du programme AppSec |
| **CIS Benchmarks** | Recommandations de durcissement (OS, K8s, cloud, DB) | Audit de configuration |
| **SLSA** | Niveaux de garantie de la chaîne d'approvisionnement logicielle (build, provenance) | Sécurité de la chaîne CI/CD |
| **CSA STAR / ISO 27017/27018** | Sécurité cloud / données cloud | Fournisseurs cloud |

**Comment choisir ?** Par le **contexte** : obligation légale (RGPD, NIS2/DORA, PCI), exigence client/contrat (SOC 2, ISO 27001), objectif interne (maturité, gouvernance), type de système (application web → ASVS ; CI/CD → SLSA/NIST SSDF ; cloud → CIS/CSA ; continuité → ISO 22301). On combine souvent **un cadre de gouvernance** (COBIT/COSO), **une norme de management** (ISO 27001) et **des référentiels techniques** (ASVS, CIS, benchmarks).

### Q5. Qu'est-ce qu'une preuve d'audit ? Quelles qualités doit-elle avoir ?
**Preuve** : information collectée par l'auditeur qui lui permet de conclure sur un contrôle ou une exigence. **On n'audite pas des intentions, on audite des preuves.**

**Qualités (critères classiques) :**
- **Suffisante** : en quantité et couverture (échantillon représentatif, période complète, population exhaustive).
- **Appropriée / pertinente** : elle porte réellement sur le contrôle et la période testés.
- **Fiable** : source fiable ; hiérarchie indicative : observation directe / ré-exécution > documents externes / confirmations > documents internes originaux > copies > déclarations verbales.
- **Contemporaine** : datée de la période d'audit ; attention aux preuves « préparées pour l'audit ».
- **Traçable** : référencée dans le dossier de travail (source, date de collecte, collecteur, fichier/hash), reproductible.

**Types de preuves :** captures d'écran horodatées, exports de configurations/IAM, logs, tickets et workflows, PR/pipelines, résultats de scans, rapports d'outils, contrats, politiques signées, procès-verbaux, attestations, interviews (à corroborer), observations, ré-exécution d'un contrôle, sondages.

**⚠️ Pièges :**
- Accepter une **affirmation** (« on fait une revue des accès chaque trimestre ») sans preuve de la revue ni vérification.
- Se contenter d'un **échantillon fourni par l'audité** sans vérifier l'exhaustivité de la population.
- Captures d'écran non datées, non sourcées, ou d'un environnement qui n'est pas la production.
- Preuve **hors période** ou **après la date de clôture** (remédiation post-audit non comptée pour la période).
- **Piste d'audit** (audit trail) incomplète : pas de journalisation des actions sensibles, logs non protégés, non horodatés de façon fiable, non conservés ou non exploitables.
- Confondre **logs applicatifs** (débogage, volumineux, avec PII) et **logs d'audit** (qui, quoi, quand, où, résultat, conservation longue, intégrité, accès restreint).

### Q6. Comment se déroule un audit ? Comment construire le programme d'audit ?
**Cycle type :**
1. **Cadrage** : objectifs, périmètre (processus, systèmes, sites, période), critères, parties prenantes, contraintes, confidentialité, budget, risques initiaux.
2. **Planification** : compréhension de l'activité et des risques, revue documentaire (politiques, architectures, rapports précédents, incidents), cartographie des contrôles, choix des tests (entretiens, observation, inspection, ré-exécution, analyse de données, sondages), échantillonnage, calendrier, demande de preuves initiale.
3. **Réunion d'ouverture** : objectifs, périmètre, méthode, interlocuteurs, disponibilité des preuves, canal de questions, confidentialité, planning.
4. **Terrain** : walkthroughs, entretiens, inspection, tests, collecte de preuves, notes, **dossier d'audit**, gestion des exceptions et des questions. Tester les contrôles clés et remonter rapidement les risques critiques.
5. **Analyse et constats** : évaluer les écarts par rapport aux critères, qualifier cause/effet/risque, hiérarchiser, vérifier les faits avec l'audité (contradiction), identifier les bonnes pratiques.
6. **Réunion de clôture** : restitution des constats, écoute des réponses, validation factuelle, discussion des recommandations et plans d'action.
7. **Rapport** : version provisoire (contradictoire) puis finale ; distribution contrôlée ; conservation.
8. **Suivi** : plans d'action, responsables, échéances, preuves de remédiation, tests de clôture, reporting au comité d'audit ; escalade des retards.
9. **Retour d'expérience** : mettre à jour la méthodologie, les programmes de travail, la cartographie des risques.

**Éléments d'un programme d'audit / plan de mission :** objectif, périmètre et exclusions, critères (référentiels), risques et contrôles clés à tester, tests prévus par contrôle (nature, échantillon, preuve attendue), ressources et compétences, calendrier, livrables, dépendances, considérations d'indépendance. À faire **valider** par le responsable de l'audit / comité d'audit.

**Approche par les risques** : tous les contrôles ne se valent pas. On concentre l'effort sur les **contrôles clés** qui couvrent les risques les plus élevés (accès privilégiés, changements en production, sauvegardes, flux financiers, données sensibles, fournisseurs critiques). On documente pourquoi un contrôle n'a pas été testé (risque faible, contrôle compensatoire, hors périmètre).

---

## 2. Contrôles par domaine (ce que l'auditeur teste)

### Q7. Gestion des accès et des identités (IAM) : que vérifier ?
**Principes :** identité unique et nominative, authentification forte, moindre privilège, séparation des tâches, cycle de vie (joiner/mover/leaver), revue périodique, traçabilité.

**Points de contrôle :**
- **Provisioning** : demande formalisée, approbation par le manager/propriétaire de la ressource, profil de droits aligné sur le rôle (RBAC), pas de droits par défaut trop larges. Documentation des rôles (matrice rôle ↔ permissions).
- **Authentification** : MFA pour les accès sensibles (admin, production, cloud, VPN, SaaS critiques), politique de mots de passe moderne (longueur, pas de rotation arbitraire, vérification contre les fuites, gestionnaire de mots de passe), SSO/OIDC, passkeys, résistance au phishing.
- **Comptes à privilèges** : comptes nominatifs, pas de compte partagé, accès **juste-à-temps** (JIT) et bastion/PAM, sessions enregistrées, double validation pour les actions critiques, revue renforcée, secrets/credentials de service non partagés.
- **Comptes de service / clés API** : inventaire, propriétaire, rotation, permissions minimales, pas de clés longue durée quand des rôles/Workload Identity sont possibles, stockage sécurisé (Vault/KMS), suppression des comptes orphelins.
- **Revues périodiques (access reviews)** : fréquence (au moins annuelle, trimestrielle pour les accès critiques), périmètre complet, réalisées par un valideur approprié (manager + propriétaire), preuve de la revue et des **actions** de retrait. ⚠️ Une revue « 100 % validée » sans retrait ni question est suspecte.
- **Départs et mutations** : révocation rapide (SLA défini, ex. < 24 h, immédiat pour les accès critiques), checklist, retrait des équipements, passation, revue des accès après départ, désactivation des comptes de service liés.
- **Sécurité des secrets** : pas de secrets dans Git/code/config/images/logs, coffre de secrets, rotation, accès audité, séparation par environnement.
- **Journalisation** : connexions réussies/échouées, actions d'administration, modifications de droits, exports de données ; logs protégés en intégrité, conservés, surveillés (alertes sur pics d'échecs, création de comptes admin, changement de rôle).
- **Applications métier** : contrôle des accès par rôle/permission (ex. `demo-rest-api` : 3 rôles, 19 permissions, `@PreAuthorize`, inscription publique forcée en `LECTEUR`, garde-fous anti-auto-suppression et dernier admin). Vérifier les tests d'autorisation et l'absence d'IDOR (accès à la ressource d'autrui).

**Tests typiques :** comparer la liste des actifs (population) à la liste des comptes ; vérifier des échantillons de joiner/mover/leaver ; ré-exécuter une revue d'accès ; inspecter les rôles et permissions ; tester un compte désactivé ; revue de configuration MFA ; scan de secrets ; vérifier l'horodatage et la conservation des logs.

### Q8. Gestion des changements : que vérifier ?
**Objectif** : que toute modification du SI (code, configuration, infrastructure, données, procédures) soit **autorisée, tracée, testée, réversible et maîtrisée**.

**Points de contrôle :**
- **Processus formel** : toute demande de changement est identifiée (ticket), catégorisée (standard / normal / urgent), évaluée (impact, risque, dépendances, sécurité), planifiée (fenêtre), approuvée (au bon niveau, avec séparation des tâches), testée, puis déployée et vérifiée. Retour arrière documenté.
- **Séparation des tâches** : le développeur ne déploie pas seul en production sans contrôle (revue + approbation par une autre personne, pipeline protégé) ; l'environnement de dev ne dispose pas d'accès en écriture à la prod ; les rôles de demande, d'approbation et de déploiement sont distincts ou compensés par des contrôles (revue obligatoire, approbation par PR, journalisation).
- **Revue de code et approbations** : PR obligatoire, au moins un relecteur indépendant, règles de protection des branches (pas de push direct sur `main`, statut CI requis, approbation), traçabilité ticket ↔ PR ↔ build ↔ déploiement.
- **Tests** : tests automatisés exécutés en CI, résultats conservés, tests d'intégration/sécurité, couverture des cas critiques, gates qualité (sonar, SAST, SCA).
- **CI/CD** : pipelines versionnés et revus, permissions minimales des runners, secrets protégés, artefacts signés/SBOM, provenance, séparation des environnements, approbations pour la production, déploiements tracés (qui, quoi, quand, version, commit), rollback possible et testé.
- **Infrastructure as Code** : changements d'infra via PR/IaC (Terraform, Helm, Kustomize), revus, versionnés, pas de modification manuelle non tracée (dérive), état verrouillé.
- **Changements d'urgence (emergency change)** : procédure définie, approbation a posteriori dans un délai court, documentation, revue après coup, suivi des changements d'urgence (trop nombreux = problème de processus).
- **Gestion des configurations** : baselines, CMDB/inventaire, contrôle des versions, changement de configuration critique (ex. pare-feu, DNS, IAM, secrets) tracé et approuvé.
- **Migrations de base de données** : versionnées (Flyway/Liquibase), revues, testées en préprod, compatibles avec la version précédente (expand/contract), sauvegardes avant changement destructif, séparation des rôles DDL/applicatif, pas de `ddl-auto=update` en prod.
- **Fin de période** : comparer le nombre de changements en production aux tickets approuvés ; rechercher les changements non tracés (accès direct, debug en prod, modifications manuelles).

**Tests typiques :** sélectionner un échantillon de changements (dont urgents) et suivre la trace complète (demande → approbation → tests → déploiement → vérification) ; vérifier les règles de protection des branches ; examiner les logs de déploiement ; tester un changement non autorisé ; vérifier les accès administrateurs et les rôles.

### Q9. Gestion des incidents et des problèmes : que vérifier ?
**Objectif** : détecter vite, contenir, communiquer, rétablir, apprendre, et respecter les obligations de notification.

**Points de contrôle :**
- **Processus** : canal unique de signalement (astreinte, service desk, alerting), classification/priorisation (impact × urgence), rôles (incident manager, communication), procédures d'escalade, contacts, outillage.
- **Détection** : supervision et alertes (métriques, logs, traces, synthétiques), couverture des composants critiques, alertes testées, seuils revus.
- **Réponse** : runbooks, délais cibles (MTTA, MTTR), communication (interne, clients, direction), journal de l'incident, gestion des crises, continuité.
- **Sécurité** : qualification « incident de sécurité » (vs incident opérationnel), procédure dédiée, préservation des preuves (forensic), isolation, notification aux autorités et aux personnes concernées (ex. **RGPD : notification à l'autorité de contrôle dans les 72 h**, notification aux personnes si risque élevé ; **NIS2 : alerte précoce 24 h, notification 72 h, rapport final 1 mois** ; DORA : reporting aux autorités), communication légale/RP.
- **Post-mortem** : analyse des causes racines (5 pourquoi, Ishikawa, sans blâme), actions correctives et préventives, responsables, échéances, suivi de la mise en œuvre, partage des leçons, mise à jour des runbooks/tests/alertes.
- **Problèmes / récurrences** : gestion des problèmes (ITIL), tendance des incidents, récurrence des mêmes causes, dette technique liée.
- **Indicateurs** : nombre d'incidents par gravité, MTTR, taux de récidive, incidents avec post-mortem, respect des SLA, incidents de sécurité, retards de remédiation.

**Tests typiques :** prendre un échantillon d'incidents (majeurs, sécurité, récents) et vérifier la trace complète (détection → résolution → communication → post-mortem → actions) ; vérifier qu'un incident critique a déclenché la procédure de notification ; vérifier que les actions des post-mortems sont réellement soldées ; tester les canaux d'alerte ; vérifier les droits d'accès aux logs et leur rétention.

### Q10. Continuité d'activité et reprise après sinistre (PCA/PRA) : que vérifier ?
**Définitions :**
- **PCA (plan de continuité d'activité)** : maintien des activités critiques en cas de sinistre (organisation, processus métier, modes dégradés, communications, sites, personnel).
- **PRA (plan de reprise d'activité / disaster recovery)** : rétablissement des services SI (infrastructure, données, applications) dans les délais et avec la perte de données acceptables.
- **RTO (Recovery Time Objective)** : durée maximale acceptable d'interruption du service.
- **RPO (Recovery Point Objective)** : perte maximale acceptable de données (en temps).
- **MTD (Maximum Tolerable Downtime)** : durée au-delà de laquelle l'impact devient inacceptable.
- **BIA (analyse d'impact sur l'activité)** : identifie les processus critiques, leurs dépendances et les RTO/RPO.

**Points de contrôle :**
- **Gouvernance** : politique de continuité, rôles et responsabilités, budget, sponsor, inventaire des activités critiques et des systèmes qui les supportent, dépendances fournisseurs.
- **Analyse** : BIA à jour, scénarios de sinistre (panne d'un composant, perte d'un site/zone/région, ransomware, erreur humaine, coupure réseau, fournisseur indisponible), RTO/RPO cohérents avec le métier et testés.
- **Sauvegardes** : couverture (bases, fichiers, configurations, secrets, code, IaC), fréquence cohérente avec le RPO, chiffrement, séparation (site/zone/compte, immuabilité/air gap contre ransomware), **restauration testée régulièrement** avec procès-verbal, conservation, contrôle d'accès, surveillance des échecs de sauvegarde.
- **Réplication / haute disponibilité** : multi-AZ, réplicas, bascule automatique ou manuelle, split-brain, cohérence, procédures de failover/failback.
- **Plans** : PRA/PCA documentés, à jour, avec procédures détaillées, contacts, prérequis, arbre de décision, modes dégradés, communication de crise, rôles de crise.
- **Tests et exercices** : fréquence définie (au moins annuelle, plus pour les systèmes critiques), scénarios réalistes, résultats mesurés (RTO/RPO réellement atteints), écarts documentés, plans d'action suivi. Un PRA jamais testé n'a aucune valeur.
- **Fournisseurs critiques** : RTO/RPO contractuels, clauses de continuité, plans de sortie (exit plan), dépendances communes (risque de concentration cloud), attestations (ISO 22301, SOC 2).
- **Après sinistre** : retour d'expérience, mise à jour des plans, communication, assurance.

**Tests typiques :** vérifier que la restauration d'une sauvegarde a été testée sur la période ; assister à un exercice ou examiner son compte rendu ; comparer les RTO/RPO annoncés aux résultats ; vérifier les sauvegardes des systèmes critiques (et des fichiers hors base) ; vérifier l'accès aux sauvegardes en cas de compromission (immutabilité, comptes séparés).

### Q11. Développement sécurisé et sécurité de la chaîne logicielle : que vérifier ?
- **Gouvernance SDLC** : politique de développement sécurisé, rôles, formation des développeurs, exigences de sécurité dans la définition de « fini », revue de sécurité proportionnée au risque.
- **Conception** : threat modeling (STRIDE) pour les systèmes critiques, exigences de sécurité (OWASP ASVS), revue d'architecture, privacy by design.
- **Code** : revues de code obligatoires, analyse statique (SAST), analyse des dépendances (SCA) avec seuils, détection de secrets (secret scanning), qualité (linters, SonarQube), règles d'architecture (ArchUnit), interdiction des secrets en dur, validation des entrées, gestion d'erreurs sans fuite d'information, logs sans données sensibles.
- **Tests** : tests unitaires/intégration, tests de sécurité (auth, autorisation, IDOR, injection), DAST, tests de contrat, fuzzing sur les parseurs critiques, tests de charge.
- **Dépendances et chaîne d'approvisionnement** : inventaire (SBOM — CycloneDX/SPDX), scan continu des CVE, politique de remédiation par criticité (ex. critique < 7 j, haute < 30 j, moyenne < 90 j), gestion des licences, dépôts de confiance, épinglage des versions, protection contre le typosquatting/dependency confusion, revue des nouvelles dépendances.
- **Build et CI/CD** : isolation des runners, permissions minimales, secrets protégés (OIDC fédéré, pas de clés cloud longue durée), actions/plugins épinglés par commit SHA, revue des pipelines (le pipeline est du code), approbations, séparation des environnements, artefacts signés (cosign/Sigstore), provenance de build (SLSA), registre privé, scan d'images (Trivy/Grype), images minimales non-root, pas de secrets dans les images.
- **Gestion des vulnérabilités** : inventaire des actifs, scan continu, priorisation par exploitabilité/impact (contexte, exposition, EPSS/CVSS, correctifs disponibles), suivi des délais de remédiation, gestion des exceptions/vulnérabilités acceptées avec justification et échéance, métriques.
- **Environnements** : séparation dev/test/préprod/prod, pas de données de production non anonymisées dans les environnements inférieurs, accès restreints, configuration de production durcie.
- **Référentiels** : OWASP Top 10, OWASP ASVS (niveaux 1–3), OWASP SAMM (maturité), NIST SSDF, SLSA, CIS.

**Tests typiques :** examiner la configuration des règles de protection de branches et l'historique des PR ; vérifier un échantillon de vulnérabilités critiques (délai de remédiation, preuve de correction) ; inspecter le pipeline CI (secrets, permissions, actions épinglées, artefact signé) ; vérifier l'absence de secrets dans l'historique Git ; vérifier la séparation des environnements ; examiner les résultats SAST/DAST/SCA ; vérifier les droits des runners.

### Q12. Protection des données et vie privée (RGPD) : que vérifier ?
**Principes RGPD** : licéité, loyauté et transparence ; limitation des finalités ; **minimisation** ; exactitude ; limitation de la conservation ; intégrité et confidentialité ; **responsabilité** (accountability).
- **Bases légales** : consentement, contrat, obligation légale, intérêt légitime, sauvegarde d'intérêts vitaux, mission d'intérêt public ; documentées.
- **Droits des personnes** : accès, rectification, effacement, limitation, portabilité, opposition, retrait du consentement, décisions automatisées ; procédures et délais (1 mois, prolongeable) ; preuve de traitement des demandes.
- **Information et consentement** : politiques de confidentialité, registre des consentements, gestion des cookies/traceurs (consentement préalable, refus aussi simple que l'acceptation).
- **Registre des traitements** : à jour, complet (finalité, catégories de données, destinataires, transferts, durées, mesures de sécurité).
- **AIPD / DPIA** : réalisée pour les traitements à risque élevé (surveillance systématique, données sensibles, grande échelle, profilage, vulnérables, croisement de données) ; mesures et validation.
- **Sous-traitants** : contrats (DPA — article 28) avec obligations (instructions, confidentialité, sécurité, sous-traitance ultérieure, assistance, suppression/restitution), liste des sous-traitants, due diligence, audits.
- **Transferts hors UE** : décision d'adéquation, clauses contractuelles types (CCT), mesures complémentaires (chiffrement, pseudonymisation), analyses d'impact des transferts.
- **Violations de données** : procédure de détection, qualification, notification à l'autorité sous **72 h**, information des personnes si risque élevé, registre des violations, post-mortem.
- **Sécurité des données** : classification (public/interne/confidentiel/restreint, PII, données sensibles), chiffrement au repos et en transit, gestion des clés, contrôle d'accès, masquage/tokenisation, **données de test anonymisées** (jamais de copie de prod non anonymisée), pseudonymisation, sauvegardes, logs sans PII, DLP.
- **Rétention et suppression** : durées définies par finalité, purge automatique documentée, suppression effective (y compris sauvegardes, caches, index de recherche, journaux, sous-traitants) ou anonymisation ; gestion des obligations légales de conservation (ex. facturation, audit) à concilier avec le droit à l'effacement.
- **Privacy by design / default** : minimisation dans les formulaires et API, paramètres par défaut protecteurs, DPO désigné si nécessaire, formation, analyse d'impact.
- **Localisation et souveraineté** : régions, résidence, accès depuis l'étranger, support des fournisseurs.

**Tests typiques :** examiner le registre et sa cohérence avec les systèmes réels ; vérifier une demande d'exercice des droits de bout en bout ; vérifier les durées de rétention dans les scripts/jobs et les bases ; vérifier les DPA ; vérifier les sauvegardes et environnements de test ; vérifier la procédure de violation (à blanc) ; vérifier les cookies et le CMP ; vérifier les transferts.

### Q13. Comment auditer un prestataire / un service cloud ?
- **Modèle de responsabilité partagée** : clarifier qui sécurise quoi (infra physique, hyperviseur, réseau, OS, runtime, application, identités, données, configuration). L'audit du client porte sur **sa** part, pas sur celle du fournisseur (sauf assurance).
- **Assurances du fournisseur** : rapports SOC 2 Type II, ISO 27001/27017/27018, PCI DSS AoC, CSA STAR, résultats de pentest (lettre d'attestation), portée et date, exceptions/qualifications ; **lire les exceptions** et vérifier la couverture des services réellement utilisés.
- **Contrat** : SLA (disponibilité, RTO/RPO), obligations de sécurité, notification d'incident, sous-traitance ultérieure, localisation des données, droit d'audit, réversibilité et **plan de sortie** (format des données, délais, coûts, suppression), assurances, confidentialité, responsabilité.
- **Due diligence** : dépendance à un fournisseur unique (concentration), santé financière, historique d'incidents, certification, sécurité de la chaîne d'approvisionnement, exposition géopolitique.
- **Configuration client** : IAM (rôles, MFA, moindre privilège, pas de clés root), réseau (VPC, sous-réseaux privés, security groups, pas de stockage public), chiffrement (KMS, clés gérées par le client), journalisation (audit logs activés et centralisés), sauvegardes et réplication, alerting, Politiques (SCP, Azure Policy), CSPM.
- **Sous-traitance en chaîne** : cartographier les fournisseurs critiques et leurs dépendances, exiger la transparence, vérifier les engagements de résidence.
- **Sortie** : réversibilité testée (export des données, migration), propriété des données, suppression certifiée en fin de contrat.

### Q14. Comment auditer une application web / API (revue de sécurité) ?
**Approche par couches (référence OWASP ASVS) :**
- **Architecture et menaces** : diagramme de flux, frontières de confiance, actifs, threat model, revue des décisions de sécurité.
- **Authentification** : politiques, MFA, résistance au brute force/credential stuffing (rate limiting, verrouillage, détection), gestion des sessions (expiration, rotation, fixation), JWT (signature, algorithme, expiration, audience, issuer, stockage, révocation, rotation de clé), OAuth2/OIDC (PKCE, redirect URI, state, scope), secrets.
- **Autorisation** : contrôle systématique côté serveur, autorisation par ressource (IDOR), RBAC/ABAC, principe du moindre privilège, rôles par défaut, tests d'accès horizontal et vertical, endpoints d'administration protégés.
- **Validation et injections** : validation des entrées et sorties, SQLi/NoSQLi (requêtes paramétrées, ORM correct), commandes OS, templates (SSTI), désérialisation, path traversal, upload de fichiers (type réel/magic bytes, taille, stockage hors webroot, antivirus, nom généré), SSRF (allowlist), XXE, open redirect, CRLF.
- **Sécurité côté client** : XSS (encodage contextuel, CSP), CSRF (protection ou absence de cookies d'auth), CORS (origines explicites, pas de `*` avec credentials), en-têtes (HSTS, `X-Content-Type-Options`, `X-Frame-Options`/`frame-ancestors`, `Referrer-Policy`, `Permissions-Policy`), stockage des tokens, fuite d'informations.
- **Erreurs et logs** : messages d'erreur non révélateurs (pas de stacktrace), codes cohérents (401/403/404), journalisation des événements de sécurité, audit trail, pas de PII/secrets dans les logs, alerting.
- **Disponibilité / abus** : rate limiting, quotas, taille des requêtes, timeouts, pagination bornée, protection des endpoints coûteux (login, recherche, export), gestion des ressources (pool, threads).
- **Configuration / infrastructure** : durcissement, Actuator/console d'admin non exposés, TLS, secrets, dépendances vulnérables, séparation des environnements, sauvegardes.
- **Vie privée** : minimisation, consentement, rétention, PII dans les réponses/logs/URLs.

**Dans `demo-rest-api` (exemples de points à auditer) :**
- Sécurité : JWT HS512 avec clé ≥ 512 bits et issuer vérifié ; refresh opaque haché SHA-256, rotation, détection de réutilisation, `noRollbackFor` ; rechargement utilisateur par requête ; RBAC `@PreAuthorize` ; inscription forcée en `LECTEUR` ; garde-fous dernier admin ; 401/403 génériques sans énumération ; CORS explicite ; CSRF désactivé cohérent avec l'absence de cookie d'auth ; upload validé par magic bytes ; tri en liste blanche ; erreurs sans stacktrace.
- Points à améliorer/auditer : pas de rate limiting sur login/inscription ; une seule clé JWT sans `kid`/rotation ; pas de purge des refresh expirés ; refresh token retourné dans le corps (choix de stockage client à documenter) ; pas de vérification d'e-mail/MFA ; pas de journal d'audit dédié (logs applicatifs seulement) ; Swagger/Actuator à restreindre en prod (déjà prévu) ; stockage local des fichiers ; en-têtes de sécurité (HSTS/CSP) à porter par le proxy/gateway ; dépendances à scanner ; pas de pipeline CI de sécurité.

### Q15. Quelle différence entre audit de code, revue d'architecture, test d'intrusion et audit de configuration ?
| Activité | Question posée | Méthode | Forces | Limites |
|---|---|---|---|---|
| **Audit / revue de code** | Le code est-il sûr, maintenable, conforme aux pratiques ? | Lecture ciblée, SAST, revue des dépendances, secrets, tests | Trouve les causes racines, couvre les cas non exécutables | Ne voit pas l'environnement déployé ; risque de biais si l'échantillon est mauvais |
| **Revue d'architecture** | Les choix structurels permettent-ils d'atteindre les exigences (sécu, dispo, perf, coût) ? | Entretiens, diagrammes, ADR, scénarios de qualité, ATAM light | Prévient les problèmes coûteux et systémiques | Reste théorique si non confrontée au runtime |
| **Test d'intrusion** | Peut-on exploiter le système réel ? | Tests offensifs (manuel + outils) sur périmètre et règles définis | Prouve l'exploitabilité réelle, révèle des chaînes | Instantané, limité au périmètre, peut manquer des failles logiques ; ne remplace pas l'audit |
| **Audit de configuration** | Les systèmes sont-ils durcis et conformes aux benchmarks ? | Scans, comparaison CIS/benchmarks, revue IAM/réseau | Scalable, objectif, continu | Ne détecte pas les failles logiques métier ; génère des faux positifs |
| **Audit de conformité / certification** | Le système de management et les contrôles respectent-ils les exigences ? | Preuves, échantillonnage, entretiens, tests | Vision globale, assurance externe | Peut se transformer en exercice documentaire si mal mené |

**En entretien** : ne les oppose pas, montre leur **complémentarité** dans un programme de sécurité (préventif → détectif → correctif ; conception → build → run ; continu → périodique).

### Q16. Comment auditer les bases de données et les données ?
- **Accès** : comptes nominatifs, rôles (DBA, lecture, écriture applicative), pas d'accès applicatif avec droits DDL/superuser, moindre privilège, accès DBA via bastion/PAM, MFA, revue des accès, comptes de service avec secret dans un coffre.
- **Durcissement** : versions supportées, correctifs, configuration (authentification, chiffrement TLS, `pg_hba.conf`/réseau, pas d'exposition Internet, désactivation des fonctionnalités inutiles, logs).
- **Chiffrement** : au repos (TDE/disque/KMS), en transit (TLS), sauvegardes chiffrées, gestion des clés (rotation, séparation des rôles).
- **Sauvegardes et reprise** : fréquence vs RPO, restauration testée, PITR, immutabilité/air gap, séparation des comptes de sauvegarde, surveillance.
- **Audit et logs** : `pgaudit`/logs de connexion, journalisation des requêtes DDL et des accès sensibles, conservation, protection, corrélation avec les logs applicatifs, alerte.
- **Intégrité et disponibilité** : réplication, bascule, cohérence, verrous, supervision, capacité, index, plan de maintenance (vacuum, statistiques).
- **Données personnelles** : classification, localisation des tables sensibles, durées de rétention, anonymisation des environnements de test, masquage dans les exports/outils BI, accès aux données de production restreint, traçabilité des exports.
- **Séparation des tâches** : celui qui développe n'a pas les droits DBA en prod ; les migrations passent par un pipeline revu ; pas de modification manuelle non tracée.
- **Sécurité applicative côté données** : requêtes paramétrées (pas de concaténation SQL), validation, permissions au niveau des lignes (RLS si multi-tenant), chiffrement des colonnes sensibles (tokenisation).

### Q17. Checklist d'audit cloud, Kubernetes et CI/CD (niveau technique)
**Cloud (AWS/Azure/GCP) :**
- [ ] Comptes/abonnements cloisonnés par environnement et par équipe ; politique d'organisation (SCP/Azure Policy) ; pas de clé root/owner utilisée au quotidien.
- [ ] IAM : MFA, fédération SSO, rôles plutôt que clés longue durée, moindre privilège, revue périodique, accès cross-account contrôlés.
- [ ] Réseau : VPC, sous-réseaux privés, pas de base/stockage public, security groups restrictifs, flux sortants maîtrisés, DNS, WAF, DDoS.
- [ ] Stockage : buckets privés, chiffrement (KMS), versioning/object lock, journalisation des accès, aucune donnée sensible en clair.
- [ ] Journalisation : CloudTrail/Activity Logs/audit logs activés, centralisés, protégés, alertes sur actions sensibles.
- [ ] Sauvegardes, réplication, tests de restauration, RTO/RPO.
- [ ] CSPM, scan de configuration, alertes sur dérive, patching, images/VM à jour.
- [ ] Gestion des secrets (Secrets Manager/Vault/KMS), rotation, pas de secrets dans les variables d'environnement en clair si évitable.
- [ ] Coûts : tags, budgets, alertes, revue FinOps.

**Kubernetes :**
- [ ] RBAC minimal, pas de cluster-admin par défaut, comptes de service dédiés, désactivation de l'automount du token si inutile.
- [ ] Pod Security Standards, `runAsNonRoot`, `readOnlyRootFilesystem`, `allowPrivilegeEscalation: false`, `capabilities: drop ALL`, pas de `privileged`/`hostPath`/`hostNetwork`.
- [ ] NetworkPolicies (par défaut deny, flux autorisés), isolation des namespaces par environnement/équipe.
- [ ] Secrets externalisés (Vault/CSI/External Secrets), chiffrement des secrets au repos dans etcd, accès API server restreint.
- [ ] Admission control (OPA Gatekeeper/Kyverno), images depuis registres de confiance, signées, scannées, tags immuables/digest.
- [ ] Probes liveness/readiness/startup, requests/limits, PDB, HPA, graceful shutdown.
- [ ] Journalisation d'audit du plan de contrôle, monitoring, alertes, sauvegardes etcd/PVC, montées de version.
- [ ] Ingress/TLS, certificats (renouvellement), WAF, exposition minimale.

**CI/CD :**
- [ ] Le pipeline est du code revu, versionné, avec règles de protection de branche.
- [ ] Permissions minimales des runners/jobs, pas de secrets exposés aux forks/PR, protection des environnements (approbations).
- [ ] Actions/dépendances épinglées par SHA/version, registre de confiance, protection contre la typosquatting.
- [ ] Secrets via OIDC/coffre, pas de clés cloud longue durée, masquage dans les logs, audit des accès.
- [ ] Build reproductible, artefact immuable, image scannée, SBOM, signature, provenance (SLSA).
- [ ] Séparation build / déploiement, promotion d'artefact identique entre environnements, pas de rebuild par env.
- [ ] Traçabilité : commit → build → artefact → déploiement ; journaux conservés.
- [ ] Scan SAST/SCA/secrets/IaC, gates qualité, résultats conservés et remédiés.
- [ ] Rollback testé, migrations compatibles (expand/contract), déploiement progressif.

### Q18. Quels indicateurs (KRIs/KPIs) suivre en audit / sécurité ?
| Domaine | Indicateurs (exemples) | Utilité |
|---|---|---|
| **Vulnérabilités** | % de CVE critiques corrigées dans le délai SLA ; âge médian des vulnérabilités ; dettes d'exception | Mesure l'efficacité du patch management |
| **Accès** | % de comptes avec MFA ; comptes orphelins ; % de revues d'accès à temps ; délai de révocation au départ | Risque d'accès |
| **Changements** | % de changements avec approbation/preuve ; taux de changements d'urgence ; CFR (DORA) ; lead time | Maîtrise du changement |
| **Incidents** | MTTR, MTTA, nombre d'incidents par gravité, % avec post-mortem, récidive | Résilience et apprentissage |
| **Sauvegardes** | % de sauvegardes réussies ; % de restaurations testées sur la période ; RTO/RPO réels vs cibles | Continuité |
| **Audit interne** | % de recommandations soldées dans les délais ; ancienneté des constats ouverts ; taux de récidive | Efficacité de la gouvernance |
| **Fournisseurs** | % de fournisseurs critiques avec due diligence à jour/SOC 2/ISO ; écarts de SLA | Risque tiers |
| **RGPD** | Demandes de droits traitées dans les délais ; violations notifiées dans les 72 h ; % de traitements avec AIPD | Conformité |
| **Sécurité applicative** | % d'applications couvertes par SAST/DAST ; % d'applications évaluées ASVS ; délai de correction | Maturité AppSec |
| **DORA** | Fréquence de déploiement, lead time, change failure rate, MTTR | Performance de livraison |
| **Coûts / FinOps** | Écart budget, coût par transaction/tenant, gaspillage | Soutenabilité |

**Bonnes pratiques :** peu d'indicateurs, liés à une décision, définis précisément (numérateur/dénominateur), tendance dans le temps, comparés à une cible, présentés à la direction avec les actions. **Éviter** les métriques « vanité » ou manipulables.

---

## 3. Exécution de la mission, restitution et éthique

### Q19. Quelles techniques d'audit utiliser sur le terrain ?
- **Entretiens** : questions ouvertes (« montrez-moi comment vous faites »), puis précises ; ne pas se contenter de déclarations ; demander une démonstration ; séparer les interlocuteurs ; noter et faire valider.
- **Walkthrough** : suivre un cas réel de bout en bout (une demande d'accès, un changement, un incident, une demande RGPD) avec l'opérationnel, en observant les traces.
- **Inspection documentaire** : politiques, procédures, contrats, rapports, tickets, logs, configurations ; vérifier date, version, approbation, application réelle.
- **Observation** : regarder faire (revue d'accès, déploiement, restauration) ; attention à l'effet Hawthorne (on se comporte mieux quand on est observé).
- **Ré-exécution (reperformance)** : refaire le contrôle soi-même (recalculer, rejouer une requête, tester un droit, restaurer une sauvegarde dans un environnement de test).
- **Analyse de données (CAAT)** : interroger les populations complètes (tous les comptes, tous les changements, tous les incidents) pour cibler les anomalies ; scripts reproductibles et documentés.
- **Échantillonnage** : définir la population et la période, vérifier l'exhaustivité, choisir la méthode (aléatoire, systématique, stratifié, raisonné par le risque), documenter la taille et la sélection, extrapoler avec prudence, investiguer chaque exception.
- **Tests par surprise / inopinés** : vérifier un état réel (compte désactivé, accès révoqué, sauvegarde présente) sans préavis.
- **Triangulation** : croiser plusieurs sources (déclaration + configuration + logs + observation) ; une preuve isolée est faible.
- **Scepticisme professionnel** : ne pas présumer que c'est vrai parce que c'est affirmé ; chercher l'exception ; se méfier des preuves trop parfaites, fabriquées pour l'audit.

**⚠️ Pièges de collecte :**
- Ne pas vérifier l'**exhaustivité** de la population (liste fournie incomplète).
- Échantillon **choisi par l'audité** (biais de sélection).
- Période d'audit **incohérente** entre les sources.
- Preuves **non datées** ou **non contextualisées** (quel serveur, quel environnement ?).
- Se fier à un **rapport d'outil** sans regarder la couverture et les faux positifs/négatifs.
- Conclure sur un contrôle à partir d'un seul cas.
- Ne pas documenter les tests négatifs / ce qui n'a pas été testé.

### Q20. Comment rédiger un constat d'audit et un rapport ?
**Structure d'un constat (méthode des 5 C ou « finding ») :**
1. **Condition** : ce que l'on a observé, factuellement (quoi, où, quand, combien, sur quel échantillon).
2. **Critère** : ce qui était attendu (politique, ISO 27001 Annexe A X.Y, RGPD article, OWASP ASVS, bonne pratique, contrat) — cite la référence précise.
3. **Cause** : pourquoi l'écart existe (pas de processus, contrôle non exécuté, formation insuffisante, outil mal configuré, priorisation). Remonter à la cause racine sans accuser les personnes.
4. **Conséquence / effet / risque** : ce qui peut arriver et l'impact (confidentialité, intégrité, disponibilité, conformité, financier, réputation). Qualifie le **niveau de criticité** et justifie-le.
5. **Recommandation** : action concrète, réaliste, proportionnée, tournée vers le résultat attendu (pas une recette technique imposée si ce n'est pas le rôle de l'audit), avec éventuellement des options et des mesures compensatoires à court terme.
6. **Réponse de la direction / plan d'action** (dans le rapport ou en annexe) : action, responsable, échéance, preuve de remédiation acceptée.

**Structure d'un rapport d'audit :**
1. **Page de garde** : titre, référence, destinataires, classification, date, version, auteur(s).
2. **Synthèse exécutive** : 1 page pour la direction — objectifs, périmètre, **opinion globale** (satisfaisant / partiellement satisfaisant / insatisfaisant), principaux constats et risques, tendance, priorités. Accessible aux non-techniciens.
3. **Contexte et objectifs** : activités concernées, enjeux, risques, questions d'audit.
4. **Périmètre et exclusions** : systèmes, processus, sites, période, limites (ce qui n'a pas été audité et pourquoi).
5. **Critères et référentiels** : normes, politiques, réglementation.
6. **Méthodologie** : approche, techniques, échantillons, taille, limites, considérations d'indépendance.
7. **Résultats détaillés** : constats numérotés, hiérarchisés (critique / majeur / modéré / mineur ou observation), forces et bonnes pratiques, tableau récapitulatif.
8. **Conclusion / opinion** : niveau d'assurance, risques résiduels, sujets à surveiller.
9. **Recommandations et plan d'action** : priorisées, responsables, échéances, mesures compensatoires.
10. **Annexes** : preuves, matrices de risque, détails techniques, réponses de la direction, glossaire.

**Qualités d'un bon rapport :**
- **Factuel, précis, sourcé** (référence à la preuve, à l'échantillon, à la date) ; pas d'affirmations sans preuve.
- **Proportionné** : criticité justifiée, pas de dramatisation ni de minimisation.
- **Constructif** : orienté remédiation, reconnaît les forces.
- **Lisible** : synthèse exécutive sans jargon, détails techniques en annexe.
- **Contradictoire** : les faits ont été validés avec l'audité avant la version finale ; ses réponses sont intégrées ou annexées.
- **Sans jugement de personne** : on décrit des faits et des processus, pas des incompétences.
- **Confidentiel et diffusable** : classification, liste de diffusion, versioning.

**⚠️ Erreurs fréquentes de rédaction :**
- Constat sans critère ni preuve (« les sauvegardes ne sont pas fiables »).
- Recommandation générique (« sensibiliser les équipes ») non actionnable.
- Mélanger plusieurs problèmes dans un même constat.
- Criticité non justifiée ou incohérente.
- Rapport qui ne dit pas ce qui a été **testé** ni les **limites** de l'audit.
- Cacher les mauvaises nouvelles en synthèse, ou noyer la direction sous 80 constats équivalents.

### Q21. Comment assurer le suivi des recommandations et des plans d'action ?
- **Registre unique** : chaque constat a un identifiant, une criticité, un propriétaire (responsable de l'action), une échéance, un statut, une preuve de remédiation attendue.
- **Validation du plan d'action** : l'action traite-t-elle la **cause racine** ? Est-elle proportionnée, réalisable, échéancée ? Sinon, demander une meilleure action.
- **Suivi périodique** : revue mensuelle/trimestrielle, reporting à la direction et au comité d'audit ; alertes sur les retards (escalade selon la gouvernance).
- **Clôture** : **test de remédiation** (pas seulement la déclaration « c'est fait ») sur un échantillon ou en totalité ; vérifier la preuve, la date, l'absence de régression ; documenter la clôture.
- **Risque accepté** : si la direction accepte le risque, documenter la décision (qui, pourquoi, jusqu'à quand, surveillance, mesures compensatoires) et suivre son expiration.
- **Récurrence** : si un constat revient, traiter la cause profonde (processus, moyens, culture, priorisation) et remonter au niveau approprié.
- **Indicateurs** : taux de clôture dans les délais, ancienneté moyenne des constats ouverts, retards, constats critiques ouverts.

### Q22. Quelles règles d'éthique, d'indépendance et de conduite pour l'auditeur ?
- **Intégrité, objectivité, compétence, confidentialité, comportement professionnel** (référentiel IIA / Normes internationales d'audit interne, code de déontologie).
- **Indépendance et objectivité** : pas de conflit d'intérêts (ne pas auditer une solution que l'on a conçue ou un service que l'on a géré dans la période récente), rattachement hiérarchique qui protège l'indépendance, rotation, déclaration des liens personnels/financiers, pas de cadeaux.
- **Scepticisme professionnel** : douter des évidences, chercher à corroborer, documenter les contradictions.
- **Confidentialité** : accès aux données sensibles limité au nécessaire, protection des preuves, stockage sécurisé, anonymisation dans les rapports si nécessaire, diffusion restreinte.
- **Proportionnalité et respect** : audits conduits avec courtoisie, sans humiliation, sans accuser les personnes ; le but est de réduire le risque, pas de trouver un coupable.
- **Preuves** : ne pas fabriquer, altérer, supprimer ou sortir des preuves ; conserver la piste d'audit.
- **Rapport** : refléter la réalité, y compris les mauvaises nouvelles ; ne pas céder aux pressions pour atténuer un constat ; en cas de désaccord, le documenter.
- **Limites de la mission** : ne pas sortir du périmètre, signaler les risques importants découverts hors périmètre, ne pas donner de conseils opérationnels qui compromettraient l'indépendance (ou les documenter comme conseil distinct).
- **Développement professionnel** : maintenir les compétences (menaces techniques, cloud, IA, réglementation), certifications (CISA, CISSP, ISO 27001 Lead Auditor, etc.).

### Q23. Quels sont les pièges et erreurs classiques d'un audit ?
1. **Périmètre flou** ou qui change en cours de mission (scope creep) → dépassement, zones non couvertes.
2. **Critères non définis** ou découverts à la fin → constats contestables.
3. **Preuve insuffisante** → constats fragiles ou non factuels.
4. **Échantillon non représentatif** ou fourni par l'audité.
5. **Biais de confirmation** : chercher seulement ce qui confirme l'hypothèse initiale.
6. **Confondre déclaration et preuve** (« on a une politique », « c'est dans le ticket »).
7. **Auditer les documents et non la réalité** : politiques parfaites, pratique différente.
8. **Ne pas tester les contrôles clés** ni les systèmes les plus critiques.
9. **Hors période** : preuves postérieures à la date de clôture prises comme preuve.
10. **Changements en cours d'audit** : l'audité corrige pendant l'audit ; le signaler, tester la période et la mise en œuvre durable.
11. **Faux sentiment de sécurité** : certification ou rapport fournisseur sans lire le périmètre, les dates ni les exceptions.
12. **Constats non validés avec l'audité** → contestation en clôture, perte de crédibilité.
13. **Rapport non actionnable** : recommandations vagues, pas de priorisation, pas de responsabilités.
14. **Absence de suivi** : plans d'action jamais testés ni clôturés.
15. **Excès de zèle / tunnel technique** : auditeur qui ne voit que la faille technique et oublie le risque métier et la proportionnalité.
16. **Manque d'indépendance** : auditeur juge et partie, ou consultant qui vend la solution.
17. **Fuite de données sensibles** dans le rapport ou les preuves.
18. **Ne pas gérer les attentes** : délais, disponibilités des interlocuteurs, périmètre, format du livrable.
19. **Ignorer les forces** et bonnes pratiques : un rapport uniquement négatif est moins bien accepté.
20. **Rester dans le technique** : ne pas traduire les constats en risque métier pour la direction.

### Q24. Questions d'entretien typiques — niveau audit senior
1. **« Décrivez votre démarche d'audit de A à Z. »** → Cadrage/périmètre/critères → planification par les risques → programme de tests → collecte de preuves → analyse/constats → contradiction → rapport → suivi.
2. **« Comment choisissez-vous votre échantillon ? »** → Population exhaustive et période, sélection aléatoire/stratifiée/raisonnée par le risque, taille selon volume/risque/référentiel, documentation, évaluation des exceptions, pas d'échantillon fourni par l'audité.
3. **« Qu'est-ce qu'une preuve suffisante et appropriée ? »** → Voir Q5 : suffisante (couverture), appropriée (pertinente/fiable), datée, traçable, corroborée, conservée.
4. **« Comment auditez-vous la gestion des accès ? »** → Provisioning/approbation, MFA, moindre privilège, revues périodiques avec preuve des retraits, JIT/PAM, comptes de service, offboarding, logs, tests sur échantillon et ré-exécution.
5. **« Comment auditez-vous les changements en production ? »** → Processus, séparation des tâches, revue obligatoire, CI/CD, preuves de bout en bout, changements d'urgence, comparaison des changements réels avec les tickets approuvés, rollback.
6. **« Que vérifier dans un rapport SOC 2 ? »** → Type I vs II, période, périmètre (services/systèmes), critères, opinion, **exceptions/qualifications**, contrôles complémentaires (CUEC) à la charge du client, fraîcheur, adéquation aux services utilisés.
7. **« Comment auditez-vous le RGPD ? »** → Registre, bases légales, droits, DPA, transferts, AIPD, violations/72 h, rétention, sécurité, privacy by design, cookies, anonymisation des environnements de test.
8. **« Comment auditez-vous un fournisseur cloud ? »** → Responsabilité partagée, attestations (ISO/SOC2), contrat (SLA, RTO/RPO, notification, sortie), configuration client (IAM, réseau, chiffrement, logs), concentration, réversibilité.
9. **« Différence entre audit et pentest ? »** → Audit = évaluation des contrôles/exigences sur preuves, souvent holistique ; pentest = exploitation offensive périmétrée ; complémentaires, ni l'un ni l'autre ne couvre tout.
10. **« Comment rédigez-vous un constat ? »** → Condition, critère, cause, conséquence/risque, recommandation, criticité justifiée, preuve, réponse management ; sans jugement de personnes.
11. **« Comment gérez-vous un désaccord avec l'audité sur un constat ? »** → Revenir aux faits et au critère, montrer la preuve, écouter l'argument, corriger si erreur, documenter le désaccord non résolu, escalader si nécessaire.
12. **« Comment mesurez-vous l'efficacité de la fonction audit ? »** → Couverture des risques, constats clôturés dans les délais, récidive, satisfaction des parties prenantes, valeur ajoutée (risques évités), qualité des rapports, suivi des plans d'action.
13. **« Comment auditez-vous un système en cours de migration cloud ? »** → Double périmètre (legacy + cible), contrôles de transition (identités, données, cohérence, accès), risque de données dans les deux mondes, critères de sortie, documentation, sécurité de la migration, plan de rollback.
14. **« Comment intégrez-vous l'IA dans votre travail d'auditeur ? »** → Gain d'efficacité (analyse de données, revue de code, synthèse documentaire, détection d'anomalies), mais vérification humaine, confidentialité (ne pas envoyer de données sensibles à des outils non approuvés), traçabilité, biais/hallucinations, validation des sources. L'auditeur reste responsable de sa conclusion.
15. **« Comment auditez-vous la sécurité de la chaîne CI/CD ? »** → Voir Q17 : permissions, secrets, actions épinglées, protection des branches, signature/SBOM/provenance, séparation des environnements, approbations, traçabilité, scan des artefacts.
16. **« Qu'est-ce qui vous fait refuser un audit ou signaler une limite ? »** → Conflit d'intérêts, périmètre impossible à couvrir, absence d'accès aux preuves, pression pour modifier une conclusion, données sensibles hors cadre ; le documenter par écrit.
17. **« Racontez un constat difficile que vous avez dû défendre. »** → Exemple structuré : fait, critère, risque, réaction, preuve, résolution, leçon (rester factuel, ne pas personnaliser, écouter, documenter).
18. **« Comment priorisez-vous les recommandations ? »** → Risque (impact × probabilité), facilité/coût de mise en œuvre, dépendances, mesures compensatoires, quick wins vs actions structurelles, échéances réalistes, validation avec le management.
19. **« Qu'est-ce qu'un contrôle compensatoire ? »** → Contrôle alternatif qui réduit le risque en attendant la remédiation complète (ex. surveillance renforcée, double validation manuelle) ; il doit être documenté, temporaire et suivi.
20. **« Comment auditez-vous la continuité d'activité ? »** → BIA, RTO/RPO, sauvegardes testées, PRA/PCA à jour, exercices réels, résultats mesurés, écarts et actions, fournisseurs critiques, communication de crise.
21. **« Comment gérez-vous les données personnelles dans vos propres preuves et rapports ? »** → Minimisation, anonymisation/pseudonymisation, accès restreint, stockage chiffré, durée de conservation, suppression à la fin de la mission, classification du rapport.
22. **« Quelle est la différence entre efficacité de conception et efficacité opérationnelle ? »** → Le contrôle est-il bien pensé/adapté au risque vs a-t-il réellement fonctionné sur la période (preuves d'exécution sur échantillon).
23. **« Comment auditez-vous une API comme `demo-rest-api` ? »** → Voir Q14 : cadre ASVS, auth/JWT/refresh, RBAC/IDOR, validation/injections, erreurs, rate limiting, CORS/CSRF, upload, logging/audit, secrets, dépendances, configuration, tests.
24. **« Comment gérez-vous un audité qui ne fournit pas les preuves à temps ? »** → Relances tracées, escalade au sponsor, documenter la limitation dans le rapport (périmètre non couvert, opinion modifiée), ne pas conclure sans preuve.
25. **« Qu'est-ce que le risque résiduel et qui l'accepte ? »** → Risque restant après contrôles ; accepté formellement par le propriétaire du risque / la direction, documenté, avec échéance et surveillance ; pas l'auditeur.
26. **« Comment l'audit interne peut-il être utile sans être bloquant ? »** → Approche par les risques, proportionnalité, conseil en amont (sans perdre l'indépendance), automatisation des contrôles, langage métier, suivi constructif, quick wins.
27. **« Quelles évolutions réglementaires récentes connaissez-vous ? »** → NIS2 (cybersécurité, notification, chaîne d'approvisionnement, responsabilité dirigeants), DORA (résilience numérique du secteur financier, tests TLPT, tiers TIC), RGPD (amendes, transferts, IA), AI Act (systèmes d'IA à risque), PCI DSS v4, exigences de résilience et de transparence. (Citer ce que tu maîtrises réellement.)
28. **« Comment auditer l'usage de l'IA générative dans une entreprise ? »** → Inventaire des usages et outils approuvés, classification des données, confidentialité (pas de PII/secrets dans les prompts), formation, accès SSO, journalisation, évaluation des fournisseurs, modèles de menace (prompt injection, exfiltration, hallucinations), validation humaine, conformité AI Act/Machine Directive, propriété intellectuelle, coûts, plan de sortie.
29. **« Comment documentez-vous votre travail d'audit ? »** → Dossier de travail : programme, tests, sources, échantillons, preuves référencées, conclusions par contrôle, revue par un pair/superviseur, versionnement, conservation.
30. **« Pourquoi voulez-vous faire de l'audit ? »** → Réponse personnelle : goût de la rigueur et de la vision transversale, compréhension des risques et de la gouvernance, envie d'améliorer durablement les pratiques sans être dans l'exploitation, complémentarité avec le profil technique.

### Q25. QCM audit (20 questions, corrigé en fin)

1. Le risque résiduel est :
a) le risque avant contrôles b) le risque qui subsiste après contrôles c) uniquement le risque financier d) le risque accepté par l'auditeur
2. Une vulnérabilité est :
a) un acteur malveillant b) une faiblesse exploitable c) une conséquence financière d) un contrôle détectif
3. Le contrôle qui **détecte** un problème est :
a) préventif b) détectif c) correctif d) dissuasif uniquement
4. ISO 27001:2022 Annexe A contient :
a) 93 mesures réparties en 4 thèmes b) 12 exigences c) 5 fonctions d) 17 principes
5. Les 5 composantes du contrôle interne COSO sont :
a) EDM, APO, BAI, DSS, MEA b) environnement de contrôle, évaluation des risques, activités de contrôle, information & communication, surveillance c) Identifier, Protéger, Détecter, Répondre, Rétablir d) Préventif, Détectif, Correctif, Manuel, Automatisé
6. Un rapport SOC 2 **Type II** couvre :
a) une date donnée b) une période de temps c) uniquement la sécurité d) les états financiers
7. La notification d'une violation de données personnelles à l'autorité de contrôle RGPD doit intervenir :
a) sous 24 h b) sous 72 h c) sous 30 jours d) uniquement si plainte
8. PCI DSS s'applique :
a) à toutes les entreprises b) aux acteurs traitant des données de cartes bancaires c) uniquement aux banques centrales d) aux données de santé
9. La **suffisance** d'une preuve d'audit signifie :
a) elle est en quantité/couverture suffisante b) elle est en français c) elle est signée par le DSI d) elle date de moins de 7 jours
10. La **séparation des tâches** vise à :
a) accélérer les déploiements b) empêcher qu'une même personne maîtrise tout un processus critique c) supprimer les revues d'accès d) réduire les coûts cloud
11. Laquelle n'est **pas** une qualité attendue d'une preuve ?
a) pertinente b) fiable c) contemporaine de la période d) préparée par l'audité pour masquer les écarts
12. Le **RPO** est :
a) le temps max de rétablissement b) la perte de données maximale acceptable c) le plan de reprise d'activité d) le délai de notification
13. OWASP ASVS sert à :
a) scanner les dépendances b) fournir des exigences de vérification de sécurité applicative c) chiffrer les bases d) gérer les incidents
14. Un contrôle **clé** est :
a) un contrôle coûteux b) un contrôle indispensable à la réduction d'un risque important c) un contrôle réalisé par l'auditeur d) un contrôle automatique uniquement
15. La **piste d'audit** doit être :
a) modifiable par l'administrateur b) protégée en intégrité, horodatée, conservée et exploitable c) limitée à 24 h d'historique d) stockée uniquement dans les logs applicatifs
16. Dans un constat d'audit, le **critère** est :
a) l'observation faite b) la règle/norme attendue c) la recommandation d) la cause
17. L'auditeur doit documenter :
a) uniquement les réussites b) uniquement les échecs c) le périmètre, les tests, les preuves, les résultats et les limites d) seulement son opinion finale
18. NIS2 impose notamment :
a) uniquement aux PME b) aux entités essentielles/importantes des obligations de gestion des risques, notification d'incidents et de chaîne d'approvisionnement c) uniquement aux banques d) une certification ISO 27001 obligatoire pour tous
19. Le **scepticisme professionnel** consiste à :
a) refuser toutes les preuves b) ne pas présumer que les déclarations sont vraies sans les corroborer c) être agressif en entretien d) accepter les preuves les plus commodes
20. La clôture d'un constat d'audit doit s'appuyer sur :
a) la déclaration de l'audité b) un test de remédiation / une preuve vérifiée c) l'écoulement du délai d'un mois d) la décision de l'auditeur seul

#### Corrigé QCM
1. **b** — Risque restant après application des contrôles ; accepté par la direction, suivi.
2. **b** — Faiblesse exploitable par une menace ; le risque combine menace, vulnérabilité et impact.
3. **b** — Détectif (logs, alertes, réconciliation) ; préventif = empêche, correctif = répare.
4. **a** — ISO/IEC 27001:2022 : 93 mesures, 4 thèmes (organisationnelles 37, humaines 8, physiques 14, technologiques 34).
5. **b** — COSO : 5 composantes et 17 principes ; les autres listes sont COBIT, NIST CSF et la classification des contrôles.
6. **b** — Type II = efficacité des contrôles sur une période (vs Type I à une date).
7. **b** — 72 h après en avoir pris connaissance ; information aux personnes si risque élevé.
8. **b** — Tout acteur qui stocke, traite ou transmet des données de cartes (12 exigences).
9. **a** — Suffisante = assez de preuves (quantité, couverture, population) ; appropriée = pertinente et fiable.
10. **b** — Empêcher les conflits de rôles, la fraude et les erreurs : demander ≠ approuver ≠ exécuter ≠ contrôler.
11. **d** — Les preuves doivent être authentiques, pertinentes, fiables, datées et corroborées ; une preuve fabriquée pour masquer un écart est suspecte.
12. **b** — RPO = perte de données maximale acceptable ; RTO = durée max de rétablissement.
13. **b** — Application Security Verification Standard : exigences vérifiables (niveaux L1–L3) pour le développement et l'audit.
14. **b** — Contrôle qui couvre un risque majeur ; on concentre l'audit dessus.
15. **b** — Qui, quoi, quand, où, résultat ; protégée contre modification/suppression, conservée et exploitable.
16. **b** — Condition = fait observé ; critère = exigence de référence ; cause = pourquoi ; effet = risque/conséquence ; recommandation = action.
17. **c** — Le dossier d'audit doit permettre à un pair de comprendre le travail et de le refaire ; les limites font partie du rapport.
18. **b** — NIS2 : entités essentielles et importantes, gestion des risques, incidents (24 h/72 h/1 mois), chaîne d'approvisionnement, responsabilité dirigeants.
19. **b** — Douter de manière constructive, corroborer, chercher les exceptions, ne pas présumer.
20. **b** — La déclaration ne suffit pas : preuve vérifiée et test de remédiation avant clôture.

---

## 4. Glossaire express de l'audit SI

| Terme | Définition courte |
|---|---|
| **Assurance raisonnable** | Niveau d'assurance élevé mais non absolu apporté par un audit ; les limites sont documentées |
| **AIPD / DPIA** | Analyse d'impact relative à la protection des données (RGPD), obligatoire pour les traitements à risque élevé |
| **ASR** | Architecturally Significant Requirement (exigence structurante) |
| **BIA** | Business Impact Analysis : identification des activités critiques, dépendances, RTO/RPO |
| **CAAT** | Computer-Assisted Audit Techniques : analyse de données par outils/scripts |
| **CMDB** | Base de gestion des configurations (inventaire des actifs et de leurs relations) |
| **Contrôle compensatoire** | Contrôle alternatif réduisant le risque en attendant la remédiation |
| **COSO** | Cadre de contrôle interne (5 composantes, 17 principes) |
| **COBIT** | Cadre de gouvernance et management des SI (ISACA) |
| **DPA** | Data Processing Agreement : contrat de sous-traitance RGPD (article 28) |
| **Efficacité de conception / opérationnelle** | Le contrôle est bien pensé / il a réellement fonctionné sur la période |
| **Finding (constat)** | Écart entre une condition observée et un critère, avec cause, risque et recommandation |
| **IPPF / Normes IIA** | Cadre professionnel de l'audit interne (normes, code de déontologie) |
| **ITGC** | IT General Controls : contrôles généraux des SI (accès, changements, opérations) |
| **KRIs / KPIs** | Indicateurs de risque / de performance |
| **Matérialité** | Seuil d'importance relative d'un écart au-delà duquel il doit être remonté |
| **MTTD / MTTA / MTTR** | Temps moyen de détection / d'accusé de réception / de rétablissement |
| **NIS2** | Directive européenne sur la cybersécurité des entités essentielles et importantes |
| **DORA** | Règlement européen sur la résilience opérationnelle numérique du secteur financier |
| **PCA / PRA** | Plan de continuité d'activité / plan de reprise d'activité |
| **Piste d'audit (audit trail)** | Journal des actions sensibles, horodaté, protégé, conservé et exploitable |
| **Preuve suffisante et appropriée** | Quantité/couverture adéquates et pertinence/fiabilité |
| **RTO / RPO / MTD** | Temps max de rétablissement / perte max de données / durée max d'indisponibilité |
| **SAMM** | Modèle de maturité de la sécurité logicielle (OWASP) |
| **SBOM** | Software Bill of Materials : inventaire des composants logiciels |
| **SLSA** | Cadre de garantie de la chaîne d'approvisionnement logicielle |
| **SOC 2** | Rapport d'assurance sur les contrôles d'un prestataire (AICPA), Type I/II |
| **SMSI** | Système de management de la sécurité de l'information (ISO 27001) |
| **Scepticisme professionnel** | Attitude consistante de doute et de recherche de preuves |
| **Walkthrough** | Suivi pas à pas d'un cas réel pour comprendre et tester la conception d'un contrôle |

---

## 5. Pièges à réciter avant un entretien d'auditeur

1. **Pas de preuve = pas de constat.** Une déclaration n'est pas une preuve.
2. **Un contrôle non testé n'existe pas** pour l'auditeur — et un contrôle non exécuté échoue même s'il est bien conçu.
3. **Définis le périmètre, la période et les critères avant de commencer** ; écris-les.
4. **Vérifie l'exhaustivité de la population** avant de conclure sur un échantillon.
5. **L'audité corrige pendant l'audit** : ce n'est pas une preuve pour la période ; note-le et teste la durabilité.
6. **Lis les exceptions** des rapports SOC 2 / ISO / pentest ; vérifie la date, le périmètre et la couverture des services utilisés.
7. **Tout risque résiduel accepté l'est par la direction, par écrit, avec une échéance** — jamais par l'auditeur.
8. **Un constat se rédige avec des faits et un critère**, pas des jugements de personnes.
9. **La remédiation se clôt par un test**, pas par « c'est fait ».
10. **L'indépendance n'est pas négociable** : signale les conflits d'intérêts et les limites.
11. **Confidentialité** : les preuves et rapports ne fuient pas (données personnelles, secrets, accès).
12. **Traduis toujours le technique en risque métier** pour la direction : impact, conformité, coût, réputation.

> Le fichier 18 applique tout ceci au projet `demo-rest-api` : revue d'architecture, threat model STRIDE, audit de sécurité, programme d'audit, matrice de risques et exercices corrigés.
