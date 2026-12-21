// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception levée lorsqu'une ressource demandée n'existe pas (ou plus).
 * Traduite en HTTP 404 par {@link GlobalExceptionHandler}.
 * Hérite de {@link BusinessException} pour rester dans la même famille d'exceptions métier.
 */
public class ResourceNotFoundException extends BusinessException {

    // Construit l'exception avec un message précisant le type et l'identifiant recherchés
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
