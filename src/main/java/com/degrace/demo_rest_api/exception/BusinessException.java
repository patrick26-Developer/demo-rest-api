// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception métier générique : une règle de gestion n'est pas respectée
 * (ex. stock insuffisant, transition de statut interdite, suppression impossible).
 * <p>
 * Hérite de {@link RuntimeException} (non vérifiée) pour ne pas polluer les signatures
 * de méthodes ; elle est traduite en réponse HTTP 400 par {@link GlobalExceptionHandler}.
 */
public class BusinessException extends RuntimeException {

    // Construit une exception métier avec un message destiné à l'utilisateur de l'API
    public BusinessException(String message) {
        super(message);
    }
}
