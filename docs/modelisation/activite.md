# Diagrammes d'activité

> Flots d'action et de décision des principaux traitements : requête HTTP, authentification,
> fichiers, commandes, suppression, administration et démarrage. Chaque diagramme est suivi d'une
> interprétation.
> Dernière mise à jour : 21 décembre 2026.

---

## 1. Index

| # | Activité | Objectif |
|---|---|---|
| A01 | Traitement d'une requête HTTP | Vue globale des filtres, validations et erreurs |
| A02 | Inscription | Créer un compte `LECTEUR` et émettre les jetons |
| A03 | Connexion | Authentifier et émettre les jetons |
| A04 | Rafraîchissement | Rotation et détection de réutilisation |
| A05 | Upload de fichier | Valider, stocker, compenser |
| A06 | Image d'article | Déposer/remplacer l'image et supprimer l'ancienne après commit |
| A07 | Création de commande | Vérifier le stock, historiser les prix, générer la référence |
| A08 | Changement de statut | Appliquer la machine à états et restaurer le stock si annulation |
| A09 | Suppression d'article | Protéger l'historique et supprimer l'image |
| A10 | Suppression d'utilisateur | Appliquer les garde-fous et révoquer les sessions |
| A11 | Démarrage | Flyway, validation Hibernate, seed idempotent |

---

## A01 — Traitement d'une requête HTTP

```mermaid
flowchart TD
    A(["Requête HTTP"]) --> B["RequestIdFilter<br/>X-Request-Id + MDC traceId"]
    B --> C{"Route publique ?"}
    C -- "Oui" --> D["Spring MVC"]
    C -- "Non" --> E["JwtAuthenticationFilter"]
    E --> F{"JWT valide et compte actif ?"}
    F -- "Non" --> G["401 NON_AUTHENTIFIE"]
    F -- "Oui" --> D
    D --> H{"Corps et paramètres valides ?"}
    H -- "Non" --> I["400 VALIDATION_ECHOUEE"]
    H -- "Oui" --> J{"Permission suffisante ?"}
    J -- "Non" --> K["403 ACCES_REFUSE"]
    J -- "Oui" --> L["Service @Transactional"]
    L --> M{"Règle métier respectée ?"}
    M -- "Non" --> N["400 REGLE_METIER_NON_RESPECTEE"]
    M -- "Oui" --> O{"Écriture en base ?"}
    O -- "Oui" --> P["COMMIT"]
    O -- "Non" --> Q["Lecture seule"]
    P --> R["Mapper entité → DTO"]
    Q --> R
    R --> S(["Réponse 2xx + X-Request-Id"])
    G --> T["GlobalExceptionHandler / SecurityErrorWriter<br/>ProblemDetail RFC 9457"]
    I --> T
    K --> T
    N --> T
    T --> U(["Réponse 4xx + X-Request-Id + requestId"])
```

**Interprétation** : l'ordre des barrières est significatif. La traçabilité est posée avant tout ;
l'authentification avant le routage ; la validation avant le service ; la permission avant la
logique métier. Une requête qui échoue à une étape ne consomme pas les suivantes.

---

## A02 — Inscription

```mermaid
flowchart TD
    A(["POST /auth/inscription"]) --> B["Valider InscriptionRequest"]
    B --> C{"Corps valide ?"}
    C -- "Non" --> D["400 VALIDATION_ECHOUEE"]
    C -- "Oui" --> E{"motDePasse = confirmation ?"}
    E -- "Non" --> F["400 REGLE_METIER_NON_RESPECTEE"]
    E -- "Oui" --> G["Normaliser l'email en minuscules"]
    G --> H{"Email déjà utilisé ?"}
    H -- "Oui" --> I["409 RESSOURCE_EN_DOUBLE"]
    H -- "Non" --> J["Charger le rôle LECTEUR"]
    J --> K{"Rôle présent ?"}
    K -- "Non" --> L["400 : seed incomplet"]
    K -- "Oui" --> M["Hacher le mot de passe (BCrypt)"]
    M --> N["INSERT utilisateurs + utilisateur_roles"]
    N --> O["Générer accessToken + refreshToken"]
    O --> P(["201 AuthResponse"])
```

**Interprétation** : le rôle est imposé par le serveur, jamais choisi par le client. L'email est
normalisé avant la vérification d'unicité, ce qui évite les doublons de casse. L'inscription
connecte immédiatement l'utilisateur.

---

## A03 — Connexion

```mermaid
flowchart TD
    A(["POST /auth/connexion"]) --> B["Valider ConnexionRequest"]
    B --> C{"Corps valide ?"}
    C -- "Non" --> D["400 VALIDATION_ECHOUEE"]
    C -- "Oui" --> E["Charger l'utilisateur + rôles + permissions"]
    E --> F{"Utilisateur trouvé ?"}
    F -- "Non" --> G["401 AUTHENTIFICATION_ECHOUEE<br/>message générique"]
    F -- "Oui" --> H{"Mot de passe BCrypt valide ?"}
    H -- "Non" --> G
    H -- "Oui" --> I{"Compte actif ?"}
    I -- "Non" --> G
    I -- "Oui" --> J["Générer le JWT (15 min)"]
    J --> K["Générer le refresh token (7 j)"]
    K --> L["Stocker SHA-256 + expiration"]
    L --> M(["200 AuthResponse"])
```

**Interprétation** : les trois causes d'échec (email inconnu, mauvais mot de passe, compte
désactivé) produisent le même message et le même code. C'est une protection contre l'énumération
des comptes.

---

## A04 — Rafraîchissement et détection de réutilisation

```mermaid
flowchart TD
    A(["POST /auth/rafraichir"]) --> B["Calculer SHA-256 du jeton"]
    B --> C["Rechercher par token_hash"]
    C --> D{"Jeton trouvé ?"}
    D -- "Non" --> E["401 AUTHENTIFICATION_ECHOUEE"]
    D -- "Oui" --> F{"Déjà révoqué ?"}
    F -- "Oui" --> G["Révoquer toutes les sessions de l'utilisateur"]
    G --> H["401 : réutilisation détectée"]
    F -- "Non" --> I{"Expiré ?"}
    I -- "Oui" --> J["Marquer révoqué"]
    J --> E
    I -- "Non" --> K{"Compte actif ?"}
    K -- "Non" --> G
    K -- "Oui" --> L["Révoquer l'ancien jeton"]
    L --> M["Créer un nouveau refresh token"]
    M --> N["Générer un nouveau JWT"]
    N --> O(["200 AuthResponse (rotation)"])
```

**Interprétation** : la rotation est systématique. La détection de réutilisation est volontairement
agressive : un jeton déjà consommé révoque toutes les sessions, car il peut avoir été volé. La
transaction est configurée pour valider la révocation même si le 401 est levé.

---

## A05 — Upload de fichier

```mermaid
flowchart TD
    A(["POST /fichiers (multipart)"]) --> B{"Partie fichier présente ?"}
    B -- "Non" --> C["400 PARTIE_MANQUANTE"]
    B -- "Oui" --> D{"Fichier vide ?"}
    D -- "Oui" --> E["400 REGLE_METIER_NON_RESPECTEE"]
    D -- "Non" --> F{"Taille > 5 Mo ?"}
    F -- "Oui (conteneur)" --> G["413 FICHIER_TROP_VOLUMINEUX"]
    F -- "Oui (service)" --> E
    F -- "Non" --> H["Lire les octets"]
    H --> I["Détecter le type réel (magic bytes)"]
    I --> J{"Type reconnu et autorisé ?"}
    J -- "Non" --> E
    J -- "Oui" --> K["Nettoyer le nom d'origine"]
    K --> L["Nom physique = UUID + extension détectée"]
    L --> M["Écrire sur le disque"]
    M --> N{"Écriture réussie ?"}
    N -- "Non" --> O["500 ERREUR_STOCKAGE"]
    N -- "Oui" --> P["Calculer SHA-256 + auteur"]
    P --> Q["INSERT fichiers"]
    Q --> R{"Insertion réussie ?"}
    R -- "Non" --> S["Supprimer le fichier physique (compensation)"]
    S --> T["500 / 409 selon la cause"]
    R -- "Oui" --> U(["201 + Location + FichierResponse"])
```

**Interprétation** : le fichier est écrit avant l'insertion en base, puis compensé si la base
échoue. L'inverse laisserait une ligne sans contenu. Le type déclaré n'est jamais utilisé pour la
décision.

---

## A06 — Image principale d'un article

```mermaid
flowchart TD
    A(["POST /articles/{id}/image"]) --> B["Charger l'article avec son image"]
    B --> C{"Article existant ?"}
    C -- "Non" --> D["404 RESSOURCE_INTROUVABLE"]
    C -- "Oui" --> E["Valider et stocker le fichier (A05)"]
    E --> F{"Fichier valide ?"}
    F -- "Non" --> G["400 / 413 / 500"]
    F -- "Oui" --> H["Associer la nouvelle image à l'article"]
    H --> I["saveAndFlush(article)"]
    I --> J{"Ancienne image présente ?"}
    J -- "Non" --> K(["200 ArticleResponse"])
    J -- "Oui" --> L["Planifier la suppression après commit"]
    L --> K
    K --> M["COMMIT puis suppression physique de l'ancienne image"]
```

**Interprétation** : l'article ne pointe jamais vers une image dont les métadonnées ne sont pas
validées. L'ancienne image reste sur le disque jusqu'au commit, ce qui permet un rollback sans
perte.

---

## A07 — Création de commande

```mermaid
flowchart TD
    A(["POST /commandes"]) --> B["Valider CommandeRequest"]
    B --> C{"Corps valide ?"}
    C -- "Non" --> D["400 VALIDATION_ECHOUEE"]
    C -- "Oui" --> E["Charger le client"]
    E --> F{"Client existant ?"}
    F -- "Non" --> G["404 RESSOURCE_INTROUVABLE"]
    F -- "Oui" --> H["Pour chaque ligne"]
    H --> I{"Article existant ?"}
    I -- "Non" --> G
    I -- "Oui" --> J{"Article déjà présent dans la commande ?"}
    J -- "Oui" --> K["400 : regrouper les quantités"]
    J -- "Non" --> L{"Quantité ≥ 1 ?"}
    L -- "Non" --> D
    L -- "Oui" --> M{"Stock suffisant ?"}
    M -- "Non" --> N["400 : quantité demandée / disponible"]
    M -- "Oui" --> O["Décrémenter le stock"]
    O --> P["Copier le prix unitaire courant"]
    P --> Q{"Autres lignes ?"}
    Q -- "Oui" --> H
    Q -- "Non" --> R["Calculer le montant total"]
    R --> S["INSERT commandes + ligne_commandes"]
    S --> T["Générer la référence CMD-AAAA-NNNNNN"]
    T --> U(["201 + Location"])
    D --> V["ROLLBACK : aucun stock modifié"]
    G --> V
    K --> V
    N --> V
```

**Interprétation** : toutes les vérifications de stock sont faites avant l'insertion, dans la même
transaction. Si une ligne échoue, le rollback annule les décréments déjà effectués. La référence
est générée après le premier `flush`, à partir de l'id.

---

## A08 — Changement de statut d'une commande

```mermaid
flowchart TD
    A(["PATCH /commandes/{id}/statut"]) --> B["Charger la commande avec ses lignes"]
    B --> C{"Commande existante ?"}
    C -- "Non" --> D["404 RESSOURCE_INTROUVABLE"]
    C -- "Oui" --> E{"Statut identique ?"}
    E -- "Oui" --> F["400 : déjà au statut"]
    E -- "Non" --> G{"Transition autorisée ?"}
    G -- "Non" --> H["400 REGLE_METIER_NON_RESPECTEE"]
    G -- "Oui" --> I{"Nouveau statut = ANNULEE ?"}
    I -- "Non" --> J["Mettre à jour le statut"]
    I -- "Oui" --> K["Restaurer le stock de chaque ligne"]
    K --> J
    J --> L["saveAndFlush"]
    L --> M(["200 CommandeResponse"])
```

**Interprétation** : la machine à états est vérifiée avant toute écriture. L'annulation est la
seule transition qui touche au stock. Les statuts `LIVREE` et `ANNULEE` sont terminaux.

---

## A09 — Suppression d'article

```mermaid
flowchart TD
    A(["DELETE /articles/{id}"]) --> B["Charger l'article avec son image"]
    B --> C{"Article existant ?"}
    C -- "Non" --> D["404 RESSOURCE_INTROUVABLE"]
    C -- "Oui" --> E{"Utilisé dans une commande ?"}
    E -- "Oui" --> F["400 : article commandé indélébile"]
    E -- "Non" --> G{"Image présente ?"}
    G -- "Non" --> H["Supprimer l'article"]
    G -- "Oui" --> I["Détacher l'image"]
    I --> J["Planifier la suppression de l'image après commit"]
    J --> H
    H --> K["COMMIT"]
    K --> L["Suppression physique de l'image"]
    L --> M(["204"])
```

**Interprétation** : l'historique des commandes est prioritaire sur la suppression du catalogue.
L'image suit l'article, mais seulement après le commit, pour rester cohérent en cas d'échec.

---

## A10 — Suppression d'utilisateur

```mermaid
flowchart TD
    A(["DELETE /utilisateurs/{id}"]) --> B["Charger la cible avec ses droits"]
    B --> C{"Utilisateur existant ?"}
    C -- "Non" --> D["404 RESSOURCE_INTROUVABLE"]
    C -- "Oui" --> E{"Cible = utilisateur courant ?"}
    E -- "Oui" --> F["400 : auto-suppression interdite"]
    E -- "Non" --> G{"Cible = dernier admin actif ?"}
    G -- "Oui" --> H["400 : dernier administrateur protégé"]
    G -- "Non" --> I["Révoquer tous les refresh tokens"]
    I --> J["Supprimer l'utilisateur"]
    J --> K["Cascade : suppression des refresh_tokens"]
    K --> L(["204"])
```

**Interprétation** : les garde-fous sont vérifiés avant la révocation et la suppression. La
suppression est définitive ; une seconde requête renvoie 404. Les jetons sont supprimés par la
contrainte `ON DELETE CASCADE`.

---

## A11 — Démarrage de l'application

```mermaid
flowchart TD
    A(["mvnw spring-boot:run"]) --> B["Charger la configuration<br/>.env + profils"]
    B --> C{"Propriétés obligatoires présentes ?"}
    C -- "Non" --> D["Arrêt immédiat (fail fast)"]
    C -- "Oui" --> E["Flyway : lire flyway_schema_history"]
    E --> F{"Base déjà migrée ?"}
    F -- "Non" --> G["Appliquer V1__schema_initial.sql"]
    F -- "Oui" --> H["Valider les checksums"]
    G --> I["Hibernate : ddl-auto=validate"]
    H --> I
    I --> J{"Schéma conforme ?"}
    J -- "Non" --> K["Arrêt : SchemaManagementException"]
    J -- "Oui" --> L{"app.seed.enabled ?"}
    L -- "Non" --> M(["Application prête"])
    L -- "Oui" --> N["Créer les permissions manquantes"]
    N --> O["Créer les rôles et rattacher les permissions"]
    O --> P["Créer les comptes de démonstration"]
    P --> Q["Enrichir/créer les articles et clients"]
    Q --> R{"Table commandes vide ?"}
    R -- "Oui" --> S["Créer les 3 commandes via CommandeService"]
    R -- "Non" --> T["Ne rien recréer"]
    S --> M
    T --> M
```

**Interprétation** : le démarrage est un enchaînement de barrières. Une propriété manquante, une
migration incohérente ou un schéma différent arrêtent l'application : c'est préférable à un
fonctionnement dégradé. Le seed ne s'exécute qu'en dev/test et ne duplique jamais rien.

---

## 12. Lecture transverse

| Activité | Barrières principales | Effet de bord |
|---|---|---|
| A01 | Auth → validation → permission → métier | Transaction, réponse JSON |
| A02/A03 | Validation → unicité → BCrypt | Création de jetons |
| A04 | Hash → révocation → expiration → compte | Rotation, révocation globale |
| A05/A06 | Taille → magic bytes → disque → base | Fichier, compensation, afterCommit |
| A07 | Client → articles → stock → doublons | Stock, prix, référence |
| A08 | Statut → transition → annulation | Stock restauré |
| A09 | Commandes → image | Suppression différée |
| A10 | Soi-même → dernier admin → sessions | Cascade |
| A11 | Config → Flyway → validate → seed | Schéma, données de démo |

Les diagrammes d'activité complètent les séquences : les séquences montrent **qui** appelle **quoi**,
les activités montrent **quand** une décision est prise et **ce qui** se passe en cas d'échec.
