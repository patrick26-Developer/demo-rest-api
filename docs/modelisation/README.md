# Modélisation UML et conception de `demo-rest-api`

> Dossier de modélisation complet du projet : diagrammes de classes, cas d'utilisation, séquences de
> tous les scénarios, activités, machines à états, interactions et fréquences, résultats et
> interprétations. Chaque diagramme existe en **Mermaid** (lisible dans GitHub, VS Code, IntelliJ
> avec plugin, ou tout éditeur Markdown compatible) et le classeur
> [`demo-rest-api-uml.drawio`](demo-rest-api-uml.drawio) regroupe les visuels ouvrables dans
> **draw.io / diagrams.net** (web ou bureau).
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Sommaire

| # | Document | Contenu | Diagrammes |
|---|---|---|---|
| 1 | [`diagramme-classes.md`](diagramme-classes.md) | Entités, enums, relations, invariants, classes de sécurité, architecture en couches | 3 diagrammes de classes + tables |
| 2 | [`cas-utilisation.md`](cas-utilisation.md) | Acteurs, cas d'utilisation, relations `include`/`extend`, catalogues et scénarios nominaux | 1 diagramme global + 4 focus + 45 cas |
| 3 | [`sequences.md`](sequences.md) | Tous les scénarios d'interaction HTTP et internes, étape par étape | 26 diagrammes de séquence |
| 4 | [`activite.md`](activite.md) | Flots de décision et d'action (requête, upload, commande, suppression, démarrage…) | 11 diagrammes d'activité |
| 5 | [`etats-transitions.md`](etats-transitions.md) | Machines à états : commande, refresh token, compte, JWT, fichier, article | 6 diagrammes d'états |
| 6 | [`interactions-et-frequences.md`](interactions-et-frequences.md) | Toutes les interactions possibles, matrice rôles × endpoints, fréquences observées et attendues | Matrices + graphiques de fréquence |
| 7 | [`resultats-et-interpretations.md`](resultats-et-interpretations.md) | Résultats des tests, du smoke test, de la migration, interprétations, limites, traçabilité | Tableaux + interprétations |
| 8 | [`demo-rest-api-uml.drawio`](demo-rest-api-uml.drawio) | Classeur visuel multi-pages pour draw.io / diagrams.net | 12 pages |

---

## 2. Conventions de lecture

### 2.1 Sources de vérité

La modélisation n'est pas une vue de l'esprit : elle est **dérivée du code et vérifiée par les
tests**.

| Élément modélisé | Source de vérité |
|---|---|
| Entités, attributs, relations | `src/main/java/com/degrace/demo_rest_api/entities/` et `V1__schema_initial.sql` |
| Règles métier | `service/` et `specification/` |
| Sécurité, rôles, permissions | `security/` et `config/SecurityConfig.java` |
| Endpoints et DTO | `controller/`, `dto/` |
| Scénarios et résultats | `src/test/java/` (68 tests) et smoke test hors dépôt (181 vérifications) |
| Fréquences observées | Décompte des appels `mockMvc.perform` dans les tests et des vérifications du smoke test |

### 2.2 Notations UML utilisées

| Notation | Signification |
|---|---|
| `<<abstract>>`, `<<enumeration>>`, `<<record>>` | Stéréotypes |
| `A <\|-- B` | Héritage / généralisation (B hérite de A) |
| `A --> B` | Association navigable |
| `A *-- B` | Composition (B appartient à A, suppression en cascade) |
| `A o-- B` | Agrégation (non utilisé ici : les relations sont portées par des FK) |
| `"1"`, `"0..1"`, `"0..*"`, `"1..*"` | Multiplicités |
| `..>` | Dépendance / utilisation |
| `include` / `extend` | Relations entre cas d'utilisation |
| `[*]` | État initial ou final d'une machine à états |

### 2.3 Couleurs et formes du classeur draw.io

| Forme | Usage |
|---|---|
| Rectangle bleu clair | Entité, classe, composant |
| Rectangle violet clair | Enumération, DTO, valeur |
| Rectangle orange clair | Acteur ou service externe |
| Losange | Décision (activité) |
| Cylindre | Base de données PostgreSQL |
| Boîte à coins arrondis | Cas d'utilisation, état |
| Flèche pleine | Appel / transition |
| Flèche pointillée | Réponse / retour / dépendance |

---

## 3. Ouvrir et modifier les diagrammes

### 3.1 Mermaid (Markdown)

- **GitHub / GitLab** : rendu automatique des blocs ```` ```mermaid ````.
- **VS Code** : extension *Markdown Preview Mermaid Support*.
- **IntelliJ IDEA** : plugin *Mermaid* (ou aperçu Markdown intégré récent).
- **Export PNG/SVG** : [mermaid.live](https://mermaid.live) (coller le bloc).

### 3.2 Classeur draw.io

1. Ouvrir [app.diagrams.net](https://app.diagrams.net) ou l'application **draw.io Desktop**.
2. *Fichier → Ouvrir depuis → Appareil* (ou glisser-déposer) puis choisir
   `docs/modelisation/demo-rest-api-uml.drawio`.
3. Le classeur contient **12 pages** (onglets en bas) :
   - `01 - Classes domaine`
   - `02 - Classes sécurité`
   - `03 - Architecture en couches`
   - `04 - Cas d'utilisation`
   - `05 - Séquence connexion`
   - `06 - Séquence commande`
   - `07 - Séquence upload`
   - `08 - Séquence erreurs`
   - `09 - Activité requête`
   - `10 - États commande et jetons`
   - `11 - Matrice rôles et endpoints`
   - `12 - Fréquences et résultats`
4. Pour éditer : double-cliquer sur une forme, déplacer les boîtes, les flèches suivent
   automatiquement.
5. Le fichier est du **XML texte** : il se relit, se compare et se modifie aussi dans un éditeur
   de texte ou par un script.

### 3.3 Quel document lire selon le besoin

| Besoin | Document à ouvrir |
|---|---|
| Comprendre le modèle de données | `diagramme-classes.md`, puis `sql.md` |
| Comprendre qui peut faire quoi | `cas-utilisation.md`, puis `interactions-et-frequences.md` |
| Comprendre un scénario précis | `sequences.md` (scénario) + `activite.md` (flot) + `etats-transitions.md` (si cycle de vie) |
| Vérifier la couverture et les preuves | `resultats-et-interpretations.md` |
| Réviser visuellement | `demo-rest-api-uml.drawio` |

---

## 4. Synthèse du système modélisé

| Vue | Résumé |
|---|---|
| **Domaine** | 5 entités métier (`Article`, `Client`, `Commande`, `LigneCommande`, `Fichier`) + 2 enums, 1 fichier image par article au plus, 1..* lignes par commande |
| **Sécurité** | 4 entités (`Utilisateur`, `Role`, `Permission`, `RefreshToken`) + 2 enums, 19 permissions, 3 rôles, 2 relations many-to-many |
| **Transverse** | `BaseEntity` (audit + `@Version`), `PageResponse`, `ProblemDetail` |
| **Acteurs** | Visiteur, Lecteur, Gestionnaire, Administrateur |
| **Endpoints** | 41 applicatifs + 4 d'infrastructure |
| **Scénarios** | 26 séquences, 11 activités, 6 machines à états |
| **Preuves** | 68 tests verts, 181 vérifications smoke, migration et seed validés |

---

## 5. Importance de la « fréquence »

Le terme « fréquence » recouvre ici trois réalités complémentaires, traitées dans
[`interactions-et-frequences.md`](interactions-et-frequences.md) :

1. **Fréquence d'appel des interactions** : quels endpoints et quels composants sont sollicités, et
   à quel rythme (par requête, par écriture, par connexion, au démarrage).
2. **Fréquence observée dans les preuves** : nombre d'interactions exercées par les tests et le
   smoke test, par domaine, pour vérifier que la couverture suit l'usage réel.
3. **Fréquence attendue en production** : hypothèses de lecture/écriture, endpoints chauds,
   candidats au cache ou à la pagination par curseur.

Les graphiques de fréquence sont fournis en Mermaid (`xychart-beta`, `pie`) dans le document
Markdown et en tableau dans la page 12 du classeur draw.io (draw.io ne rend pas nativement les
graphiques Mermaid).
