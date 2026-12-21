// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception levée lorsqu'une ressource en doublon violerait une contrainte d'unicité
 * (ex. email déjà utilisé par un client ou un utilisateur).
 * Traduite en HTTP 409 Conflict par {@link GlobalExceptionHandler}.
 */
public class DuplicateResourceException extends BusinessException {

    // Construit l'exception avec un message expliquant quel champ est déjà utilisé
    public DuplicateResourceException(String message) {
        super(message);
    }
}
