// Package des exceptions
package com.degrace.demo_rest_api.exception;

// Filtre de traçabilité : fournit la clé MDC contenant l'identifiant de requête
import com.degrace.demo_rest_api.config.RequestIdFilter;
// Messages / paramètres de requête mal formés ou manquants
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
// Accès refusé (règles @PreAuthorize non satisfaites)
import org.springframework.security.access.AccessDeniedException;
// Erreurs de validation d'un corps JSON (@Valid sur @RequestBody)
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
// Représentation standard d'une erreur HTTP (RFC 9457)
import org.springframework.http.ProblemDetail;
// Exceptions de conflit de données / de concurrence
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
// Sérialisation JSON impossible à lire
import org.springframework.http.converter.HttpMessageNotReadableException;
// Validation des paramètres de méthode (@RequestParam, @PathVariable...)
import org.springframework.web.bind.MethodArgumentNotValidException;
// Méthode HTTP non supportée / média non supporté
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
// Exceptions liées aux paramètres de requête
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
// Fichiers multipart (upload)
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
// Erreurs de conversion de type / validation de paramètres de contrôleur
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
// Ressource statique introuvable (chemin inconnu)
import org.springframework.web.servlet.resource.NoResourceFoundException;
// Toutes les réponses d'erreur de l'API passent par ce gestionnaire central
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gestionnaire central des exceptions de l'API.
 * <p>
 * Toutes les erreurs (métier, validation, sécurité, technique) sont converties en
 * {@link ProblemDetail} conforme à la RFC 9457, avec un format JSON unique :
 * <pre>{@code
 * {
 *   "type": "about:blank",
 *   "title": "Ressource introuvable",
 *   "status": 404,
 *   "detail": "Article introuvable : id=42",
 *   "instance": "/api/v1/articles/42",
 *   "code": "RESSOURCE_INTROUVABLE",
 *   "timestamp": "2026-01-15T10:15:30Z",
 *   "requestId": "3f2c1b0a-...",
 *   "erreurs": { "email": "L'adresse e-mail est invalide" }
 * }
 * }</pre>
 * Le champ {@code code} est un code fonctionnel stable (à utiliser par les clients plutôt que
 * le texte {@code detail}, destiné aux humains) ; {@code requestId} permet de retrouver la
 * requête dans les journaux ; {@code erreurs} n'est présent que pour les erreurs de validation.
 * <p>
 * Règle de sécurité : aucune trace d'exécution ni message technique interne n'est renvoyé
 * au client pour les erreurs 500 ; le détail est journalisé côté serveur avec le {@code requestId}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // =========================================================================================
    // Exceptions métier et fonctionnelles (4xx)
    // =========================================================================================

    /**
     * Ressource demandée inexistante -> 404 Not Found.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail gererRessourceIntrouvable(ResourceNotFoundException ex, HttpServletRequest requete) {
        return construire(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE", "Ressource introuvable",
                ex.getMessage(), requete, null);
    }

    /**
     * Doublon (email déjà pris, référence déjà utilisée...) -> 409 Conflict.
     */
    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail gererDoublon(DuplicateResourceException ex, HttpServletRequest requete) {
        // Le doublon est souvent lié à une course entre deux requêtes : on journalise sans trace
        log.warn("Conflit de doublon sur {} {} : {}", requete.getMethod(), requete.getRequestURI(), ex.getMessage());
        return construire(HttpStatus.CONFLICT, "RESSOURCE_EN_DOUBLE", "Ressource en double",
                ex.getMessage(), requete, null);
    }

    /**
     * Paramètre de tri invalide ou champ non autorisé -> 400 Bad Request.
     * Déclaré avant BusinessException (dont il hérite) pour un code fonctionnel distinct.
     */
    @ExceptionHandler(InvalidSortException.class)
    public ProblemDetail gererTriInvalide(InvalidSortException ex, HttpServletRequest requete) {
        return construire(HttpStatus.BAD_REQUEST, "TRI_INVALIDE", "Paramètre de tri invalide",
                ex.getMessage(), requete, null);
    }

    /**
     * Règle métier non respectée (stock insuffisant, transition interdite, fichier refusé...) -> 400.
     */
    @ExceptionHandler(BusinessException.class)
    public ProblemDetail gererRegleMetier(BusinessException ex, HttpServletRequest requete) {
        return construire(HttpStatus.BAD_REQUEST, "REGLE_METIER_NON_RESPECTEE", "Règle métier non respectée",
                ex.getMessage(), requete, null);
    }

    /**
     * Échec d'authentification (identifiants incorrects, refresh token invalide...) -> 401.
     */
    @ExceptionHandler(AuthenticationFailedException.class)
    public ProblemDetail gererAuthentification(AuthenticationFailedException ex, HttpServletRequest requete) {
        // Journalisé en avertissement (sans le secret) pour détecter les tentatives suspectes
        log.warn("Échec d'authentification sur {} {} : {}", requete.getMethod(), requete.getRequestURI(), ex.getMessage());
        return construire(HttpStatus.UNAUTHORIZED, "AUTHENTIFICATION_ECHOUEE", "Échec de l'authentification",
                ex.getMessage(), requete, null);
    }

    /**
     * Accès refusé par une règle {@code @PreAuthorize} -> 403 Forbidden.
     * (Les 401/403 produits par la chaîne de filtres sont gérés par les handlers Spring Security.)
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail gererAccesRefuse(AccessDeniedException ex, HttpServletRequest requete) {
        return construire(HttpStatus.FORBIDDEN, "ACCES_REFUSE", "Accès refusé",
                "Vous n'avez pas les droits nécessaires pour effectuer cette opération.", requete, null);
    }

    // =========================================================================================
    // Erreurs de validation et de format des requêtes (400 / 413)
    // =========================================================================================

    /**
     * Corps JSON invalide (@Valid sur @RequestBody) -> 400 avec la carte des champs en erreur.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail gererValidationCorps(MethodArgumentNotValidException ex, HttpServletRequest requete) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        // Erreurs rattachées à un champ précis (ex. "email": "L'adresse e-mail est invalide")
        ex.getBindingResult().getFieldErrors().forEach(e ->
                ajouterErreur(erreurs, e.getField(), e.getDefaultMessage()));
        // Erreurs globales (contraintes de classe) rangées sous la clé "_global"
        ex.getBindingResult().getGlobalErrors().forEach(e ->
                ajouterErreur(erreurs, "_global", e.getDefaultMessage()));
        return construire(HttpStatus.BAD_REQUEST, "VALIDATION_ECHOUEE", "Données invalides",
                "Un ou plusieurs champs de la requête sont invalides.", requete, erreurs);
    }

    /**
     * Liaison de paramètres de requête en erreur (formulaire, query string liée à un objet) -> 400.
     */
    @ExceptionHandler(BindException.class)
    public ProblemDetail gererLiaisonParametres(BindException ex, HttpServletRequest requete) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        ex.getFieldErrors().forEach(e -> ajouterErreur(erreurs, e.getField(), e.getDefaultMessage()));
        ex.getGlobalErrors().forEach(e -> ajouterErreur(erreurs, "_global", e.getDefaultMessage()));
        return construire(HttpStatus.BAD_REQUEST, "VALIDATION_ECHOUEE", "Données invalides",
                "Un ou plusieurs paramètres de la requête sont invalides.", requete, erreurs);
    }

    /**
     * Contraintes de validation sur des paramètres simples (@RequestParam, @PathVariable) -> 400.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail gererViolationsContraintes(ConstraintViolationException ex, HttpServletRequest requete) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            // Le chemin peut contenir le nom de la méthode ("rechercher.page") : on garde la fin
            String chemin = violation.getPropertyPath().toString();
            String champ = chemin.contains(".") ? chemin.substring(chemin.lastIndexOf('.') + 1) : chemin;
            ajouterErreur(erreurs, champ.isBlank() ? "_global" : champ, violation.getMessage());
        }
        return construire(HttpStatus.BAD_REQUEST, "VALIDATION_ECHOUEE", "Données invalides",
                "Un ou plusieurs paramètres de la requête sont invalides.", requete, erreurs);
    }

    /**
     * Validation intégrée des paramètres de contrôleur (Spring 6.1+ / 7) -> 400.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail gererValidationMethode(HandlerMethodValidationException ex, HttpServletRequest requete) {
        Map<String, String> erreurs = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(resultat -> {
            // Nom du paramètre de la méthode (ex. "page", "sort") ou "parametre" par défaut
            String nom = resultat.getMethodParameter().getParameterName();
            String champ = (nom == null || nom.isBlank()) ? "parametre" : nom;
            resultat.getResolvableErrors().forEach(e ->
                    ajouterErreur(erreurs, champ, e.getDefaultMessage()));
        });
        // Contraintes portant sur la combinaison de plusieurs paramètres
        ex.getCrossParameterValidationResults().forEach(e ->
                ajouterErreur(erreurs, "_global", e.getDefaultMessage()));
        return construire(HttpStatus.BAD_REQUEST, "VALIDATION_ECHOUEE", "Données invalides",
                "Un ou plusieurs paramètres de la requête sont invalides.", requete, erreurs);
    }

    /**
     * Paramètre de requête converti dans le mauvais type (ex. id non numérique) -> 400.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail gererMauvaisType(MethodArgumentTypeMismatchException ex, HttpServletRequest requete) {
        String typeAttendu = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "attendu";
        String detail = "Le paramètre '" + ex.getName() + "' possède une valeur invalide (type attendu : "
                + typeAttendu + ").";
        return construire(HttpStatus.BAD_REQUEST, "PARAMETRE_INVALIDE", "Paramètre invalide",
                detail, requete, null);
    }

    /**
     * Paramètre de requête obligatoire absent -> 400.
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ProblemDetail gererParametreManquant(MissingServletRequestParameterException ex,
                                                 HttpServletRequest requete) {
        String detail = "Le paramètre de requête obligatoire '" + ex.getParameterName() + "' est manquant.";
        return construire(HttpStatus.BAD_REQUEST, "PARAMETRE_MANQUANT", "Paramètre manquant",
                detail, requete, null);
    }

    /**
     * Partie multipart obligatoire absente (ex. champ "fichier" manquant) -> 400.
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ProblemDetail gererPartieManquante(MissingServletRequestPartException ex,
                                               HttpServletRequest requete) {
        String detail = "La partie '" + ex.getRequestPartName() + "' est obligatoire dans la requête multipart.";
        return construire(HttpStatus.BAD_REQUEST, "PARTIE_MANQUANTE", "Élément manquant",
                detail, requete, null);
    }

    /**
     * Corps de requête absent ou JSON mal formé (syntaxe, type, enum inconnu) -> 400.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail gererCorpsIllisible(HttpMessageNotReadableException ex, HttpServletRequest requete) {
        // Le message interne peut contenir des noms de classes : journalisé en debug seulement
        log.debug("Corps de requête illisible sur {} {} : {}", requete.getMethod(), requete.getRequestURI(),
                ex.getMessage());
        return construire(HttpStatus.BAD_REQUEST, "CORPS_REQUETE_INVALIDE", "Corps de requête invalide",
                "Le corps de la requête est absent ou mal formé (JSON invalide ou valeur non reconnue).",
                requete, null);
    }

    /**
     * Fichier dépassant la taille maximale autorisée par la configuration multipart -> 413.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail gererFichierTropVolumineux(MaxUploadSizeExceededException ex,
                                                     HttpServletRequest requete) {
        String detail = "Le fichier envoyé dépasse la taille maximale autorisée.";
        return construire(HttpStatus.CONTENT_TOO_LARGE, "FICHIER_TROP_VOLUMINEUX", "Fichier trop volumineux",
                detail, requete, null);
    }

    /**
     * Requête multipart mal formée (frontière absente, flux interrompu...) -> 400.
     */
    @ExceptionHandler(MultipartException.class)
    public ProblemDetail gererMultipartInvalide(MultipartException ex, HttpServletRequest requete) {
        log.debug("Requête multipart invalide sur {} {} : {}", requete.getMethod(), requete.getRequestURI(),
                ex.getMessage());
        return construire(HttpStatus.BAD_REQUEST, "MULTIPART_INVALIDE", "Requête multipart invalide",
                "La requête multipart est mal formée ou le fichier n'a pas pu être lu.", requete, null);
    }

    // =========================================================================================
    // Erreurs de protocole HTTP (404, 405, 415)
    // =========================================================================================

    /**
     * Méthode HTTP non supportée par l'endpoint (ex. PATCH sur /articles) -> 405.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ProblemDetail gererMethodeNonSupporte(HttpRequestMethodNotSupportedException ex,
                                                 HttpServletRequest requete,
                                                 HttpServletResponse reponse) {
        String detail = "La méthode HTTP " + ex.getMethod() + " n'est pas supportée pour cette ressource.";
        ProblemDetail probleme = construire(HttpStatus.METHOD_NOT_ALLOWED, "METHODE_NON_SUPPORTEE",
                "Méthode HTTP non supportée", detail, requete, null);
        if (ex.getSupportedMethods() != null) {
            // Indique au client les méthodes réellement disponibles
            probleme.setProperty("methodesAutorisees", ex.getSupportedMethods());
            // La RFC 9110 impose l'en-tête Allow sur une réponse 405 : on le pose explicitement,
            // car un @ExceptionHandler court-circuite le résolveur par défaut de Spring qui l'ajoutait.
            reponse.setHeader(HttpHeaders.ALLOW, String.join(", ", ex.getSupportedMethods()));
        }
        return probleme;
    }

    /**
     * Type de contenu de la requête non supporté (ex. XML envoyé à un endpoint JSON) -> 415.
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ProblemDetail gererMediaTypeNonSupporte(HttpMediaTypeNotSupportedException ex,
                                                   HttpServletRequest requete) {
        String detail = "Le type de contenu de la requête n'est pas supporté. Utilisez application/json.";
        return construire(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TYPE_MEDIA_NON_SUPPORTE",
                "Type de média non supporté", detail, requete, null);
    }

    /**
     * Chemin d'URL inconnu ou ressource statique introuvable -> 404.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail gererCheminInconnu(NoResourceFoundException ex, HttpServletRequest requete) {
        String detail = "Aucune ressource n'existe pour le chemin '" + requete.getRequestURI() + "'.";
        return construire(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE", "Ressource introuvable",
                detail, requete, null);
    }

    // =========================================================================================
    // Conflits de données et de concurrence (409)
    // =========================================================================================

    /**
     * Violation d'une contrainte de base de données (unicité, clé étrangère, NOT NULL...) -> 409.
     * Filet de sécurité si une contrainte n'a pas été vérifiée en amont par le service.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail gererViolationIntegrite(DataIntegrityViolationException ex,
                                                 HttpServletRequest requete) {
        log.warn("Violation d'intégrité sur {} {} : {}", requete.getMethod(), requete.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        return construire(HttpStatus.CONFLICT, "CONFLIT_DONNEES", "Conflit de données",
                "L'opération entre en conflit avec une contrainte d'intégrité des données "
                        + "(valeur déjà utilisée ou ressource encore référencée).", requete, null);
    }

    /**
     * Modification concurrente d'une même ressource (verrou optimiste @Version) -> 409.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail gererConflitConcurrence(OptimisticLockingFailureException ex,
                                                 HttpServletRequest requete) {
        log.warn("Conflit de concurrence sur {} {} : {}", requete.getMethod(), requete.getRequestURI(),
                ex.getMessage());
        return construire(HttpStatus.CONFLICT, "CONFLIT_CONCURRENCE", "Conflit de concurrence",
                "La ressource a été modifiée par une autre requête. Rechargez les données puis réessayez.",
                requete, null);
    }

    // =========================================================================================
    // Erreurs techniques (500)
    // =========================================================================================

    /**
     * Incident du stockage physique des fichiers -> 500 sans divulgation du chemin interne.
     */
    @ExceptionHandler(StorageException.class)
    public ProblemDetail gererErreurStockage(StorageException ex, HttpServletRequest requete) {
        log.error("Erreur de stockage sur {} {} : {}", requete.getMethod(), requete.getRequestURI(),
                ex.getMessage(), ex);
        return construire(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_STOCKAGE", "Erreur de stockage",
                "Une erreur interne est survenue lors de la manipulation du fichier. "
                        + "Veuillez réessayer ou contacter l'administrateur.", requete, null);
    }

    /**
     * Filet de sécurité : toute exception non prévue -> 500 avec un message générique.
     * Le détail complet (pile d'appels) reste dans les journaux serveur, corrélé par requestId.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail gererErreurInattendue(Exception ex, HttpServletRequest requete) {
        log.error("Erreur interne non gérée sur {} {} [requestId={}]", requete.getMethod(),
                requete.getRequestURI(), MDC.get(RequestIdFilter.MDC_CLE), ex);
        return construire(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE", "Erreur interne du serveur",
                "Une erreur interne est survenue. Veuillez réessayer ultérieurement ou communiquer "
                        + "l'identifiant de requête au support.", requete, null);
    }

    // =========================================================================================
    // Fabrique commune des réponses d'erreur
    // =========================================================================================

    /**
     * Construit un {@link ProblemDetail} homogène pour tous les handlers.
     *
     * @param statut   code HTTP à renvoyer
     * @param code     code fonctionnel stable (ex. RESSOURCE_INTROUVABLE)
     * @param titre    titre court et lisible
     * @param detail   explication destinée à l'utilisateur
     * @param requete  requête d'origine (pour l'URI et l'identifiant de corrélation)
     * @param erreurs  carte champ -> message (uniquement pour les erreurs de validation, sinon null)
     */
    private ProblemDetail construire(HttpStatus statut, String code, String titre, String detail,
                                     HttpServletRequest requete, Map<String, String> erreurs) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, detail);
        // Type explicite "about:blank" (RFC 9457) : sans cela, Spring 7 / Jackson 3 omet le champ
        // lorsqu'il vaut null, ce qui rendrait le format d'erreur incohérent avec SecurityErrorWriter.
        probleme.setType(URI.create("about:blank"));
        probleme.setTitle(titre);
        // URI de la requête concernée, comme recommandé par la RFC 9457
        probleme.setInstance(URI.create(requete.getRequestURI()));
        // Extensions personnalisées : code stable, horodatage et identifiant de corrélation
        probleme.setProperty("code", code);
        probleme.setProperty("timestamp", Instant.now());
        probleme.setProperty("requestId", MDC.get(RequestIdFilter.MDC_CLE));
        if (erreurs != null && !erreurs.isEmpty()) {
            probleme.setProperty("erreurs", erreurs);
        }
        return probleme;
    }

    /**
     * Ajoute un message d'erreur pour un champ ; plusieurs contraintes sur le même champ
     * sont concaténées pour ne rien perdre de l'information.
     */
    private void ajouterErreur(Map<String, String> erreurs, String champ, String message) {
        String texte = (message == null || message.isBlank()) ? "Valeur invalide" : message;
        erreurs.merge(champ, texte, (existant, nouveau) -> existant + " ; " + nouveau);
    }
}
