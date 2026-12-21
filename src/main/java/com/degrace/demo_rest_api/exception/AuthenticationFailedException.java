// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception levée lors d'un échec d'authentification (identifiants incorrects, jeton de
 * rafraîchissement invalide, expiré ou révoqué, compte désactivé).
 * Traduite en HTTP 401 par {@link GlobalExceptionHandler}.
 */
public class AuthenticationFailedException extends RuntimeException {

    // Construit l'exception avec un message volontairement générique (pas de fuite d'information)
    public AuthenticationFailedException(String message) {
        super(message);
    }
}
