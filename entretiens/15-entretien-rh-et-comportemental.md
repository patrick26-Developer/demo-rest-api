# 15 — Entretien RH, comportemental & négociation

> Les entretiens techniques éliminent les candidats qui ne savent pas ; l'entretien RH/comportemental élimine ceux qu'on **n'a pas envie de recruter**.
> Un bon profil technique peut être écarté pour un manque de structure, une critique de l'ancien employeur, une prétention salariale mal amenée ou l'absence totale de questions.
> Prépare **5 histoires STAR** réutilisables, ton pitch de 2 minutes, et 3 questions à poser. Tout le reste s'adapte.

---

## 1. Se présenter

### Q1. « Parlez-moi de vous » — comment structurer sa réponse ?
**Objectif du recruteur :** comprendre qui tu es en 90–120 secondes, ta cohérence de parcours, ton niveau réel, et ce qui t'amène à ce poste.

**Structure en 4 temps (méthode « présent → passé → pourquoi → futur ») :**
1. **Accroche (10 s)** : identité professionnelle en une phrase. « Développeur Java/Spring Boot avec X années d'expérience, spécialisé sur les API REST sécurisées et les bases PostgreSQL. »
2. **Passé / réalisations (40 s)** : 2 ou 3 expériences ou projets marquants, avec **résultat concret**. Pas une liste chronologique de tout ton CV : choisis ce qui est pertinent pour le poste.
3. **Projet de référence (30 s)** : si tu parles de `demo-rest-api` : « J'ai conçu une API REST complète en Spring Boot 4.2 / Java 25 / PostgreSQL, avec JWT + refresh rotatif, RBAC à 19 permissions, Flyway, ProblemDetail RFC 9457 et 68 tests d'intégration sur PostgreSQL réel. »
4. **Transition vers le poste (20 s)** : « Je cherche aujourd'hui à rejoindre une équipe avec de vrais enjeux techniques (microservices, sécurité, CI/CD), et votre poste correspond exactement parce que… »

**Exemple complet :**
> « Je m'appelle X. Je suis développeur Java/Spring Boot depuis N ans, avec un parcours orienté backend et API REST.
> Sur ma dernière expérience, j'ai travaillé sur [contexte métier] où j'ai [réalisation + impact chiffré : temps gagné, bugs évités, service déployé].
> Plus récemment, j'ai construit de bout en bout une API de référence, `demo-rest-api`, en Spring Boot 4.2, Java 25 et PostgreSQL 17 : authentification JWT avec refresh token opaque haché et rotation, RBAC fin, migrations Flyway, gestion d'erreurs normalisée RFC 9457, et une suite de 68 tests d'intégration sur base PostgreSQL réelle.
> Ce qui m'intéresse dans votre poste, c'est [élément précis de l'offre : équipe, stack, migration, échelle]. Je cherche une équipe où je peux apporter [rigueur sécurité / qualité / architecture] et continuer à progresser vers [objectif]. »

**⚠️ Pièges :**
- Réciter son CV du lycée à aujourd'hui.
- Donner uniquement des responsabilités sans résultats (« je faisais du développement »).
- Parler 5 minutes sans respirer.
- Être négatif sur un employeur précédent : faux.
- Donner une version identique pour tous les entretiens : le recruteur veut sentir que tu as lu l'offre.

**À éviter absolument :** « Je suis quelqu'un de motivé, sérieux, rigoureux » (creux). Remplace par des **faits**.

### Q2. « Pourquoi voulez-vous travailler chez nous / pourquoi ce poste ? »
Réponds en 3 cercles, du plus précis au plus large :
1. **Le produit / la mission** : ce que fait l'entreprise, ce qu'elle vend, ses clients, ses enjeux (croissance, migration cloud, conformité, performance). Cite un fait réel (site, produit, article, post LinkedIn).
2. **Le poste et la stack** : ce qui t'attire dans le poste (technologies, responsabilités, montée en compétence, périmètre d'architecture). Relie à ce que tu sais faire.
3. **L'équipe / la culture** : méthode de travail, qualité, revue de code, télétravail, formation, valeurs — cite ce qui ressort des entretiens précédents ou de l'offre.

**⚠️ Pièges :** « Je veux travailler chez vous parce que c'est une grande entreprise connue » (trop vague) ; « pour le salaire / la stabilité » (jamais en premier) ; « pour changer d'air » (négatif). On ne ment pas : si l'offre ne t'emballe pas, cherche ce qui te motive réellement (technos, équipe, secteur) ou ne postule pas.

### Q3. « Pourquoi vous et pas un autre candidat ? »
Trois arguments **différenciants**, appuyés sur des faits :
- **Technique** : maîtrise du socle Spring Boot + sécurité + persistance + tests d'intégration sur vraie DB (pas seulement des tutoriels).
- **Comportement** : autonomie, documentation, revue de code, goût des compromis assumés, capacité à expliquer les choix.
- **Adéquation au besoin** : si le poste demande par exemple de la sécurité ou de la migration, explique ce que tu as déjà fait de transférable.

**Exemple :** « Au-delà des compétences techniques, ce qui me distingue c'est ma façon de travailler : je documente mes décisions (ADR), j'écris des tests d'intégration sur un vrai PostgreSQL plutôt que des mocks partout, et je connais les pièges de Spring Boot — auto-invocation `@Transactional`, OSIV, N+1, rotation de refresh tokens — ce qui me permet de produire du code fiable dès le départ et de faire des revues utiles à l'équipe. »

### Q4. « Où vous voyez-vous dans 3 à 5 ans ? »
- Montre une progression **réaliste et alignée** avec le poste : approfondir l'architecture, devenir référent technique sur une zone, accompagner des juniors, contribuer aux choix techniques.
- **Évite** : « je ne sais pas », « à la place de mon manager », « j'aurai monté ma boîte », « je veux faire autre chose que du dev » (si tu postules dev).
- **Relie** au chemin de carrière proposé : « J'aimerais évoluer vers un rôle d'architecte / référent technique, sans quitter le code — je crois que les meilleurs architectes restent proches du terrain. »

### Q5. « Pourquoi quittez-vous votre poste actuel / pourquoi cherchez-vous ? »
- **Jamais** de critique de l'employeur, du manager ou des collègues, même si c'est mérité. Le recruteur imagine que tu parleras de lui pareil.
- Reformule en **recherche constructive** : « Je cherche une équipe à une échelle supérieure / davantage de responsabilités techniques / une vraie culture de test et de CI / des projets de migration… Mon poste actuel m'a beaucoup apporté (cite un point), mais il ne couvre plus ces dimensions. »
- Si tu es en poste : « Je ne suis pas en urgence, je cherche le bon projet. »
- Si licenciement / fin de mission / rupture : sois factuel, court, sans victimisation ni détail relationnel, puis recentre sur ce que tu recherches.
- Si trou de plusieurs mois : explique (formation, projet personnel, famille, santé si tu veux le partager) en une phrase, puis montre que tu es resté actif (veille, contributions, certifications, projet).
- **⚠️** Ne jamais dire « je me suis ennuyé », « l'ambiance était toxique », « mon chef était incompétent », « trop peu payé » (dire la fourchette plus tard, pas comme motif principal).

### Q6. « Quelle est votre plus grande faiblesse ? »
Question la plus mal traitée en entretien. **Règles :**
- Une **vraie** faiblesse, pas fausse (« je suis trop perfectionniste »), et **pas éliminatoire** pour le poste (ne dis pas « je ne sais pas travailler en équipe » pour un poste d'équipe).
- Explique **le contexte, les conséquences, ce que tu as mis en place, le progrès mesurable**.
- Exemples crédibles :
  - « J'avais tendance à vouloir trop élargir le périmètre d'un développement ou à sur-optimiser avant de mesurer. Aujourd'hui je m'impose de partir d'un besoin clair et de mesurer ; sur mes revues de code, je distingue ce qui est bloquant de ce qui est une amélioration. »
  - « Je suis à l'aise à l'écrit mais j'ai dû apprendre à dire non ou à recadrer en réunion, notamment quand un délai n'était pas tenable. Je prépare mes arguments avec des faits et je propose des alternatives. »
  - « Je connais moins l'infrastructure Kubernetes opérationnelle ; j'ai donc déporté la conteneurisation et le déploiement dans mon plan de montée en compétence, et je pratique sur un cluster local. »
- **⚠️ Pièges** : « je travaille trop », « je suis trop exigeant », « je ne vois pas de défaut » → perçus comme de la complaisance ; une faiblesse qui contredit le poste ; aucune action correctrice.

### Q7. « Parlez-moi d'un conflit / d'un désaccord avec un collègue ou un manager. »
- Choisis un désaccord **technique ou d'organisation**, pas un conflit de personnes.
- Montre : **écoute**, **faits et données**, **proposition d'alternative**, **résolution**, **relation préservée**, **leçon**.
- **STAR** : Situation (désaccord sur X : choix de lib, approche, délai) → Tâche (trouver une issue) → Action (écouter, objectiver, prototyper/benchmarker, escalader si désaccord persistant en proposant un arbitrage) → Résultat (décision documentée en ADR, consensus, livraison).
- **⚠️** : ne jamais se présenter comme la victime ou le héros seul ; ne pas dire « je l'ai signalé à son chef » ; ne pas nier tout conflit (« je n'en ai jamais ») — c'est suspect.

### Q8. « Racontez une erreur / un échec dont vous n'êtes pas fier. »
- **Choisis un échec réel avec impact**, mais **pas une faute professionnelle grave** (faille exploitée, perte de données, mensonge).
- Structure : **contexte → ce que tu as fait de travers → impact réel → cause racine (pas seulement la faute) → correction immédiate → ce que tu as changé durablement (processus, test, revue, monitoring)**.
- Exemple technique crédible : « J'ai déployé un changement de contrat API sans versionner : un client a cassé. J'ai ajouté un champ de compatibilité, prévenu les clients, puis inscrit dans le processus une revue des impacts API et des tests de contrat. »
- Autre : « Sur un correctif de sécurité, j'ai d'abord bloqué uniquement côté front ; en relisant, j'ai vu que l'endpoint restait accessible. J'ai corrigé côté serveur et ajouté un test d'autorisation par rôle. »
- **⚠️** : dire « je ne vois pas d'échec » est éliminatoire ; se justifier sans reconnaissance ; blâmer les autres.

### Q9. « Racontez une situation sous forte pression / deadline. »
- Montre que tu **priorises** au lieu de tout accepter : périmètre (MoSCoW), risques, communication précoce, découpage en livraisons, négociation du délai si nécessaire.
- Résultat : livré, quelles concessions, quel coût, ce que tu as appris.
- **⚠️** : ne glorifie pas les nuits blanches systématiques (« je dors 3 h pour tout livrer » = mauvaise pratique, risque pour l'équipe et pour toi).

### Q10. « Donnez un exemple d'initiative / de proactivité. »
- Choisis une action **hors de ta fiche de poste** : mise en place de tests manquants, refactoring d'un point douloureux, rédaction d'un guide, amélioration du pipeline, veille partagée, suppression d'une dépendance vulnérable, ajout d'un `X-Request-Id` / logs corrélés.
- Résultat mesurable + ce que tu as fait pour embarquer les autres (documentation, démonstration, revue).

### Q11. « Une réalisation dont vous êtes fier ? » / « Votre plus grande réussite ? »
- Prépare **deux versions** : une technique (projet `demo-rest-api`, migration, perfo) et une collective/organisationnelle (aider un junior, améliorer le processus de revue, résoudre un incident).
- Détaille le **problème initial**, ta **contribution personnelle** (pas « on a »), l'**impact**, ce que tu en retires.
- Ne pas viser uniquement la techno la plus « hype » : ce qui compte, c'est la difficulté surmontée.

### Q12. « Comment réagissez-vous aux critiques / au feedback ? »
- Montre l'**écoute active**, la **non-défensive**, la **reformulation**, la **décision** et le **suivi**.
- Exemple : « Lors d'une revue, on m'a fait remarquer que mes PR étaient trop grosses et difficiles à relire. Je suis passé à des branches plus courtes et des descriptions systématiques ; le délai de revue a baissé. »
- Distingue feedback sur le code (normal, non personnel) et feedback comportemental (plus difficile mais utile).

### Q13. « Comment travaillez-vous en équipe ? »
- Citer des **pratiques concrètes** : revue de code bienveillante et factuelle, pair programming ponctuel, documentation (README, ADR, runbook), communication écrite (tickets, comptes rendus), partage de connaissance, transparence sur l'avancement et les blocages, demande d'aide précoce.
- **⚠️** : « je préfère travailler seul » (si mal formulé) ; « l'équipe, c'est compliqué pour moi ». Si tu es plutôt introverti, reformule : « Je suis efficace en autonomie sur un sujet cadré, et je fais attention à partager régulièrement pour ne pas devenir un silo. »

### Q14. « Comment gérez-vous l'ambiguïté / les priorités contradictoires ? »
Méthode : clarifier l'objectif métier, lister les options et leurs conséquences, demander l'arbitrage au bon niveau (en ayant une recommandation), documenter la décision, paralléliser si possible, **dire non** explicitement et proposer un report.
Exemple : « Deux équipes me demandaient deux évolutions incompatibles sur le même délai ; j'ai chiffré chaque option, montré l'impact et proposé un ordre ; la décision a été prise en connaissance de cause et tracée dans le ticket. »

### Q15. « Comment apprenez-vous une nouvelle technologie ? »
- **Méthode** : documentation officielle d'abord (pas un blog de 2018), guide de démarrage, projet jouet minimal, comparaison avec ce que tu connais, lecture du code source si besoin, petites expérimentations, puis mise en pratique réelle (ex. `demo-rest-api` pour Spring Boot 4 / Jackson 3).
- **Veille** : sources (docs officielles, release notes, Spring blog, Baeldung en complément, conférences, newsletters, GitHub), fréquence, tri, carnet de notes.
- Donne un **exemple récent** : « Pour Spring Boot 4, j'ai lu les release notes et j'ai buté sur le changement de package de Jackson 3 (`tools.jackson`) ; j'ai vérifié dans les dépendances et le code des auto-configurations plutôt que de copier un exemple obsolète. »

### Q16. « Êtes-vous à l'aise avec le télétravail / le travail en hybride ? »
Sois honnête. Mets en avant les bonnes pratiques : environnement de travail dédié, communication écrite, disponibilité sur les plages d'équipe, caméra allumée en réunion, autonomie, demande d'aide si bloqué, séparation vie pro/perso.
Évite : « je travaille mieux seul chez moi donc je n'aime pas venir au bureau » (si l'entreprise est présentielle).

### Q17. « Avez-vous des questions ? »
**Oui, toujours.** Prépare 3–5 questions ; en poser 2–3 selon les échanges. Voir la liste détaillée en section 5.

---

## 2. La méthode STAR

| Lettre | Signification | À dire | Durée indicative |
|---|---|---|---|
| **S** | Situation | Contexte court : équipe, enjeu, contraintes (pas de roman) | 15–20 s |
| **T** | Tâche | Ce que **toi** tu devais faire / le problème à résoudre | 10–15 s |
| **A** | Action | Tes actions concrètes, dans l'ordre, avec les décisions et alternatives | 60–90 s |
| **R** | Résultat | Résultat mesurable + leçon / ce que tu ferais différemment | 20–30 s |

**Astuces :**
- Utilise « je » pour ce que tu as fait ; « nous » pour le collectif, en précisant ta contribution.
- **Un fait chiffré** par histoire (temps, %, nombre, volume).
- **Termine par la leçon** (ce que tu as appris / appliqué depuis).
- Prépare 5–6 histoires polyvalentes, **recyclables** pour plusieurs questions :
  1. **Réalisation technique** → `demo-rest-api` (fenêtre de 3–5 questions).
  2. **Échec / erreur** → un bug ou un choix corrigé.
  3. **Conflit / désaccord** → choix technique débattu.
  4. **Pression / deadline** → livraison sous contrainte.
  5. **Initiative / amélioration** → test, CI, documentation, migration.
  6. **Apprentissage rapide** → techno ou domaine nouveau.

### Exemple STAR complet (avec le projet)
**Question : « Racontez un problème technique difficile que vous avez résolu. »**

- **S** — « Sur mon projet `demo-rest-api`, j'ai implémenté un mécanisme de refresh token avec rotation : à chaque utilisation, l'ancien token est révoqué et un nouveau est émis. »
- **T** — « Le cas délicat : si un token déjà révoqué est présenté, c'est le signe d'un vol probable, il faut donc révoquer toutes les sessions de l'utilisateur… **mais** renvoyer quand même un 401. Or mon service lève une exception d'authentification ; par défaut, Spring annule la transaction et la révocation en masse était perdue. »
- **A** — « J'ai analysé le comportement de `@Transactional` : le rollback par défaut s'applique sur `RuntimeException`. J'ai donc annoté la méthode avec `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que la révocation soit bien commitée tout en propageant l'échec, puis ajouté un test d'intégration qui rejoue un ancien refresh token et vérifie que **toutes** les sessions sont révoquées et que la réponse est un 401 au format ProblemDetail. »
- **R** — « La révocation est désormais persistée et les sessions compromises sont coupées immédiatement, sans changer le contrat d'erreur. J'ai retenu que les frontières transactionnelles et les codes HTTP sont des choix de conception à tester explicitement, pas des détails. »

**Pourquoi cette histoire est bonne :** elle montre la maîtrise d'un piège rare (rollback transactionnel), la sécurité par défaut, la démarche de test, et un résultat vérifiable.

### Autres thèmes de questions comportementales (banque de questions à préparer)
| Compétence évaluée | Questions fréquentes |
|---|---|
| Autonomie | « Une tâche que vous avez menée seul de A à Z » ; « Comment procédez-vous face à un sujet que vous ne connaissez pas ? » |
| Collaboration | « Un collègue difficile » ; « Comment aidez-vous un junior ? » ; « Désaccord avec un architecte/manager » |
| Communication | « Expliquer une notion technique à un non-technicien » ; « Présenter un choix technique » |
| Adaptabilité | « Changement de priorités brutal » ; « Techno inconnue » ; « Legacy » |
| Rigueur | « Comment garantissez-vous la qualité ? » ; « Avez-vous déjà livré du code non testé ? » |
| Orientation résultat | « Un objectif difficile atteint » ; « Une amélioration mesurable » |
| Gestion du stress | « Incident de production » ; « Deadline raccourcie » ; « Conflit d'équipe » |
| Leadership (senior) | « Influence sans autorité » ; « Mentorat » ; « Arbitrage technique » ; « Faire adopter une pratique » |
| Intégrité | « Pression pour faire un raccourci non conforme » ; « Erreur masquée » |

**⚠️ Piège :** les recruteurs recoupent. Une histoire incohérente entre deux entretiens (dates, rôle, résultat) coûte très cher en crédibilité. Écris tes 6 histoires dans un fichier et relis-le avant chaque entretien.

---

## 3. Salaire, négociation, contrat

### Q18. « Quelles sont vos prétentions salariales ? »
**Préparation (avant l'entretien) :**
- Renseigne-toi : grilles/salaires du marché pour ton niveau, ta ville, ton secteur (Glassdoor, LinkedIn Salary, études de cabinets, offres avec salaire, réseau, APEC en France).
- Définis **3 chiffres** : le **plancher** (en dessous duquel tu refuses), la **cible** (ce qui te satisfait), le **haut** (justifié par ton profil). Pense **package** : fixe + variable + primes + avantages (mutuelle, prévoyance, tickets restaurant, CET, épargne salariale, jours de télétravail, formation, matériel) et **coût de la vie / trajets**.
- Prépare ta **formule** : « Pour ce niveau de responsabilités et au vu du marché, je situe ma fourchette entre X et Y ; je suis ouvert à en discuter selon l'ensemble du package. »

**Réponse type :**
> « Je suis à l'aise sur ce sujet. Après mes recherches sur le marché et compte tenu de mon expérience (Spring Boot, sécurité, tests d'intégration, conception), j'envisage une fourchette de X à Y k€ brut annuel, à discuter selon les missions et le package global. Quel est le budget prévu pour ce poste ? »

**Si on insiste pour un chiffre exact :** donne la fourchette, jamais un seul chiffre très bas. Si l'offre est inconnue, demande la fourchette du poste d'abord (« Quel est le budget pour ce poste ? »).
**⚠️ Pièges :**
- Donner un chiffre sans connaître le marché (trop bas = plafonné ; trop haut = écarté).
- **Mentir** sur son salaire actuel (vérifiable en fin de process : bulletins, attestation, ou lors d'une référence).
- Se fâcher si l'offre est basse : négocie ou explique ton positionnement.
- Négliger le package : 2 k€ de fixe peuvent valoir moins que 5 jours de télétravail ou un variable atteignable.
- Dire « je m'adapte à ce que vous proposez » : tu perds de la valeur.

### Q19. Comment négocier une offre ?
1. **Remercie et prends le temps** : « Merci, je suis très intéressé ; je reviens vers vous sous 48 h. »
2. **Évalue le package complet**, pas seulement le fixe : fixe, variable (atteignable ?), primes, part variable, avantages, jours de congés, télétravail, formation, évolution, périmètre des missions, astreinte (rémunérée ?), matériel, lieu.
3. **Négocie 1 ou 2 leviers à la fois**, avec un argument **factuel** : « Au vu de [expérience / responsabilités / marché / autre offre], je souhaiterais X. » Ne pas inventer d'offre concurrente (vérifiable).
4. **Reste professionnel** : pas d'ultimatum sauf si tu es prêt à partir ; garde une porte ouverte.
5. **Formalise par écrit** : promesse d'embauche, puis contrat (salaire, fonction, lieu, télétravail, clause de non-concurrence/mobilité, période d'essai, avantages).
6. **Période d'essai** : c'est aussi toi qui évalues l'entreprise.
7. Si l'entreprise refuse le salaire mais propose autre chose (formation, jours de télétravail, revision à 6 mois) : évalue la crédibilité de l'engagement et demande-le par écrit.

**Exemple de mail de négociation :**
> Objet : Offre — [poste]
> Bonjour [Prénom],
> Merci pour votre proposition et pour la qualité des échanges. Le poste et l'équipe m'enthousiasment.
> Après réflexion, je souhaite vous soumettre une demande sur [le fixe / le variable / le télétravail]. Au vu de [mon expérience en X, des responsabilités envisagées, du marché], je me situais autour de [montant]. Seriez-vous en mesure de vous rapprocher de cette fourchette ?
> Je reste bien entendu ouvert à en discuter et disponible pour avancer rapidement.
> Cordialement, [Nom]

### Q20. Questions délicates et comment y répondre
| Question | Réponse recommandée |
|---|---|
| « Pourquoi un trou dans votre CV ? » | Factuel, court, sans gêne : formation, projet perso, événement familial/santé (si tu choisis de le dire), puis « j'ai continué à me former / j'ai construit ce projet ». Rebondis sur ce que tu as fait. |
| « Vous avez peu d'expérience sur X, êtes-vous à l'aise ? » | « Pas encore en production sur X. Ce que je maîtrise, c'est le socle transposable : Y. Je sais monter en compétence vite : pour Spring Boot 4/Jackson 3, j'ai lu les release notes et le code des auto-configurations plutôt que de copier un tutoriel. Voici comment je m'y prendrais dès la première semaine. » |
| « Êtes-vous en processus ailleurs ? » | Honnêteté maîtrisée : « Oui, j'ai un autre échange en cours, sans offre à ce stade. Je vous tiens informé si ma situation évolue. » Ne pas inventer de levier. |
| « Quel est votre salaire actuel ? » | Donne le package réel, ou encadre : « Je suis actuellement à X k€ de fixe + Y % de variable, et je cherche à évoluer vers une fourchette de A–B pour ce poste. » |
| « Avez-vous un projet de départ / enfant / mobilité ? » | Réponds factuellement à ce qui est légal et pertinent pour le poste (disponibilité, lieu) ; tu n'as pas à détailler ta vie privée. |
| « Quels sont vos prétentions pour ne pas être déçu ? » | Fourchette + ouverture : « Si le package est dans la fourchette et les missions correspondent, je serai satisfait. » |
| « Critiquez votre ancien employeur » (test de posture) | Reste factuel sur ce qui manquait, sans attaque personnelle : « Une organisation très verticale qui ralentissait les décisions ; je cherche aujourd'hui plus d'autonomie » (et non « ils étaient nuls »). |
| « Êtes-vous prêt à faire du surmenage / week-end ? » | « Je suis prêt à faire face à un incident réel avec l'équipe, ponctuellement. En revanche, je crois qu'un rythme de crunches permanent est un problème d'organisation et un risque de qualité ; je préfère anticiper les risques et prioriser. » |
| « Avez-vous des références ? » | « Oui, je peux vous proposer [ancien manager / collègue] ; prévenez-moi avant pour que je les informe. » |
| « Pourquoi avez-vous quitté si vite ? » | Explique en une phrase (mésalignement sur le rôle/missions, restructuration), sans dénigrer, puis recentre sur la recherche actuelle. |

---

## 4. Questions au recruteur (à préparer)

### Q21. Quelles questions poser à la fin ?
**Sur le poste et l'équipe**
- « À quoi ressemble une semaine type pour ce poste ? Quel serait mon premier projet à 3 mois / 6 mois ? »
- « Comment l'équipe est-elle structurée ? Combien de développeurs, qui fait la revue de code, à qui je rends compte ? »
- « Quelle est la répartition entre développement de nouvelles fonctionnalités, corrections, dette technique, support/astreinte ? »
- « Quel est le périmètre de responsabilité attendu à ce niveau (junior/confirmé/senior/architecte) ? »

**Sur la technique**
- « Quelle est la stack actuelle et quelles sont les évolutions prévues (Spring Boot, Java, base, cloud) ? »
- « Comment sont gérés les tests ? Quelle est la couverture ? Y a-t-il des tests d'intégration sur vraie base, du CI/CD ? »
- « Comment se passe un déploiement en production ? À quelle fréquence ? Qui peut déployer ? Y a-t-il un rollback ? »
- « Comment sont gérés les incidents et l'astreinte ? »
- « Quelle est la dette technique principale aujourd'hui et comment est-elle traitée ? »
- « Comment sont prises les décisions d'architecture ? Y a-t-il des ADR, des revues d'architecture ? »
- « Comment la sécurité est-elle intégrée au cycle de développement (menaces, SAST/SCA, revue, pentest) ? »

**Sur l'organisation et la culture**
- « Comment fonctionne le télétravail / les présences ? »
- « Comment se passe l'onboarding des nouveaux arrivants ? Y a-t-il un mentor ? »
- « Comment se déroule une revue de code ? Qu'est-ce qui est valorisé ? »
- « Qu'est-ce qui fait que les gens restent dans l'équipe / qu'est-ce qui a fait partir le dernier arrivant ? »
- « Comment l'équipe traite-t-elle les désaccords techniques ? »
- « Quels sont les objectifs dès 6 mois / 12 mois ? »

**Sur le processus et la suite**
- « Quelles sont les prochaines étapes et le calendrier ? »
- « Y a-t-il d'autres personnes à rencontrer ? »
- « Avez-vous des préoccupations sur mon profil que je peux clarifier maintenant ? » ← **question puissante**, permet de traiter une objection.

**⚠️ Pièges :**
- Ne poser aucune question.
- Poser uniquement des questions sur le salaire, les vacances ou les avantages (signal de désintérêt pour le poste).
- Poser des questions dont la réponse est sur le site (« Que fait votre entreprise ? »).
- Poser des questions dont tu ne veux pas la réponse. **Écoute et note** les réponses : elles servent à décider.

**Signaux d'alerte (red flags) à repérer :**
- Aucun test, aucun CI, « on verra plus tard » sur la qualité.
- Déploiement le vendredi soir, pas de procédure d'incident.
- « On est une famille », « il faut être disponible le soir », turnover élevé.
- Réponses évasives sur la reprise après incident ou sur les sauvegardes.
- Recruteur qui ne connaît pas la stack ou parle de « senior » pour un junior.
- Confusion sur la hiérarchie, sur le télétravail, sur la période d'essai.

---

## 5. Communication écrite et suivi

### Q22. Comment rédiger un mail de remerciement / de relance ?
**Après l'entretien (24 h) :**
> Objet : Merci pour l'entretien — [poste]
> Bonjour [Prénom],
> Merci pour le temps accordé aujourd'hui. Les échanges sur [sujet concret : la migration, la sécurisation des API, l'organisation de l'équipe] m'ont conforté dans mon intérêt pour le poste.
> J'ai particulièrement apprécié [détail précis]. Je reste à votre disposition pour la suite du processus et pour toute information complémentaire.
> Cordialement, [Nom, téléphone]

**Relance douce (J+5 à J+7 après le délai annoncé) :**
> Bonjour [Prénom], je me permets de revenir vers vous concernant le poste de [X]. Je suis toujours très intéressé et disponible pour avancer. Avez-vous du recul sur les prochaines étapes ? Merci d'avance.

**Règles :** bref, personnalisé, sans faute, sans relance agressive, une seule relance après le délai convenu.

### Q23. Comment se comporter pendant un test technique / un entretien technique ?
- **Penser tout haut** : le recruteur évalue le raisonnement, pas seulement la réponse finale.
- **Clarifier** l'énoncé, reformuler, poser des questions (volumes, contraintes, sécurité, erreurs).
- **Structurer** : « Je vois trois parties : … je commence par … ».
- **Expliquer les compromis** et les alternatives écartées.
- **Sécurité / qualité par défaut** : validation, autorisation, tests, gestion des erreurs.
- Si tu bloques : dis-le, propose ce que tu ferais, demande un indice — ne reste pas muet.
- Si tu ne connais pas un concept : « Je ne connais pas X en détail ; ce que je sais proche, c'est Y ; je raisonnerais comme suit… »
- **Fais relire** ton code si possible ; vérifie les cas limites (null, vide, doublon, concurrence, permissions).
- **Après** : envoie une version corrigée/commentée si on te l'autorise ; mentionne ce que tu ferais avec plus de temps.

### Q24. Faut-il accepter un QCM ou un test en ligne ?
Oui présenter le test, mais lis les conditions (temps, ressources autorisées, caméra). Prépare l'environnement (IDE, connexion, batterie). Ne triche pas : détectable et disqualifiant. Si le test est trompeur/inadapté, tu peux demander un échange.

---

## 6. Pièges et erreurs éliminatoires (récapitulatif)

| Erreur | Pourquoi c'est éliminatoire | Remède |
|---|---|---|
| Critiquer l'ancien employeur | Signal de conflit futur | Formuler en recherche constructive |
| Mentir sur CV, diplôme, expérience, salaire | Vérifiable ; rupture de confiance | Assume tes lacunes, montre ta démarche |
| Ne pas connaître son propre CV/projet | Manque de crédibilité immédiat | Prépare 2 lignes sur chaque ligne du CV |
| Réponse sans structure ni exemple | Impossible à évaluer | Utilise STAR, 60–90 s max |
| « Je n'ai pas de faiblesse / d'échec » | Absence de lucidité | Une vraie faiblesse + action |
| Parler plus 3 minutes sans s'arrêter | Égocentrisme / stress | Réponds puis « Est-ce que je détaille un point ? » |
| Nier les limites techniques | Manque de recul | « Ça dépend de… ici je choisirais… » |
| Aucune question au recruteur | Désintérêt | 3 questions préparées |
| Salaire sans fourchette ni données | Naïveté ou risque d'exploitation | Fourchette + argument |
| Comportement avec le personnel (secrétaire, RH) | Jugement sur le respect | Sois respectueux et cordial avec tout le monde |
| Arriver en retard / caméra/audio non testés | Fiabilité | Test technique 10 min avant |
| Mauvaise foi face à une critique | Défensif, conflit | Écoute, reformule, remercie |
| Dénigrer une technologie utilisée par l'entreprise | Maladresse | Critiquer avec nuances et alternatives |

---

## 7. Mini-QCM RH (corrigé)

1. **Combien de temps doit durer « Parlez-moi de vous » ?**
   a) 20 s b) 2–3 min c) 10 min d) jusqu'à ce que le recruteur coupe
   → **b**.

2. **Quelle est la meilleure réponse à « Quel est votre défaut ? »**
   a) « Je suis perfectionniste » b) « Je ne vois pas de défaut » c) Un vrai défaut contextuel + action corrective d) « Je suis trop gentil »
   → **c**.

3. **Que ne faut-il jamais faire en parlant de son ancien employeur ?**
   a) Citer une réalisation b) Critiquer le manager ou les collègues c) Expliquer ce que tu cherches aujourd'hui d) Remercier
   → **b**.

4. **Que signifie le R de STAR ?**
   a) Récompense b) Résultat c) Reprise d'activité d) Relation
   → **b**.

5. **Quand aborder le salaire ?**
   a) Dès le premier mot b) Jamais c) Quand le recruteur ouvre le sujet / en fin de process, avec une fourchette préparée d) Par SMS
   → **c**.

6. **Combien de questions poser à la fin ?**
   a) 0 b) 2–3 c) 20 d) Seulement sur les vacances
   → **b**.

7. **Que faire si le recruteur pose une question à laquelle tu ne connais pas la réponse ?**
   a) Inventer b) Dire non et changer de sujet c) Répondre ce que tu sais, expliquer ta démarche, demander si besoin d) Blaguer
   → **c**.

8. **Quelle question permet de désamorcer une objection du recruteur ?**
   a) « Combien je serai payé ? » b) « Avez-vous des préoccupations sur mon profil que je peux clarifier ? » c) « Quand est-ce que je commence ? » d) « Êtes-vous satisfait de votre équipe ? »
   → **b**.

9. **Que faire en cas de trou dans le CV ?**
   a) Mentir sur les dates b) Espérer que personne ne le voie c) Expliquer factuellement et montrer ce qui a été fait pendant (veille, formation, projet) d) Dire que c'était une « pause »
   → **c**.

10. **Quand envoyer un mail de remerciement ?**
    a) Jamais b) Dans les 24 h, court et personnalisé c) Une semaine après d) Avant l'entretien
    → **b**.

---

## 8. Checklist RH personnelle (à préparer avant chaque entretien)

- [ ] Pitch « Parlez-moi de vous » de 2 minutes, chronométré, enregistré et écouté.
- [ ] 6 histoires STAR écrites et relues (réussite, échec, conflit, pression, initiative, apprentissage).
- [ ] 3 questions préparées sur le poste/équipe/stack + 1 question de désamorçage.
- [ ] Fourchette salariale (plancher/cible/haut) + éléments du package + phrase type.
- [ ] Réponses aux questions délicates (trou CV, ancien employeur, compétence manquante).
- [ ] 3 red flags à observer pendant l'entretien.
- [ ] CV relu, projet `demo-rest-api` prêt à être démontré en 2 minutes.
- [ ] Logistics : lien/visio, caméra, micro, cadre, tenue, eau, carnet, 10 min d'avance.
- [ ] Mail de remerciement préparé (modèle dans ce fichier).

> Relis aussi le fichier 13 (`13-revision-express.md`) pour la checklist jour J et le fichier 10 pour les questions projet.
