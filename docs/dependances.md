# Dépendances et versions

> Inventaire commenté des dépendances Maven : rôle, version, origine de la version (BOM Spring
> Boot ou propriété explicite), dépendances transitives notables et justifications.
> Dernière mise à jour : 20 décembre 2026.

---

## 1. Principe : le BOM Spring Boot d'abord

Le `pom.xml` hérite de `spring-boot-starter-parent:4.2.0`. Ce parent fournit :

- un **BOM** (`spring-boot-dependencies`) qui fixe des versions cohérentes et testées ensemble ;
- la configuration des plugins (`spring-boot-maven-plugin`, `maven-compiler-plugin`, sûrefire) ;
- les propriétés par défaut (`java.version`, encodage UTF-8, etc.).

Conséquence : **aucune version n'est écrite** pour les dépendances gérées par le BOM. Seules deux
bibliothèques hors BOM sont versionnées explicitement :

| Propriété | Valeur | Raison |
|---|---|---|
| `java.version` | `25` | Langage cible (runtime validé : JDK 26.0.1) |
| `jjwt.version` | `0.13.0` | JJWT n'est pas dans le BOM Spring Boot |
| `springdoc.version` | `3.2.1` | Springdoc n'est pas dans le BOM ; version alignée sur Spring Boot 4.2 |

---

## 2. Dépendances de compilation

### 2.1 Web / API REST

| Dépendance | Version | Rôle | Transitives notables |
|---|---|---|---|
| `spring-boot-starter-webmvc` | 4.2.0 (BOM) | Spring MVC, Tomcat embarqué, Jackson | `spring-webmvc`, `tomcat-embed-core`, `jackson-databind` 3.1.8 |
| `spring-boot-starter-validation` | 4.2.0 (BOM) | Jakarta Bean Validation sur les DTO | `hibernate-validator` 9.1.6, `jakarta.validation-api` |

> Spring Boot 4 a modularisé les starters : `spring-boot-starter-web` est remplacé ici par
> `spring-boot-starter-webmvc`, ce qui évite de tirer des dépendances réactives ou GraphQL inutiles.

### 2.2 Persistance

| Dépendance | Version | Rôle | Transitives notables |
|---|---|---|---|
| `spring-boot-starter-data-jpa` | 4.2.0 (BOM) | Spring Data JPA, Hibernate, HikariCP | `hibernate-core` 7.4.15, `spring-data-jpa`, `HikariCP` |
| `postgresql` | gérée par le BOM (runtime) | Pilote JDBC PostgreSQL | `org.postgresql:postgresql` |
| `spring-boot-starter-flyway` | 4.2.0 (BOM) | Migrations SQL versionnées | `flyway-core` |
| `flyway-database-postgresql` | gérée par le BOM | Support PostgreSQL de Flyway | — |

Points d'attention :

- Le pilote PostgreSQL est en scope `runtime` : il n'est pas nécessaire à la compilation, seulement
  au démarrage.
- `flyway-database-postgresql` est indispensable depuis Flyway 10 : sans ce module, Flyway ne
  reconnaît pas PostgreSQL.
- Hibernate est en `ddl-auto=validate` : il ne crée ni ne modifie jamais le schéma.

### 2.3 Sécurité

| Dépendance | Version | Rôle | Transitives notables |
|---|---|---|---|
| `spring-boot-starter-security` | 4.2.0 (BOM) | Filtres, authentification, autorisations, BCrypt | `spring-security-web`, `spring-security-config`, `spring-security-core` 7.2.0 |
| `jjwt-api` | 0.13.0 | API de création/vérification JWT | — |
| `jjwt-impl` | 0.13.0 (runtime) | Implémentation JJWT | — |
| `jjwt-jackson` | 0.13.0 (runtime) | Sérialisation JSON des claims par JJWT | Jackson |

`jjwt-api` est en compilation (les types `Jwts`, `Claims`, `SecretKey` sont utilisés dans
`JwtService`) ; `jjwt-impl` et `jjwt-jackson` sont en `runtime`, conformément à la documentation
JJWT (séparation API / implémentation).

### 2.4 Observabilité et documentation

| Dépendance | Version | Rôle | Transitives notables |
|---|---|---|---|
| `spring-boot-starter-actuator` | 4.2.0 (BOM) | `/actuator/health`, `/actuator/info` | `micrometer-core` |
| `springdoc-openapi-starter-webmvc-ui` | 3.2.1 | Contrat OpenAPI 3 + Swagger UI | `swagger-core`, `swagger-ui` |

Springdoc est désactivé en production via `springdoc.api-docs.enabled=false` et
`springdoc.swagger-ui.enabled=false` (profil `prod`).

### 2.5 Outillage

| Dépendance | Version | Rôle | Remarque |
|---|---|---|---|
| `lombok` | BOM (optional) | `@Getter`, `@Setter`, `@RequiredArgsConstructor`, `@Slf4j` | Processeur d'annotations déclaré pour `compile` **et** `test-compile` |

Lombok est `optional=true` : il n'est pas propagé aux consommateurs du JAR. Le plugin
`maven-compiler-plugin` déclare explicitement `annotationProcessorPaths` pour les deux exécutions,
ce qui évite les erreurs « cannot find symbol » dans les tests.

---

## 3. Dépendances de test

Spring Boot 4 propose des starters de test **modulaires** :

| Dépendance | Version | Rôle |
|---|---|---|
| `spring-boot-starter-webmvc-test` | 4.2.0 (BOM) | `MockMvc`, `@AutoConfigureMockMvc`, JSONPath, JUnit 5 |
| `spring-boot-starter-data-jpa-test` | 4.2.0 (BOM) | Support JPA pour les tests, transactions |
| `spring-boot-starter-security-test` | 4.2.0 (BOM) | Utilitaires de test Spring Security |

Transitives notables : JUnit Jupiter 5, AssertJ, Hamcrest, Mockito, `spring-test`, `json-path`.
Aucune dépendance de test n'est nécessaire pour H2 (le projet utilise PostgreSQL réel).

---

## 4. Matrice des versions effectives

| Composant | Version | Source |
|---|---|---|
| Java (cible) | 25 | `java.version` |
| JDK d'exécution validé | 26.0.1 | Environnement |
| Spring Boot | 4.2.0 | Parent |
| Spring Framework | 7.1.0 | BOM |
| Spring Security | 7.2.0 | BOM |
| Spring Data JPA | 4.x (BOM) | BOM |
| Hibernate ORM | 7.4.15.Final | BOM |
| Jackson | 3.1.8 (`tools.jackson`) | BOM |
| PostgreSQL (serveur) | 17 | Infrastructure |
| Pilote PostgreSQL | version BOM | BOM |
| Flyway | version BOM | BOM |
| JJWT | 0.13.0 | Propriété explicite |
| Springdoc OpenAPI | 3.2.1 | Propriété explicite |
| Maven Wrapper | 3.10.3 | `.mvn/wrapper` |
| Lombok | version BOM | BOM |
| Hibernate Validator | 9.1.6.Final | Transitif |
| JUnit Jupiter | 5.x | Transitif test |

Pour obtenir le tableau exact à un instant donné :

```powershell
.\mvnw.cmd dependency:tree
.\mvnw.cmd dependency:tree -Dscope=test
.\mvnw.cmd help:effective-pom
```

---

## 5. Justifications et alternatives écartées

| Choix | Alternative écartée | Raison |
|---|---|---|
| `spring-boot-starter-webmvc` | `spring-boot-starter-web` (ancien nom) | Starter officiel Spring Boot 4, dépendances plus ciblées |
| PostgreSQL réel en test | H2 en mémoire | Types, contraintes, index, `Specification` et Flyway identiques à la production |
| Flyway | `ddl-auto=update` | Schéma versionné, revue possible, reproductible |
| JJWT | Nimbus JOSE + JWT | API simple, large adoption, HS512 direct |
| Springdoc | Écriture manuelle du contrat OpenAPI | Contrat généré depuis le code, Swagger UI immédiat |
| Mappers manuels | MapStruct | Conversion explicite, lisible, sans magie de génération |
| `record` DTO | Classes Lombok | Immuabilité, concision, pas de setters accidentels |
| BCrypt | Argon2 / PBKDF2 | Standard Spring Security, coût configurable, éprouvé |
| Logs SLF4J + MDC | Logback JSON | Suffisant pour le périmètre, motif lisible avec `traceId` |
| Stockage disque | BLOB PostgreSQL | Base légère, streaming, sauvegarde séparée |

---

## 6. Mettre à jour une dépendance

1. **Dépendance gérée par le BOM** : changer uniquement la version du parent
   (`spring-boot-starter-parent`). Ne jamais surcharger une version gérée sans raison.
2. **Dépendance hors BOM** (`jjwt`, `springdoc`) : modifier la propriété dédiée, puis vérifier la
   compatibilité avec Spring Boot 4 / Jackson 3.
3. Lire les notes de version (surtout Jackson 3, Spring Security 7, Hibernate 7).
4. Exécuter `.\mvnw.cmd clean test` et le smoke test.
5. Vérifier `dependency:tree` (pas de doublon de versions, pas de conflit Jackson 2/3).
6. Mettre à jour ce document, le `README.md` et le `CHANGELOG`.

### Piège Jackson 2 / Jackson 3

Spring Boot 4 utilise **Jackson 3** (`tools.jackson.databind`). Une bibliothèque qui tire Jackson 2
(`com.fasterxml.jackson`) peut fonctionner, mais crée deux modèles d'objets distincts. Vérifier
après chaque ajout :

```powershell
.\mvnw.cmd dependency:tree | Select-String "jackson"
```

Les imports du projet doivent rester en `tools.jackson.*`. Springdoc 3.2.1 et JJWT 0.13.0 sont
compatibles avec ce socle.

---

## 7. Sécurité de la chaîne de dépendances

- Aucune dépendance `SNAPSHOT` hors le projet lui-même.
- Le projet n'est pas (encore) branché sur un outil d'analyse de vulnérabilités. Piste :
  `org.owasp:dependency-check-maven` ou `mvn versions:display-dependency-updates`.
- Les versions sont figées par le BOM ; les mises à jour se font par montée de version du parent,
  ce qui limite les incompatibilités.
- Les secrets ne sont **jamais** des dépendances ni des ressources versionnées : ils viennent de
  `.env` ou de l'environnement.
