// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception levée lorsqu'un fichier envoyé est invalide : vide, trop volumineux,
 * type non autorisé, ou contenu ne correspondant pas au type déclaré.
 * Traduite en HTTP 400 par {@link GlobalExceptionHandler}.
 */
public class InvalidFileException extends BusinessException {

    // Construit l'exception avec un message expliquant pourquoi le fichier est refusé
    public InvalidFileException(String message) {
        super(message);
    }
}
