// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception technique liée au stockage physique des fichiers (lecture, écriture, suppression).
 * Traduite en HTTP 500 par {@link GlobalExceptionHandler} : l'utilisateur n'a pas à connaître
 * le détail de l'incident, mais l'erreur est journalisée côté serveur.
 */
public class StorageException extends RuntimeException {

    // Construit l'exception avec un message technique et la cause d'origine
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }

    // Construit l'exception avec un message technique simple
    public StorageException(String message) {
        super(message);
    }
}
