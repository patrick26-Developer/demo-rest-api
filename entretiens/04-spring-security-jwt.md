# 04 — Spring Security, authentification, JWT & sécurité

> Sujet très demandé et souvent éliminatoire. Ne pas se limiter aux définitions : savoir expliquer **la chaîne de filtres**, **les compromis JWT**, **les attaques** et **la sécurité microservices**.

---

## 1. Fondamentaux Spring Security

### Q1. Authentification vs autorisation ?
- **Authentification** : qui es-tu ? Vérifier l'identité (mot de passe, clé, token, certificat) → 401 si échec.
- **Autorisation** : que peux-tu faire ? Vérifier les droits (rôles, permissions, propriétaire d'une ressource) → 403 si refusé.
- **Identification** : l'utilisateur annoncé (login, subject du JWT).
- **Accounting/audit** : tracer qui a fait quoi.

### Q2. Explique la chaîne de filtres Spring Security.
Spring Security s'insère comme une **`FilterChainProxy`** (`DelegatingFilterProxy` enregistré par Boot sous le nom `springSecurityFilterChain`) qui délègue à une ou plusieurs `SecurityFilterChain` selon l'URL. Ordre typique (extrait) :
1. `SecurityContextHolderFilter` (charge/stocke le contexte de sécurité, par défaut `RequestAttributeSecurityContextRepository` ou session)
2. `CorsFilter` (si CORS configuré)
3. `CsrfFilter` (si activé)
4. `LogoutFilter` / `UsernamePasswordAuthenticationFilter` (form login)
5. `BasicAuthenticationFilter` (httpBasic)
6. `BearerTokenAuthenticationFilter` (OAuth2 resource server JWT) ou ton **`JwtAuthenticationFilter`** custom placé avant `UsernamePasswordAuthenticationFilter`
7. `RequestCacheAwareFilter`, `SecurityContextHolderAwareRequestFilter`, `AnonymousAuthenticationFilter`
8. `ExceptionTranslationFilter` (convertit `AuthenticationException` → `AuthenticationEntryPoint` 401, `AccessDeniedException` → `AccessDeniedHandler` 403)
9. `AuthorizationFilter` (règles d'URL `authorizeHttpRequests`, en dernier).

Configuration moderne (Security 6/7) : bean `SecurityFilterChain` avec DSL lambda :
```java
@Bean
SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http
        .cors(Customizer.withDefaults())
        .csrf(AbstractHttpConfigurer::disable) // API stateless sans cookie de session
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/", "/actuator/health", "/api/v1/auth/inscription",
                             "/api/v1/auth/connexion", "/api/v1/auth/rafraichir").permitAll()
            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
            .anyRequest().authenticated())
        .exceptionHandling(e -> e
            .authenticationEntryPoint(restAuthenticationEntryPoint)
            .accessDeniedHandler(restAccessDeniedHandler))
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
}
```
⚠️ `WebSecurityConfigurerAdapter` n'existe plus (supprimé en Security 6) ; `antMatchers` → `requestMatchers` ; `authorizeRequests` → `authorizeHttpRequests` ; `and()` remplacé par le DSL lambda.

### Q3. `AuthenticationManager`, `ProviderManager`, `DaoAuthenticationProvider`, `UserDetailsService`, `PasswordEncoder` : comment s'articulent-ils ?
- **`Authentication`** (`UsernamePasswordAuthenticationToken`) porte principal, credentials et authorities.
- **`AuthenticationManager`** : point d'entrée (`authenticate(authentication)`). Implémentation courante : **`ProviderManager`**, qui délègue à une liste d'`AuthenticationProvider`.
- **`DaoAuthenticationProvider`** : récupère l'utilisateur via `UserDetailsService.loadUserByUsername`, vérifie le mot de passe via `PasswordEncoder.matches`, vérifie les drapeaux (`isEnabled`, `isAccountNonLocked`, etc.) et construit l'`Authentication` authentifiée.
- **`UserDetailsService`** : charge l'utilisateur (`UserDetails`) par nom (dans ton projet : `CustomUserDetailsService` → `UtilisateurRepository.findByEmailAvecDroits` avec `@EntityGraph` rôles + permissions).
- **`PasswordEncoder`** : `BCryptPasswordEncoder` par défaut (`DelegatingPasswordEncoder` avec préfixe `{bcrypt}` pour supporter plusieurs algorithmes). `matches(raw, encoded)` compare le hash ; jamais de déchiffrement.
- **Ton projet** : le login appelle `AuthenticationManager.authenticate(...)` (via `DaoAuthenticationProvider` + BCrypt), puis génère l'access token JWT et le refresh token opaque. Pour les requêtes API, `JwtAuthenticationFilter` ne repasse pas par `AuthenticationManager` : il valide le JWT et recharge l'utilisateur pour peupler le `SecurityContext`.

### Q4. `UserDetails`, `GrantedAuthority`, `SecurityContextHolder` : que faut-il savoir ?
- `UserDetails` : `getUsername()`, `getPassword()`, `getAuthorities()`, `isEnabled()`, `isAccountNonExpired()`, `isAccountNonLocked()`, `isCredentialsNonExpired()`. Ton `UserPrincipal` (record) expose `ROLE_<NOM>` + codes de permission (`ARTICLE_READ`...), et `isEnabled() = actif`.
- **`hasRole('ADMIN')`** attend l'autorité `ROLE_ADMIN` (préfixe ajouté automatiquement) ; **`hasAuthority('ARTICLE_READ')`** attend le code exact. Piège classique : stocker `ADMIN` au lieu de `ROLE_ADMIN` et utiliser `hasRole` → 403.
- `SecurityContextHolder` : stocke le `SecurityContext` courant, par défaut en `ThreadLocal` (`MODE_THREADLOCAL`). Pour les traitements async, propager explicitement (`DelegatingSecurityContextExecutor`, `MODE_INHERITABLETHREADLOCAL` avec précautions) ou recharger dans le thread ; sinon le contexte est perdu ou fuit entre tâches d'un pool.
- `@AuthenticationPrincipal` pour injecter le principal dans un contrôleur.
- **Anonyme** : `AnonymousAuthenticationFilter` met un `AnonymousAuthenticationToken` si non authentifié ; les règles `authenticated()` ne le considèrent pas authentifié (mais `permitAll`/`anonymous()` oui). Attention aux règles `permitAll` sur des endpoints qui supposent un utilisateur.

### Q5. Méthodes d'authentification : sessions vs JWT vs OAuth2 vs Basic vs mTLS.
| Méthode | Fonctionnement | Avantages | Inconvénients |
|---|---|---|---|
| **Session (cookie)** | Serveur stocke la session (mémoire/Redis) ; cookie `JSESSIONID` | Révocation immédiate, cookie `HttpOnly` | État serveur, scaling (session partagée/sticky), CSRF à gérer, CORS/cookies |
| **JWT (Bearer)** | Jeton signé auto-porteur envoyé en header `Authorization` | Stateless, scalable, standard, APIs/mobile | Révocation difficile (expiration courte + refresh), taille, stockage client, révocation/rotation de clé |
| **Opaque token** | Jeton aléatoire vérifié en base/introspection | Révocable, simple | Nécessite stockage/validation en ligne |
| **HTTP Basic** | `Authorization: Basic base64(user:pass)` | Simple, test | Mot de passe envoyé à chaque requête (HTTPS obligatoire), pas adapté aux APIs modernes |
| **OAuth2 / OIDC** | Délégation d'autorisation (Authorization Code + PKCE, Client Credentials), ID token OIDC | Délégation, SSO, tiers, scopes | Complexité, configuration, flux à connaître |
| **mTLS** | Certificats clients X.509 | Très fort (service-to-service, zero trust) | PKI à gérer, complexité |
| **API Key** | Clé partagée | Simple pour partenaires | Pas d'identité utilisateur, rotation/stockage, à réserver aux intégrations machine |

### Q6. Comment fonctionne le JWT ? Structure, signature, claims.
- **Structure** : `header.payload.signature` encodés en **Base64URL** (pas chiffrés !). Header : `alg`, `typ` ; payload : claims ; signature : HMAC/RSA/ECDSA sur `header.payload`.
- **Claims** : standardisés (`iss` émetteur, `sub` sujet, `aud` audience, `exp` expiration, `nbf` pas avant, `iat` émission, `jti` identifiant unique) et custom (`roles`, `uid` dans ton projet).
- **Signature** : garantit l'**intégrité** et l'**origine** (seul le détenteur de la clé peut signer), **pas la confidentialité** (payload lisible par tous → jamais de données sensibles dans un JWT).
- **HS256/384/512** : HMAC symétrique avec clé secrète partagée (même clé pour signer et vérifier ; simple, adapté mono-service ; en microservices, chaque service qui vérifie possède la clé → surface d'exposition). **RS256/ES256** : asymétrique (clé privée signe, clé publique vérifie) → adapté pour qu'un service d'auth signe et que les autres vérifient avec la clé publique (JWKS). **PS256**, **EdDSA**.
- **Vérification** : signature + `exp`/`nbf` + `iss` (et `aud` attendu) ; rejeter `alg: none` et vérifier l'algorithme attendu (attaque par confusion d'algorithme) ; ne faire confiance à aucun claim sans vérification.
- **Ton projet** : HS512 si clé ≥ 512 bits, sinon HS384/HS256 selon la taille ; refus au démarrage si < 256 bits ; `requireIssuer` ; `jti` UUID ; `exp` 15 min par défaut ; erreurs JJWT → `Optional.empty()` → 401 générique.
- **Pièges** : token dans `localStorage` vulnérable au XSS (préférer mémoire + refresh cookie HttpOnly ou httpOnly cookie avec CSRF) ; token dans l'URL (logs/referer) ; JWT non révoqué avant expiration ; clock skew entre services ; logs de tokens ; `alg` non vérifié.

### Q7. Pourquoi un couple access token court + refresh token ? Comment sécuriser le refresh ?
- **Access token court (15 min)** : limite la fenêtre d'exploitation en cas de vol ; porté par chaque requête, pas de stockage serveur (stateless).
- **Refresh token long (7 jours)** : permet d'obtenir un nouvel access token sans redemander le mot de passe ; **stocké côté serveur** (ton projet : opaque, 64 octets `SecureRandom`, haché SHA-256 en base) → révocable.
- **Rotation** : chaque utilisation du refresh émet un nouveau refresh et révoque l'ancien (usage unique). Le refresh n'est renvoyé en clair qu'une fois.
- **Détection de réutilisation** : si un refresh **déjà révoqué** est présenté (vol/rejeu), révoquer **toutes** les sessions de l'utilisateur et renvoyer 401 (ton projet le fait).
- **Stockage** : hash SHA-256 en base (pas de token clair → un dump de la table ne permet pas de rejouer) ; côté client, idéalement cookie `HttpOnly; Secure; SameSite=Strict` (avec CSRF) ou stockage sécurisé mobile.
- **Révocation globale** : changement/réinitialisation de mot de passe, désactivation/suppression de compte, réutilisation détectée.
- **Atomicité** : ton projet utilise `@Transactional(noRollbackFor = AuthenticationFailedException.class)` pour que la révocation en masse soit **commitée** malgré l'exception 401 levée ensuite — sinon le rollback annulerait la révocation de sécurité. Excellent point à mentionner en entretien.
- **Déconnexion** : avec JWT stateless, l'access token reste valide jusqu'à expiration (≤ 15 min) ; la déconnexion révoque le refresh. Pour une révocation immédiate de l'access token : liste de révocation (jti) en Redis, token versioning par utilisateur (claim `tv` comparé en base — ton projet recharge l'utilisateur à chaque requête, donc un changement de rôle/désactivation est immédiat ; une révocation de l'access token lui-même nécessiterait un jti blacklist ou un tokenVersion).

### Q8. Recharger l'utilisateur en base à chaque requête JWT : pourquoi ? impact ?
- **Pourquoi** : un JWT est auto-porteur et figé. Si un rôle change, si l'utilisateur est désactivé ou supprimé, un jeton encore valide donnerait accès aux anciens droits jusqu'à expiration. Recharger l'utilisateur + rôles/permissions **à chaque requête** garantit que désactivation/changement de rôle prennent effet immédiatement (vérifié par tes tests `UtilisateurIntegrationTest`).
- **Impact** : une requête DB par requête HTTP (avec `@EntityGraph` rôles+permissions, c'est 1 requête jointe) ; coût acceptable pour la plupart des APIs, mais à mettre en cache (cache court TTL ou cache distribué invalidé à la modification) si très fort trafic ; alternative : token version/`securityStamp` dans le JWT comparé à une valeur en cache, ou déléguer à un serveur d'autorisation (OPA, Keycloak) / introspection.
- **Compromis** : stateless pur (pas de DB) vs révocation immédiate (DB/cache). En entretien, dire qu'on **choisit en fonction du besoin** (sécurité/simplicité) et qu'on mesure.

### Q9. Comment fonctionne OAuth2 / OpenID Connect ? Les flux à connaître.
- **OAuth2** : protocole d'**autorisation** déléguée (accès à des ressources via des scopes). Rôles : Resource Owner (utilisateur), Client (application), Authorization Server (émetteur de tokens), Resource Server (API).
- **OpenID Connect (OIDC)** : couche d'**authentification** au-dessus d'OAuth2 → ajoute l'`id_token` (JWT d'identité) et `userinfo`.
- **Flux** :
  - **Authorization Code + PKCE** (recommandé pour applications web/mobile/SPA) : redirection vers l'Authorization Server, consentement, code d'autorisation, échange code + `code_verifier` contre tokens ; PKCE protège l'interception du code.
  - **Client Credentials** : machine-to-machine (pas d'utilisateur) → token d'accès pour un client/service ; utilisé entre microservices.
  - **Implicit** (déprécié) et **Password** (déprécié) : à ne plus utiliser.
  - **Refresh token** : flux de renouvellement.
  - **Device code** : appareils sans navigateur.
- **Tokens** : access token (souvent JWT, scopes), refresh token, id_token (OIDC, identité).
- **Scopes vs rôles** : scopes = permissions accordées à l'application/cliente ; rôles/permissions = contrôle fin applicatif.
- **Spring** : `spring-boot-starter-oauth2-client` (login social/SSO), `spring-boot-starter-oauth2-resource-server` (API validant un JWT via `issuer-uri`/JWKS, `JwtAuthenticationConverter` pour mapper les authorities), `spring-boot-starter-oauth2-authorization-server` (monter son propre serveur d'autorisation). Keycloak/Auth0/Entra ID/Okta comme fournisseurs.
- **Piège entretien** : « OAuth2 n'est pas de l'authentification, c'est de l'autorisation ; OIDC ajoute l'authentification. » « Dans une API, on utilise le flux Authorization Code + PKCE ou client credentials, pas implicit/password. » « Un API gateway peut valider le JWT et relayer un contexte utilisateur ; elle ne doit pas être le seul contrôle (défense en profondeur, permissions fines dans les services). »

### Q10. Sécurité des méthodes : `@PreAuthorize`, `@PostAuthorize`, `@Secured`, `@RolesAllowed`.
- Activer avec `@EnableMethodSecurity` (Security 6+/7 ; `@EnableGlobalMethodSecurity` déprécié/supprimé).
- `@PreAuthorize("hasAuthority('ARTICLE_READ')")` : expression SpEL évaluée avant l'appel (permissions fines dans ton projet).
- `@PostAuthorize` : après l'appel, peut filtrer le retour (`returnObject.owner == authentication.name`).
- `@PreFilter`/`@PostFilter` : filtrent des collections (attention perf).
- `@Secured("ROLE_ADMIN")` (ancien) et `@RolesAllowed("ADMIN")` (Jakarta) : moins expressifs ; préférer `@PreAuthorize`.
- Expressions utiles : `hasRole`, `hasAuthority`, `hasAnyAuthority`, `permitAll`, `denyAll`, `isAuthenticated`, `isAnonymous`, `authentication`, `@beanName.methode(...)` (appel à un bean pour règles complexes, ex. `@PreAuthorize("@articlePerm.canEdit(#id)")`).
- **RBAC vs ABAC** : RBAC (rôles → permissions) simple, adapté à la plupart des apps (ton projet : 3 rôles, 19 permissions) ; ABAC/ReBAC (attributs, propriétaire, tenant) nécessaire pour « l'utilisateur ne voit que ses propres commandes » → à implémenter par vérification de propriété/service ou règles `@PreAuthorize`, ou OPA/Cedar.
- **Piège** : `@PreAuthorize` sur méthode **private** ou auto-invoquée → ignorée (proxy AOP). Vérifier que la méthode est publique sur un bean Spring. Et `@PreAuthorize` n'est pas une validation d'entrée (`@Valid` en plus).

### Q11. `SecurityContext`, sessions, stateless : ce qui change.
- `SessionCreationPolicy.STATELESS` : Spring Security ne crée/ne lit pas de session HTTP. `SecurityContextHolder` est vidé à la fin de la requête (par `SecurityContextHolderFilter` avec `RequestAttributeSecurityContextRepository`), donc l'auth doit être refaite à chaque requête (JWT).
- Avec sessions : `SecurityContextRepository` (session/HttpSession) stocke le contexte entre requêtes ; attention au scaling (sessions en Redis via Spring Session), fixation de session (session id changé après login), expiration, CSRF.
- Ton projet : stateless, `formLogin`/`httpBasic`/`logout` désactivés, controllers 401/403 JSON via `AuthenticationEntryPoint` et `AccessDeniedHandler` + `SecurityErrorWriter`, même format ProblemDetail que `GlobalExceptionHandler`.

### Q12. Mots de passe : algorithme, stockage, politique.
- **Hachage** (pas chiffrement) : BCrypt (défaut Spring, sel intégré, coût 10 réglable ; max 72 octets), Argon2 (gagnant Password Hashing Competition, mémoire/parallélisme), PBKDF2, scrypt. Utiliser `DelegatingPasswordEncoder` pour migrer (`{bcrypt}`, `{argon2}`) et `PasswordEncoder.upgradeEncoding` pour re-hacher à la connexion si le coût change.
- **Jamais** : MD5/SHA1/SHA256 seuls, Chiffrement réversible, stockage en clair, logs.
- Sel unique (BCrypt l'intègre), coût adapté au matériel (≈ 100–300 ms), réponses en temps constant (`matches` gère), protection timing.
- Politique : longueur min (12+ recommandé, autoriser phrases de passe), pas de max trop bas (BCrypt 72 octets à documenter), vérifier contre listes de mots de passe compromis (HaveIBeenPwned k-anonymity en option), pas de règles arbitraires contre-productives ; MFA pour les comptes sensibles.
- Ton projet : BCrypt coût par défaut, politique 8–72 caractères avec minuscule/majuscule/chiffre, `ChangementMotDePasseRequest` vérifie l'ancien et refuse l'identique.

### Q13. CSRF, CORS, XSS, clickjacking : les pièges.
- **CSRF** : voir fichier 02 Q15. Désactiver seulement si API stateless sans cookies d'authentification. Sinon : Synchronizer Token (`CsrfTokenRepository`), `CookieCsrfTokenRepository.withHttpOnlyFalse()` pour SPA, `SameSite`.
- **CORS** : protection navigateur, pas un contrôle d'accès ; ne jamais mettre `*` avec credentials ; configurer au gateway ou dans `SecurityConfig` ; autoriser `OPTIONS` en public.
- **XSS** : échapper les sorties (Thymeleaf le fait par défaut via `th:text`, pas `th:utext`), CSP, ne pas injecter de HTML utilisateur, cookies `HttpOnly`. Un JWT dans `localStorage` est volé par XSS.
- **Clickjacking** : `X-Frame-Options: DENY` ou CSP `frame-ancestors 'none'` (par défaut Spring Security envoie `X-Frame-Options: DENY`). Désactiver `headers().frameOptions()` seulement si vraiment nécessaire (H2 console en dev).
- **Security headers** par défaut Spring Security : `Cache-Control`, `Content-Type-Options: nosniff`, `Strict-Transport-Security` (si HTTPS), `X-Frame-Options`, `Referrer-Policy`, `Content-Security-Policy` (configurable). Vérifier qu'ils ne sont pas écrasés par le front/proxy.
- **SameSite** : `Strict`/`Lax` limite l'envoi de cookies cross-site ; utile mais pas une protection CSRF complète à lui seul.

### Q14. Sécurité des API : OWASP Top 10 et contre-mesures (réponse structurée).
| Risque OWASP (2021) | Exemple | Contre-mesures |
|---|---|---|
| A01 Broken Access Control | IDOR, accès admin par URL devinée, `@PreAuthorize` manquant | Moindre privilège, deny by default (`anyRequest().authenticated()`), autorisation par ressource, tests d'accès |
| A02 Cryptographic Failures | Secrets en clair, HTTP, MD5 | HTTPS, TLS, BCrypt/Argon2, secrets manager, rotation clés |
| A03 Injection | SQL/JPQL concaténé, commandes OS, templates | Requêtes paramétrées/JPA, validation, échappement, éviter `Runtime.exec` |
| A04 Insecure Design | Pas de rate limiting, reset password faible, flux métier contournable | Threat modeling, limites, tokens à usage unique/expirants |
| A05 Security Misconfiguration | Actuator/Swagger exposés, CORS `*`, debug, comptes par défaut | Profils prod, endpoints restreints, headers, durcissement, pas de secrets par défaut |
| A06 Vulnerable Components | Dépendances CVE | BOM à jour, scan (OWASP DC, Trivy, Dependabot), inventaire SBOM |
| A07 Auth Failures | Brute force, énumération, sessions non expirées | Rate limiting/backoff, messages génériques, MFA, rotation tokens |
| A08 Data Integrity Failures | Désérialisation non sûre, mise à jour non signée | Ne pas désérialiser d'objets arbitraires (Java serialization), signer/vérifier |
| A09 Logging/Monitoring Failures | Pas de logs sécurité, secrets loggés | Logs corrélés sans secrets, alerting, audit des échecs |
| A10 SSRF | API qui fetch une URL utilisateur | Whitelist hôtes/schémas, bloquer IP privées/métadonnées, timeouts |
+ **IDOR** : pour chaque endpoint, vérifier que l'utilisateur a le droit sur **cette** ressource (pas seulement le rôle). Ton projet : RBAC par permission ; pour des données par utilisateur, ajouter un contrôle de propriété (non couvert par les rôles seuls → point d'évolution).
+ **Mass assignment** : DTO dédiés (jamais binder l'entité) ; ne pas accepter `role`/`actif` dans un DTO d'inscription publique (ton inscription force `LECTEUR`).

### Q15. Sécurité des microservices : comment authentifier et autoriser les appels ?
- **Point d'entrée unique** : API Gateway valide le JWT (signature, iss, exp, audience) et relaie le token (ou un contexte signé) vers les services internes ; les services valident **aussi** le token (défense en profondeur, zero trust) ou reçoivent un contexte via mTLS.
- **Appels service→service** :
  - **Client Credentials** (OAuth2) : chaque service obtient un token pour son identité/cliente ; scopes limités.
  - **mTLS** (service mesh Istio/Linkerd) : identité par certificat, chiffrement et authN mutuelle.
  - **API keys / HMAC** : pour intégrations simples, moins forte.
  - **Token relay** : propager le token utilisateur si le service aval doit connaître l'utilisateur (attention à l'audience et à l'exposition ; ne pas propager un token trop privilégié).
- **Autorisation** : centralisée par rôles/scopes + règles locales par ressource ; éventuellement OPA/Cedar pour politiques fines ; ne pas faire confiance à des headers `X-User` non signés (usurpation si le service est joignable directement).
- **Réseau** : services internes non exposés publiquement, network policies, ingress contrôlé, secrets par service (pas de secret partagé global), rotation.
- **Secrets** : Vault/K8s Secrets/cloud secret manager ; ne pas mettre les secrets dans les images Docker ou ConfigMaps en clair.
- **Journalisation/audit** : corrélation (`traceId`), ne pas logguer les tokens ; audit des décisions d'autorisation sensibles.
- **Chaîne d'approvisionnement** : images signées (cosign), scan CVE des images, SBOM, builds reproductibles.

### Q16. Questions pièges sécurité (réponses attendues).
1. **Un JWT est-il chiffré ?** Non, seulement signé (et encodé Base64URL) → lisible. Ne jamais y mettre de secret ; utiliser JWE si confidentialité nécessaire (rare).
2. **Peut-on révoquer un JWT ?** Pas un JWT stateless par nature ; expiration courte + refresh révocable, ou blacklist/version. Ton projet : rechargement utilisateur à chaque requête (désactivation/changement de rôle immédiats) + refresh révocable.
3. **Pourquoi 401 au lieu de 403 ?** 401 =authentification manquante/invalide ; 403 = authentifié mais pas le droit.
4. **Peut-on stocker le JWT dans localStorage ?** Possible mais vulnérable XSS ; mémoire + refresh cookie HttpOnly, ou cookie HttpOnly+Secure+SameSite avec CSRF. Dire les compromis.
5. **Pourquoi désactiver CSRF ?** API stateless sans cookie de session ; si cookie, ne pas désactiver.
6. **BCrypt est-il réversible ?** Non, hachage à sens unique avec sel ; `matches` re-hache le mot de passe fourni avec le sel stocké.
7. **Où stocker les rôles/permissions dans le JWT ?** Information possible (lisibilité), mais l'autorisation doit se baser sur l'état serveur/rechargé ou un token à durée courte + validation; ton projet met `roles` dans le JWT pour info mais recharge les autorités de la base.
8. **Comment gérer la clé JWT ?** Secret ≥ 256 bits (HS512 ≥ 512 bits), hors code, rotation (prévoir clé précédente/suivante ou `kid`), jamais commitée, différente par environnement.
9. **`@PreAuthorize` peut-il être contourné ?** Oui par auto-invocation/proxy (méthode private, appel `this`) ; vérifier les tests ; ne pas mettre uniquement la sécurité sur des méthodes internes.
10. **Pourquoi un 403 sur `hasRole('ADMIN')` alors que l'utilisateur est ADMIN ?** Il manque le préfixe `ROLE_` dans les autorités ; utiliser `ROLE_ADMIN` ou `hasAuthority('ADMIN')` selon le modèle.
11. **Le token d'accès expiré s'est-il « déconnecté » ?** Non, il est refusé par le serveur à la vérification `exp` ; le client doit utiliser le refresh puis rejouer la requête.
12. **Comment éviter l'énumération d'utilisateurs au login ?** Même statut/message/timing pour email inconnu et mauvais mot de passe ; ton projet renvoie un 401 générique.
13. **Comment protéger l'inscription publique ?** Rôle forcé côté serveur (jamais choisi par le client), validation email/mot de passe, rate limiting/captcha, vérification d'email, pas d'info sur l'existence d'un compte.
14. **Pourquoi ne pas faire de l'autorisation uniquement côté front ?** Le front est contrôlé par l'utilisateur ; toute règle doit être appliquée côté serveur.
15. **Différence authentification d'un user et d'un service ?** Utilisateur = Authorization Code/OIDC ; service = client credentials / mTLS.
