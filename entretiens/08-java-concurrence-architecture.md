# 08 — Java, concurrence, JVM, design & architecture

> Les entretiens Spring Boot commencent souvent par Java. Voici les questions classiques, les pièges de code et le vocabulaire architecture attendu jusqu'au niveau senior.

---

## 1. Langage Java

### Q1. Java est-il objet ? Quels sont ses types ? Autoboxing ?
- Types primitifs (8) : `byte`, `short`, `int`, `long`, `float`, `double`, `char`, `boolean` — valeur, pas des objets, stockés sur la pile (ou dans les champs/tableaux), performance.
- Types référence : classes, interfaces, tableaux, enums, records, chaînes — références vers objets sur le tas.
- **Autoboxing/unboxing** : conversion automatique `int` ↔ `Integer`. Pièges : `Integer == Integer` compare les références (cache -128 à 127 seulement → `Integer.valueOf(127) == Integer.valueOf(127)` vrai, `128 == 128` faux) ; utiliser `equals` ; `Integer a = null; int b = a;` → `NullPointerException` ; perfs dans les boucles (`Long` sum).
- `==` compare valeurs pour primitifs, références pour objets ; `equals` compare le contenu (à surcharger avec `hashCode`).
- **Wrapper classes** : immuables, utiles pour nullabilité, génériques, collections.

### Q2. La classe `String` : immutabilité, pool, `StringBuilder`/`StringBuffer`.
- `String` est **immuable** (final, tableau interne non exposé) et mise en cache dans le **string pool** (constantes et littéraux internés) pour économiser la mémoire et sécuriser (hash stable, usage en clé de Map, thread-safe).
- `new String("abc")` crée un nouvel objet hors pool ; `"abc"` littéral dans le pool. `intern()` place/retourne la référence du pool.
- Concaténation dans une boucle → nombreuses créations d'objets → utiliser **`StringBuilder`** (non thread-safe, rapide) ou **`StringBuffer`** (synchronisé, plus lent) ; le compilateur optimise les concaténations simples avec `invokedynamic` (`StringConcatFactory`) mais pas les boucles.
- Comparaison : `==` compare les références → utiliser `equals` (ou `Objects.equals` pour gérer null). `equalsIgnoreCase`, `compareTo`, `strip` vs `trim` (Unicode), text blocks `"""`.
- `String` dans un `switch`, en clé de `HashMap` (hash mis en cache), `String.format`, `join`, `chars()`.

### Q3. `equals` et `hashCode` : contrat, pièges.
- Contrat : si `a.equals(b)` alors `a.hashCode() == b.hashCode()` ; réflexif, symétrique, transitif, cohérent ; `equals(null)` = false.
- Nécessaire pour `HashMap`/`HashSet`/collections basées sur le hachage.
- Pièges : surcharger `equals` sans `hashCode` (objets introuvables dans une Map) ; utiliser des champs mutables dans `hashCode` (entrée perdue si l'objet change après insertion) ; `equals` avec `instanceof` vs `getClass` (héritage) ; `Objects.equals`/`Objects.hash` ; comparer un champ nullable ; entités JPA (utiliser ID ou clé métier avec prudence — voir fichier 03).
- Records : `equals`/`hashCode`/`toString` générés automatiquement sur les composants.

### Q4. Java 8 → 25 : quelles nouveautés citer ?
- **Java 8** : lambdas, functional interfaces (`Function`, `Predicate`, `Supplier`, `Consumer`), Streams, `Optional`, `CompletableFuture`, nouvelle API date/heure (`java.time`), méthodes par défaut dans les interfaces, `String.join`, `Map` compute/merge.
- **Java 9-10** : modules JPMS, `var` (inférence locale, 10), `List.of`/`Set.of`/`Map.of` (9), `Optional.orElseThrow`, `takeWhile`/`dropWhile`.
- **Java 11** : `String.isBlank/lines/strip/repeat`, `Files.readString/writeString`, HTTP Client (`java.net.http`), `var` dans lambdas, suppression de Java EE/CORBA.
- **Java 12-14** : switch expressions (`->`, `yield`), text blocks (15), records (preview 14, stable 16), `instanceof` pattern (16), helpful NPE (14).
- **Java 15-17 (LTS 17)** : sealed classes (17), pattern matching for switch (preview), `Stream.toList()`, `RandomGenerator`, records/pattern matching, `jpackage`, strong encapsulation.
- **Java 18-21 (LTS 21)** : pattern matching for switch (stable 21), record patterns (21), virtual threads (21, preview 19), structured concurrency (preview), scoped values (preview), sequenced collections (21), `StringTemplate` (preview), generational ZGC (21), `Thread.ofVirtual`, `Executors.newVirtualThreadPerTaskExecutor()`.
- **Java 22-25 (LTS 25)** : pattern matching avancé (record patterns stable 21, unnamed patterns `_` en 22), `SequencedMap`/`SequencedSet`, scoped values (stable 25 ? — vérifier), structured concurrency (stable ou preview selon version), module import declarations (preview), compact source files (25), améliorations ZGC/generational, nettoyage des API deprecated (finalization deprecated/removed pour suppression), `StableValue` (preview), etc.
- En entretien : cite Java 8, 17, 21 et 25 (LTS) comme jalons ; ne cite que ce que tu sais expliquer. Ton projet cible **Java 25**, exécuté sur JDK 26.

### Q5. Records, sealed classes, pattern matching : intérêt et limites.
- **Record** : classe porteuse de données immuable (`record ArticleDto(Long id, String libelle)`), génère constructeur canonique, accesseurs (`id()`), `equals`/`hashCode`/`toString` ; peut implémenter des interfaces, avoir des méthodes, constructeur compact pour validation ; **ne peut pas** étendre une classe (est `final`), pas de setters, pas d'entité JPA classique (pas de constructeur no-arg/champs mutables) → parfait pour les DTO (ton projet).
- **Sealed** : `sealed interface Forme permits Cercle, Carre` controle les sous-types → hiérarchies fermées, pattern matching exhaustif, sécurité (think API scellée), utilisé avec switch.
- **Pattern matching** : `if (o instanceof String s)` (pas de cast), `switch (o) { case Integer i -> ...; case String s when s.length() > 3 -> ...; default -> ...; }`, record patterns `case Point(int x, int y) -> ...` ; exhaustivité vérifiée pour sealed.
- Limites : pas de mutation (utiliser `with`-style méthodes ou builders), records avec collections non profondément immuables (`List.copyOf` dans le constructeur compact).

### Q6. `Optional` : bonnes et mauvaises pratiques.
- But : exprimer explicitement l'absence de résultat (retour de méthode), éviter les `null`.
- Bons usages : `findById` → `Optional<Article>` ; `map`, `flatMap`, `filter`, `orElse`, `orElseGet` (calcul paresseux), `orElseThrow(() -> new NotFoundException(...))`, `ifPresent`, `ifPresentOrElse`.
- Anti-patterns : `Optional` en champ de classe, paramètre de méthode, dans les collections (`List<Optional<T>>`), `Optional.of(null)` (NPE → `ofNullable`), `isPresent()/get()` au lieu de `map/orElse`, `orElse(getValeurCouteuse())` qui évalue toujours l'argument → `orElseGet`.
- Alternative : `@Nullable` (annotations) pour les champs/paramètres ; ne pas « Optionnaliser » partout.

### Q7. Interfaces fonctionnelles, lambdas, method references.
- Interface fonctionnelle = une seule méthode abstraite (`@FunctionalInterface`) : `Function<T,R>`, `BiFunction`, `Predicate<T>`, `BiPredicate`, `Consumer<T>`, `Supplier<T>`, `UnaryOperator<T>`, `BinaryOperator<T>`, `Runnable`, `Callable`, `Comparator`.
- Lambda = implémentation concise ; capture de variables **effectivement finales** ; `this` se réfère à la classe englobante.
- Method references : `String::valueOf`, `System.out::println`, `Article::getLibelle` (instance), `Article::new`.
- Composition : `predicate.and(...).or(...).negate()`, `function.andThen(...)`, `Comparator.comparing(...).thenComparing(...).reversed()`.
- Pièges : lambdas qui capturent des objets mutables (pas thread-safe), `this` dans lambda vs classe anonyme, exceptions checked dans lambdas (wrappers ou `UncheckedIOException`).

### Q8. Streams : fonctionnement, lazy, pièges.
- Pipeline : source → opérations **intermédiaires** (lazy : `filter`, `map`, `flatMap`, `distinct`, `sorted`, `peek`, `limit`, `skip`, `takeWhile`) → opération **terminale** (`collect`, `toList`, `forEach`, `reduce`, `count`, `min`/`max`, `anyMatch`/`allMatch`/`noneMatch`, `findFirst`/`findAny`, `summarizingInt`) ; une seule consommation (sinon `IllegalStateException: stream has already been operated upon or closed`).
- `sorted`/`distinct` sont *stateful* ; `peek` pour le debug uniquement (pas pour la logique métier, comportement différent si terminal absent).
- `Collectors` : `toList()` (immuable en Java 16+), `toSet()`, `toMap(clé, valeur, merge)` (⚠️ exception si clé dupliquée sans merge ; `HashMap` autorise null en valeur mais `toMap` l'interdit), `groupingBy` (+ `mapping`, `counting`, `averaging`), `partitioningBy`, `joining`, `teeing`, `summarizingInt`.
- `flatMap` pour aplatir les listes imbriquées ; `mapMulti`.
- **Parallel streams** : utilisent le `ForkJoinPool.commonPool` (threads = nb cœurs − 1) ; utiles pour du calcul CPU pur sur gros volumes, **pas** pour de l'I/O bloquant (épuise le pool commun et impacte toute l'app), pas de garantie d'ordre (`forEach` vs `forEachOrdered`), coût de split (ArrayList bon, LinkedList mauvais), effets de bord interdits, `findFirst` coûteux en parallèle. Ne pas utiliser dans une requête web/transaction pour I/O.
- Pièges : modifier la collection source pendant le stream (`ConcurrentModificationException`), streams imbriqués illisibles, `reduce` avec `Optional`/identity, `toMap` avec valeurs nulles, `Collectors.toList()` mutable vs `Stream.toList()` immuable, réutilisation d'un stream.

### Q9. Collections : HashMap, ArrayList, LinkedList, Set, ConcurrentHashMap.
- **HashMap** : tableau de buckets (Node), hash keys (`hash()` = `h ^ (h >>> 16)`), index `(n-1) & hash`, collisions en liste chaînée puis **arbre rouge-noir** (treeify) si bucket ≥ 8 et capacité ≥ 64 ; rehash (doublement) quand taille > capacité × **load factor 0.75** ; ordre non garanti ; itération **fail-fast** (`ConcurrentModificationException` si modification structurelle pendant l'itération hors `Iterator`). `LinkedHashMap` conserve l'ordre d'insertion (ou d'accès pour LRU), `TreeMap` trié (Red-Black, `Comparable`/`Comparator`, O(log n)).
- **HashSet** = HashMap (clés), `TreeSet` = TreeMap, `LinkedHashSet` ordre d'insertion.
- **ArrayList** : tableau redimensionnable (croissance ~1.5×), accès O(1), insertion/suppression au milieu O(n), bonne localité mémoire ; **LinkedList** : liste doublement chaînée, O(1) en tête/queue, accès O(n), mauvaise localité → en pratique **préférer ArrayList** (même pour les files, `ArrayDeque` est meilleur que LinkedList).
- `Vector`/`Stack` : legacy synchronisés ; `Collections.synchronizedList` vs `CopyOnWriteArrayList` (lectures fréquentes, écritures rares) ; `ArrayDeque` (file/pile performant, non thread-safe), `PriorityQueue`.
- **ConcurrentHashMap** : thread-safe, sans verrou global (CAS/synchronized sur bins), pas de `null` clé/valeur, itérateurs faiblement cohérents (pas de CME), méthodes atomiques (`putIfAbsent`, `compute`, `computeIfAbsent`, `merge`, `replace`) ; `Collections.synchronizedMap` verrouille tout → contention.
- Immutabilité : `List.of`, `Set.of`, `Map.of` (refusent null), `List.copyOf`, `Collections.unmodifiableList` ; Java 21 `SequencedCollection` (`getFirst`/`getLast`/`reversed`/`addFirst`…).
- Pièges : `Arrays.asList` taille fixe (mais `set` possible), `List.of` immuable ; `subList` = vue (modifications répercutées) ; modifier une clé d'une HashMap ; `hashCode` mutable ; `remove(int)` vs `remove(Object)` sur `List<Integer>` ; `ArrayList` capacité initiale pour éviter les reallocations ; `HashMap` capacité initiale si taille connue.

### Q10. Génériques, type erasure, wildcards.
- Génériques = sécurité de type à la compilation ; **type erasure** : les paramètres de type sont effacés à l'exécution (`List<String>` et `List<Integer>` = même classe `List`), pas de `new T()`, pas de `instanceof List<String>`, pas de surcharge sur type générique.
- Wildcards : `? extends T` (producteur, lecture : covariant, PECS **Producer Extends**), `? super T` (consommateur, écriture : contravariant, **Consumer Super**), `?` (inconnu). `List<? extends Number>` accepte `List<Integer>` mais interdit `add(1)`.
- Bornes : `<T extends Comparable<T>>`, méthodes génériques, `Class<T>` pour éviter les casts.
- Pièges : `List<Object>` n'est pas `List<String>` (pas de covariance sauf wildcard), tableaux covariants (`Object[]` peut contenir tout) contrairement aux génériques, `@SafeVarargs`.

### Q11. Exceptions : hiérarchie, checked vs unchecked, bonnes pratiques.
- `Throwable` → `Error` (JVM : `OutOfMemoryError`, `StackOverflowError`, `NoClassDefFoundError` — ne pas attraper, sauf au plus haut niveau pour logguer) et `Exception` → `RuntimeException` (non vérifiée) vs exceptions vérifiées (checked, déclarées avec `throws`).
- Checked = conditions récupérables attendues (IO, SQL) ; unchecked = bugs/erreurs de programmation (NPE, IllegalArgument, états invalides) ou exceptions métier (souvent `RuntimeException` pour ne pas polluer les signatures et pour le rollback Spring).
- **Try-with-resources** : ferme automatiquement les `AutoCloseable` (ordre inverse d'ouverture, exceptions de fermeture gérées via `addSuppressed`) ; préférer à `finally`.
- `finally` s'exécute toujours (sauf `System.exit`, arrêt brutal) ; ⚠️ un `return`/`throw` dans `finally` **écrase** l'exception ou le retour.
- Multi-catch `catch (IOException | SQLException e)`, rethrow avec préservation (`throw e`), chaînage de causes (`new BusinessException("...", cause)`), ne pas avaler les exceptions (`catch (Exception e) {}`), logs au bon niveau sans stacktrace en réponse API.
- Try/catch dans les lambdas : les checked exceptions ne passent pas → wrapper/`UncheckedIOException` ou interface fonctionnelle custom.
- **Try-with-resources / `AutoCloseable`** : ne pas retourner une ressource gérée dans un try-with-resources (fermée à la sortie).
- Exceptions métier : hiérarchie dédiée (`BusinessException`, `NotFoundException`, `ConflictException`), messages clairs, `@RestControllerAdvice` traduit en HTTP (ton projet : 8 exceptions + handler global ProblemDetail) ; jamais de faux statuts.

### Q12. `final`, immutabilité, `static`, initialisation.
- `final` : variable (référence non réassignable, contenu mutable si objet mutable), méthode (non redéfinissable), classe (non héritable) ; `final` sur les champs pour l'injection par constructeur et l'immuabilité.
- Immuabilité : classe `final`, champs `private final`, pas de setters, copie défensive des collections/objets mutables en entrée/sortie, initialisation complète dans le constructeur, `equals`/`hashCode` ; avantages : thread-safe, sûre dans les Maps, raisonnement facile.
- `static` : appartient à la classe (champs, méthodes, blocs d'initialisation, classes imbriquées, imports) ; ⚠️ état statique mutable partagé → problèmes de concurrence et de tests (singletons cachés) ; constantes `static final`.
- Initialisation : ordre des blocs statiques → champs d'instance → constructeur ; classes internes `static`/non-static (référence à l'instance externe → fuites mémoire).
- `var` : inférence locale (pas un type dynamique), pas utilisable pour champs/paramètres (sauf lambdas), lisibilité.

### Q13. Comparables, Comparator, tri.
- `Comparable<T>` : ordre naturel (`compareTo`), implémenté par la classe (String, Integer, LocalDate) ; `Comparator<T>` : ordre externe, plusieurs comparateurs possibles, ne modifie pas la classe.
- `Comparator.comparing(Article::getPrix).reversed().thenComparing(Article::getLibelle, String.CASE_INSENSITIVE_ORDER).nullsFirst(...)`.
- Pièges : `compareTo` doit être cohérent avec `equals` (sinon `TreeSet`/`TreeMap` se comportent bizarrement), soustraction `a - b` → overflow (utiliser `Integer.compare`), `null` (NPE → `nullsFirst`/`nullsLast`).
- Tri de listes : `Collections.sort`/`list.sort` (stable, TimSort), streams `sorted()`.

---

## 2. JVM et performance

### Q14. JDK, JRE, JVM : différences. Architecture JVM.
- **JVM** : machine virtuelle qui exécute le bytecode (interpréteur, JIT C1/C2, GC, gestion mémoire, vérification), portable.
- **JRE** : JVM + bibliothèques standards (n'existe plus en tant que distribution séparée depuis Java 11, on utilise des `jlink`/JRE custom ou JDK).
- **JDK** : JRE + outils de développement (javac, jar, jshell, jcmd, jstack, jmap, javadoc, etc.).
- Architecture : **ClassLoader** (Bootstrap → Platform → Application, délégation parent-first ; classes chargées une fois, `ClassNotFoundException` vs `NoClassDefFoundError`), zones mémoire (heap, metaspace pour les métadonnées de classes, piles de threads, registres/PC, code cache JIT, mémoire native/direct), exécution (interpréteur → JIT → code natif, optimisations : inlining, escape analysis, loop unrolling), **GC**.
- Versions LTS : 8, 11, 17, 21, 25 ; choisir une LTS pour la prod ; JDK distributions (Temurin, Corretto, Oracle, Azul Zulu, GraalVM).

### Q15. Gestion mémoire et Garbage Collectors.
- **Heap** : Young generation (Eden + Survivor) / Old (Tenured) ; objets alloués dans Eden, survivent aux GC mineurs en montant d'âge (`tenuring threshold`), promus en Old ; Metaspace hors heap (limité par `-XX:MaxMetaspaceSize`).
- **GC** : arrêtent le monde (*stop-the-world*) plus ou moins longtemps ; algorithmes : Serial (défaut historique), Parallel (débit), **G1** (défaut depuis Java 9, régions, pauses prévisibles `-XX:MaxGCPauseMillis`), **ZGC** (faible latence, < 1 ms, générationnel depuis 21, gros heaps), **Shenandoah** (faible latence, concurrent), Epsilon (no-op, tests). `System.gc()` n'est qu'une suggestion.
- Types de références : strong, soft (éviction sous pression mémoire), weak (`WeakHashMap`, caches), phantom (`Cleaner`, post-mortem) ; **fuites mémoire** classiques : collections statiques qui grandissent, `ThreadLocal` non nettoyés dans les pools, listeners non désinscrits, classloaders retenus, streams/connections non fermés, caches non bornés, `intern()` abusif.
- Erreurs : `OutOfMemoryError: Java heap space` (fuite ou heap trop petit), `Metaspace`, `GC overhead limit exceeded`, `Direct buffer memory`, `unable to create new native thread`, `StackOverflowError` (récursion).
- Diagnostic : heap dump (`jmap`, `-XX:+HeapDumpOnOutOfMemoryError`, endpoint Actuator `heapdump` à sécuriser), analyse MAT/VisualVM/JProfiler, GC logs (`-Xlog:gc*`), JFR (Java Flight Recorder), métriques Micrometer JVM (`jvm.memory.used`, `jvm.gc.pause`), `jcmd`.
- Réglage : `-Xms`/`-Xmx` (souvent égaux en conteneur, ou `-XX:MaxRAMPercentage=75`), `-XX:+UseG1GC`/`ZGC`, ne pas deviner sans mesure ; en conteneur, la JVM moderne lit les limites cgroups (`UseContainerSupport` par défaut) ; attention heap + metaspace + threads + direct < limite mémoire du pod.

### Q16. ClassLoader et problèmes classiques (conflits de versions).
- Délégation parent-first : Bootstrap charge `java.*`, Platform charge les modules JDK, Application charge le classpath ; les classloaders de serveurs d'applis/plugins peuvent être enfant-first.
- Conflits : deux versions d'une même lib sur le classpath (Jackson 2 et 3, Guava), `NoSuchMethodError`, `LinkageError`, `ClassCastException` entre classloaders, `ClassNotFoundException` (dépendance manquante/scope), `NoClassDefFoundError` (erreur d'initialisation statique précédente ou classe absente à l'exécution).
- Outils : `mvn dependency:tree`, `jdeps`, `mvn dependency:analyze`, shading/relocation si conflit inévitable.

---

## 3. Concurrence et threads

### Q17. Thread en Java : création, cycle de vie, états.
- Création : étendre `Thread`, implémenter `Runnable`, `Callable` (retourne valeur/exception) + `Future`, `ExecutorService`, `CompletableFuture`, **virtual threads** (`Thread.ofVirtual().start(...)`).
- États (`Thread.State`) : `NEW`, `RUNNABLE`, `BLOCKED` (attente de moniteur `synchronized`), `WAITING` (`wait`/`join`/`park` sans timeout), `TIMED_WAITING` (`sleep`, `wait(timeout)`, `join(timeout)`), `TERMINATED`.
- Méthodes : `start()` (lance un nouveau thread ; `run()` direct = exécution dans le thread courant), `join()`, `sleep()` (ne libère pas les verrous), `interrupt()` (signal coopératif, `InterruptedException`), `yield()` (indice), daemon threads (n'empêchent pas l'arrêt de la JVM).
- Arrêt : `Thread.stop()` deprecated/supprimé (dangereux) → interruption + flag coopératif ; `ExecutorService.shutdown()` (plus de nouvelles tâches, attend la fin), `shutdownNow()` (interrompt).
- ⚠️ Ne jamais créer un thread par requête sans pool ; utiliser `ExecutorService`/`ThreadPoolExecutor` ou virtual threads.

### Q18. `synchronized`, `volatile`, atomicité, `happens-before`.
- **Race condition** : deux threads lisent/modifient une donnée partagée sans synchronisation → résultat non déterministe (ex. `count++` non atomique : lecture, incrément, écriture).
- **`synchronized`** : verrou intrinsèque d'un objet/classe ; exclusivité mutuelle + visibilité (unlock *happens-before* lock suivant) ; réentrant ; attention aux verrous sur des objets différents, au verrouillage de `this`/classe exposé, aux appels longs sous verrou.
- **`volatile`** : garantit la **visibilité** et interdit certains réordonnancements, **pas** l'atomicité de `count++` ; adapté à un flag d'arrêt.
- **`AtomicInteger/Long/Reference`, `LongAdder`, `VarHandle`** : opérations atomiques sans verrou (CAS, compare-and-swap), `LongAdder` pour la contention.
- **Locks** (`java.util.concurrent.locks`) : `ReentrantLock` (tryLock, fairness, interruptible, conditions), `ReadWriteLock` (lecteurs multiples), `StampedLock` (optimiste, plus rapide mais non réentrant) ; libération dans `finally`.
- **`happens-before`** : règles JMM (program order, monitor, volatile, thread start/join, final fields…) ; comprendre que sans relation happens-before, une écriture d'un thread peut ne jamais être vue par un autre.
- Deadlock : conditions (exclusion mutuelle, hold & wait, pas de préemption, attente circulaire) → éviter les verrous imbriqués, ordre global des verrous, `tryLock` avec timeout, réduire la portée.
- Livelock/starvation/famine : threads actifs mais sans progrès / thread affamé par des threads prioritaires ou verrous non fair.
- **Immuabilité** et confinement (pas de partage) = meilleurs outils de concurrence.

### Q19. `ThreadLocal`, `InheritableThreadLocal`, fuites.
- `ThreadLocal` : variable propre à chaque thread (ex. `SecurityContextHolder`, `MDC`, contexte de transaction, `SimpleDateFormat` historique).
- `InheritableThreadLocal` : hérité par les threads enfants créés ; ⚠️ pools de threads réutilisés → valeur héritée d'une tâche précédente.
- **Fuites** : dans un pool (Tomcat, Executor), les threads vivent longtemps ; si on ne fait pas `remove()` dans un `finally`, la valeur reste attachée au thread (mémoire + fuite de données entre requêtes potentielles !). Nettoyer systématiquement.
- Alternatives modernes : `ScopedValue` (preview/stable selon version, porté par le thread virtuel structuré), `ContextSnapshot`/`ThreadLocalAccessor` (Micrometer Context Propagation) pour propager MDC/SecurityContext de façon contrôlée.
- En WebFlux, pas de `ThreadLocal` fiable (threads réutilisés/événementiels) → `ReactiveSecurityContextHolder`, contexte Reactor.

### Q20. `ExecutorService` / `ThreadPoolExecutor` : paramètres et rejet.
- `Executors.newFixedThreadPool(n)`, `newCachedThreadPool`, `newSingleThreadExecutor`, `newScheduledThreadPool`, `newVirtualThreadPerTaskExecutor` (Java 21+) ; en pratique préférer `new ThreadPoolExecutor(...)`/`ThreadPoolTaskExecutor` (Spring) pour un pool **borné** avec une **file bornée** (sinon `newFixedThreadPool` utilise une file non bornée → OOM sous charge).
- Paramètres : `corePoolSize`, `maximumPoolSize`, `keepAliveTime`, `workQueue` (`ArrayBlockingQueue` bornée, `LinkedBlockingQueue`, `SynchronousQueue`), `threadFactory` (noms de threads pour les logs), `rejectedExecutionHandler` : `AbortPolicy` (défaut, lève `RejectedExecutionException`), `CallerRunsPolicy` (le producteur exécute → ralentit/backpressure), `DiscardPolicy`, `DiscardOldestPolicy`.
- Ordre : d'abord core threads, puis file, puis max threads (⚠️ piège : une file non bornée empêche d'atteindre `maximumPoolSize`), puis rejet.
- Spring : `@EnableAsync` + bean `TaskExecutor` (ou `AsyncConfigurer`), `ThreadPoolTaskExecutor` avec `corePoolSize`, `maxPoolSize`, `queueCapacity`, `threadNamePrefix`, `TaskDecorator` (propager MDC/SecurityContext), `setRejectedExecutionHandler` ; `@Async("nomExecutor")` ; ne pas utiliser le `SimpleAsyncTaskExecutor` par défaut (crée un thread par tâche).
- Arrêt : `shutdown()` + `awaitTermination()`, `shutdownNow()`, `ExecutorsService` en try-with-resources (Java 19+ `ExecutorService` est `AutoCloseable`).
- `ScheduledExecutorService` : `scheduleAtFixedRate` (période fixe, peut se chevaucher/retarder), `scheduleWithFixedDelay` (délai entre fin et début), `schedule` ; piège : exception non gérée annule les exécutions futures.

### Q21. `CompletableFuture` : méthodes et pièges.
- Création : `CompletableFuture.supplyAsync(() -> ..., executor)` (⚠️ sans executor → `ForkJoinPool.commonPool`), `runAsync`, `completedFuture`, `failedFuture`.
- Composition : `thenApply` (map), `thenCompose` (flatMap), `thenAccept`, `thenRun`, `thenCombine`, `allOf`, `anyOf`, `exceptionally`, `handle`, `whenComplete`, `orTimeout` (Java 9), `completeOnTimeout`.
- Exception : encapsulée dans `CompletionException` ; `join()` lève une unchecked, `get()` une checked `ExecutionException` ; sans `exceptionally`/`handle`, l'exception est silencieuse si personne ne join.
- Pièges : utiliser `thenApplyAsync`/`supplyAsync` sans executor dédié (common pool partagé avec les parallel streams et toute l'app) ; chaînes bloquantes ; `allOf` qui n'attend pas correctement les exceptions ; ne pas oublier de joindre/attendre ; ordre des callbacks ; contexte de sécurité/MDC non propagé par défaut.
- Alternative : virtual threads + code bloquant simple, souvent plus lisible qu'une chaîne de `CompletableFuture`.

### Q22. Virtual threads (Java 21+) : comment ça marche, quand les utiliser, pièges.
- Threads légers gérés par la JVM (portés par des *carrier threads* du `ForkJoinPool`), création en millions, coût faible, blocage sur I/O « démonté » du carrier (unmount) sans bloquer le thread OS.
- Usage : serveurs à forte concurrence d'I/O (HTTP, DB, files) avec code **impératif simple** → remplace le besoin de WebFlux dans beaucoup de cas ; Spring Boot : `spring.threads.virtual.enabled=true` (Tomcat utilise un executor de virtual threads, `@Async` peut utiliser `SimpleAsyncTaskExecutor` virtualisé, etc.).
- Pièges : **pinning** (blocage du carrier thread) avec `synchronized` long (amélioré en Java 24 via JEP 491 : plus de pinning avec synchronized sur moniteurs ? vérifier version — en 21/23, `synchronized` + I/O pinnait), `native`/JNI, `Object.wait` ; pools de virtual threads inutiles (ne pas les mettre dans un pool borné, en créer un par tâche ou utiliser `newVirtualThreadPerTaskExecutor`) ; `ThreadLocal` coûteux en nombre (millions de threads) → limiter/préférer scoped values ; pas de parallélisme CPU (les virtual threads ne rendent pas le CPU plus rapide ; pour CPU → parallel streams/threads classiques) ; limite de concurrence vers une dépendance (sémaphores, pools de connexions DB, rate limiting) car des millions de virtual threads peuvent saturer la DB ; debugging/stack traces plus complexes.
- Structured concurrency (preview/stable selon version) : `StructuredTaskScope` pour lancer des sous-tâches liées à la portée, annulation et gestion d'erreurs propres — alternative structurée à `CompletableFuture`.

### Q23. Questions de code classiques (concurrence) — que se passe-t-il ?
1. `volatile int count; count++;` → non atomique, perte d'incréments ; utiliser `AtomicInteger`/`LongAdder` ou `synchronized`.
2. Deux threads appellent une méthode `synchronized` sur **deux instances différentes** → pas d'exclusion mutuelle (les verrous sont par objet) ; `static synchronized` verrouille la classe.
3. `wait()`/`notify()` sans `synchronized` → `IllegalMonitorStateException` ; toujours dans une boucle `while (!condition) wait();` (faux réveils).
4. `Thread.sleep()` dans un bloc synchronisé → garde le verrou, bloque tout le monde.
5. `SimpleDateFormat` partagé entre threads → résultats corrompus (non thread-safe) → `DateTimeFormatter` (immuable) ou `ThreadLocal`.
6. `HashMap` partagé en écriture concurrente → corruption/infinite loop (Java 8+ boucle moins mais perte de données) → `ConcurrentHashMap`.
7. `Executors.newFixedThreadPool(10)` avec tâches bloquantes longues → files non bornées, OOM, pas de backpressure → file bornée + `CallerRunsPolicy`/rejet.
8. `synchronized` sur `Integer`/`String` littéral → verrous partagés inattendus (objets internés/cachés) → utiliser un objet verrou dédié `private final Object lock = new Object()`.
9. Double-checked locking sans `volatile` → publication non sûre ; avec `volatile` ou `Holder`/enum singleton.
10. `CompletableFuture` avec `thenApply` qui lève une exception → chaîne en échec, résultat perdu si non observé ; `handle`/`exceptionally`.

---

## 4. Design, SOLID, patterns et architecture

### Q24. Explique SOLID avec des exemples Spring.
- **S — Single Responsibility** : une classe, une raison de changer. Ex. `ArticleService` orchestre le métier, `ArticleMapper` convertit, `ArticleRepository` accède aux données ; ne pas mettre validation + accès données + HTTP dans le contrôleur.
- **O — Open/Closed** : ouvert à l'extension, fermé à la modification. Ex. plusieurs implémentations d'une interface `NotificationSender` (email/SMS) sélectionnées par profil ou par `Map<String, NotificationSender>` ; `@ConditionalOnProperty` ; Strategy.
- **L — Liskov Substitution** : une sous-classe doit pouvoir remplacer sa classe mère sans casser le contrat. Ex. ne pas faire une implémentation qui lève `UnsupportedOperationException` sur une méthode héritée ; `List` immuable qui refuse `add` viole le contrat de mutabilité attendu → préférer des interfaces séparées (`ReadOnlyRepository`).
- **I — Interface Segregation** : interfaces fines, spécifiques. Ex. `ArticleRepository` n'expose pas des méthodes inutiles ; `CrudRepository`/`JpaRepository` sont gros → si besoin, définir une interface restreinte (`ArticleReader`, `ArticleWriter`) ou utiliser `Repository` de Spring Data.
- **D — Dependency Inversion** : dépendre d'abstractions, pas d'implémentations. Ex. `ArticleService` dépend de l'interface `ArticleRepository` (injectée par Spring), pas de la classe d'implémentation ; `PaymentGateway` interface + adaptateur Stripe/PayPal ; testabilité (mock).
- Autres principes : DRY, KISS, YAGNI, composition > héritage, Law of Demeter (`a.getB().getC().doX()` → parler à ses voisins), fail fast, separation of concerns, Program to an interface.

### Q25. Design patterns à connaître (et où ils vivent dans Spring).
| Pattern | Rôle | Dans Spring / Java |
|---|---|---|
| **Singleton** | Une instance | Beans singleton Spring (par contexte), `Runtime`, enum singleton |
| **Factory / Factory Method** | Créer sans exposer la logique | `BeanFactory`, `ApplicationContext`, `FactoryBean`, `Calendar.getInstance` |
| **Abstract Factory** | Familles d'objets | `ConnectionFactory` (JMS), `DocumentBuilderFactory` |
| **Builder** | Construction pas à pas d'objets complexes | `UriComponentsBuilder`, `WebClient.builder()`, `ResponseEntity.BodyBuilder`, Lombok `@Builder` |
| **Strategy** | Algorithme interchangeable | `PlatformTransactionManager` (JPA/JTA), `PasswordEncoder` (BCrypt/Argon2), `LoadBalancer` |
| **Template Method** | Squelette avec étapes variables | `JdbcTemplate`, `RestTemplate`, `TransactionTemplate`, `AbstractController` |
| **Proxy** | Contrôle d'accès/ajout de comportement | Proxies AOP Spring (`@Transactional`, `@Cacheable`, sécurité), `FeignClient` |
| **Adapter** | Adapter une interface | `HandlerAdapter` MVC, `RowMapper`, `MessageConverter`, ACL DDD |
| **Decorator** | Ajouter des responsabilités | `HttpServletRequestWrapper`, `Collection.unmodifiableList`, filtres de gateway, `Delegating...` |
| **Observer / Pub-Sub** | Notifier des changements | `ApplicationEventPublisher`/`@EventListener`, `PropertyChangeListener`, réactif `Flux` |
| **Chain of Responsibility** | Chaîne de traitements | Chaîne de filtres servlet/Spring Security, `FilterChain`, `HandlerInterceptor` |
| **Command** | Encapsuler une requête | `Runnable`, `Callable`, jobs, `@Transactional` (conceptuellement), CQRS commands |
| **State** | Comportement selon l'état | `StatutCommande` + transitions, Spring Statemachine |
| **Repository** | Abstraction d'accès aux données | Spring Data repositories, DAO |
| **DTO / Mapper** | Transport de données / conversion | Records DTO, mappers manuels/MapStruct |
| **Circuit Breaker / Retry / Bulkhead** | Résilience | Resilience4j |
| **Saga / Outbox / CQRS** | Architecture distribuée | Voir fichier 06 |
| **Dependency Injection** | Inversion de contrôle | Spring IoC |
| **Front Controller** | Point d'entrée unique | `DispatcherServlet` |
| **MVC** | Séparation modèle/vue/contrôleur | Spring MVC |
| **DAO** | Accès données (legacy) | `JdbcTemplate`/JPA (souvent remplacé par Repository) |

Pièges : savoir dire **pourquoi** un pattern (problème résolu) et son **coût** ; ne pas placer des patterns partout (sur-ingénierie) ; en Java moderne, lambdas/records réduisent le boilerplate de certains patterns (Strategy fonctionnelle, Builder de record).

### Q26. Architecture en couches, hexagonale, clean architecture : différences.
- **En couches (layered)** : présentation → application/métier → domaine → infrastructure ; dépendances descendantes ; simple mais couplage possible au framework/DB si le domaine dépend de JPA.
- **Hexagonale (Ports & Adapters)** : le **cœur métier** (domaine + cas d'usage) ne dépend de rien d'externe ; il expose des **ports** (interfaces) entrants (cas d'usage, ex. `CreerCommandeUseCase`) et sortants (repositories, gateways) ; les **adaptateurs** (contrôleur REST, repository JPA, client HTTP, listener Kafka) implémentent ces ports. Avantages : testabilité, remplacement tech, indépendance du framework ; coût : plus de classes/mappings, parfois sur-ingénierie sur du CRUD.
- **Clean Architecture** : variante (entités, use cases, interface adapters, frameworks & drivers) avec règle de dépendance vers l'intérieur.
- **Onion** : similaire, couches concentriques.
- **Ton projet** : architecture en couches pragmatique (controller → service → repository, DTO records, mappers) ; JPA confine l'infrastructure ; on peut discuter comment évoluer vers hexagonale (isoler le domaine des entités JPA, ports), mais sans dogmatisme.
- **CQRS / Event-Driven / Microservices** : styles architecturaux (voir fichier 06).

### Q27. DDD tactique : agrégats, entités, value objects, repositories, domain events, services.
- **Ubiquitous language** : vocabulaire partagé avec les experts métier.
- **Entité** : objet avec identité (ID), cycle de vie (ex. `Commande`).
- **Value Object** : sans identité, immuable, comparé par valeur (ex. `Montant`, `Email`, `Adresse`) → en Java : records + validation dans le constructeur compact.
- **Agrégat** : groupe d'entités/value objects avec une racine (`Commande` + `LigneCommande`) ; seule la racine est accessible de l'extérieur ; invitation à la cohérence transactionnelle (une transaction = un agrégat) ; référencer les autres agrégats par ID.
- **Repository** : abstraction de chargement/sauvegarde des agrégats (un par agrégat racine).
- **Domain Service** : logique qui ne trouve pas sa place dans une entité (ex. calcul de remiseinter-agrégats).
- **Domain Event** : fait métier passé (`CommandeValidée`), publié après commit (outbox en distribué) ; découplage.
- **Anti-Corruption Layer** : isoler le domaine des modèles externes/legacy.
- Pièges : agrégats trop gros (contention, chargement) ou trop petits (invariantsinter-agrégats non protégés) ; entités anémiques (getters/setters sans comportement) vs riches ; persistance qui dicte le modèle ; événements trop détaillés (couplage) ou trop pauvres.

### Q28. Qu'est-ce qu'un ADR ? Une dette technique ? Comment la gérer ?
- **ADR (Architecture Decision Record)** : document court versionné : titre, contexte, décision, alternatives, conséquences (positives/négatives), statut (proposé/accepté/remplacé), date ; garde la mémoire des choix et facilite l'audit/onboarding. Exemple pour ton projet : « JWT court + refresh opaque haché plutôt que session serveur ».
- **Dette technique** : raccourcis pris volontairement (délai, méconnaissance) ou involontairement qui augmentent le coût futur (code dupliqué, absence de tests, `ddl-auto=update`, dépendances obsolètes, absence d'observabilité). Ce n'est pas forcément mauvaise : c'est un emprunt à rembourser.
- Gestion : rendre visible (registre/backlog, SonarQube, métriques), prioriser par impact/risque (pas tout nettoyer), allouer un budget régulier (ex. 10–20 %), prévenir par revues/qualité/ADR, dette architecturale suivie au niveau direction, rembourser avant qu'elle ne bloque (boy scout rule).
- En entretien senior : donner un exemple concret de compromis assumé et comment tu l'as documenté/suivi.

### Q29. Comment aborder une base de code legacy / un nouveau projet ? (méthode senior)
1. **Comprendre** : objectifs, utilisateurs, contraintes, architecture existante, docs/ADR, points de douleur, métriques (incidents, perf), interviews des équipes.
2. **Cartographier** : dépendances (graphe), zones à risque, couverture de tests, dette, flux de données, sécurité.
3. **Sécuriser** : tests de caractérisation autour des zones touchées, CI verte, monitoring de base, sauvegardes, feature flags.
4. **Prioriser** : quick wins vs refactoring structurel, impact/effort/risque, aligner avec le métier.
5. **Changer par petites étapes** : strangler/branch by abstraction, refactoring continu, revues, ADR pour les décisions structurantes.
6. **Mesurer** : DORA metrics (fréquence de déploiement, lead time, MTTR, taux d'échec), qualité (Sonar, couverture ciblée), fiabilité (SLO, incidents), satisfaction équipe.
7. **Documenter et transmettre** : README, runbooks, onboarding, conventions, pair programming.
8. **Éviter** : réécriture big-bang, introduction de mode sans résoudre les problèmes, « nettoyage » massif non testé, jargon.

### Q30. Questions ouvertes Java/architecture (réponses attendues).
- **Pourquoi préférer composition à héritage ?** L'héritage crée un couplage fort à la classe mère, casse l'encapsulation, difficile à faire évoluer (fragile base class) ; la composition (déléguer à un collaborateur) est plus flexible, testable, favorise l'injection et SOLID. Spring lui-même utilise la composition/proxies plutôt que l'héritage forcé.
- **Immuabilité et records : avantages ?** Thread-safe, hash stable, raisonnement simplifié, idéal pour DTO/VO, valeur par défaut ; attention aux collections internes mutables et aux performances (copies).
- **Pourquoi les interfaces partout dans Spring ?** Découplage, proxies JDK, testabilité, remplacement d'implémentations ; mais pas une obligation : Spring peut proxifier des classes via CGLIB ; en Java moderne, les interfaces restent utiles aux frontières (ports), pas forcément pour chaque classe interne.
- **Comment écrire du code testable ?** Injection par constructeur, dépendances abstraites, méthodes courtes et pures, éviter `static`/singletons cachés, horloge injectée (`Clock`), pas de `new` d'objets lourds dans le métier, séparer IO et logique.
- **Quelle différence entre erreur et exception ?** `Error` = problème grave de la JVM, non destiné à être rattrapé ; `Exception` = condition exceptionnelle applicative, gérée ou propagée.
- **Java est-il « pass-by-value » ou « pass-by-reference » ?** Toujours pass-by-value : pour un objet, la valeur passée est la copie de la **référence** → la méthode peut modifier l'objet pointé mais pas réassigner la référence de l'appelant.
- **Stack vs heap ?** Stack : cadres d'appel, variables locales/primitifs/références, par thread, LIFO, rapide, taille limitée (`-Xss`) ; heap : objets et tableaux, partagé entre threads, GC.
- **Pourquoi `main` est `public static void` ?** Point d'entrée JVM : accessible (public), appelable sans instance (static), ne retourne rien (void), reçoit les arguments (`String[]`).
- **Qu'est-ce qu'un module Java (JPMS) ?** Regroupement de packages avec dépendances explicites (`module-info.java` : `requires`, `exports`, `opens`), encapsulation forte, chargé par le module layer ; utile pour le JDK, les libraries ; Spring Boot moderne fonctionne avec le classpath par défaut, modularité JPMS rare dans les apps Spring (conflits avec réflexion/proxies).
