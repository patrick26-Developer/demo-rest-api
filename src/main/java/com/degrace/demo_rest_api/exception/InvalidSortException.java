// Package des exceptions
package com.degrace.demo_rest_api.exception;

/**
 * Exception levée lorsqu'un paramètre de tri (champ ou direction) est invalide ou non autorisé.
 * Traduite en HTTP 400 par {@link GlobalExceptionHandler}.
 * <p>
 * Le tri est volontairement restreint à une liste blanche de champs : cela évite les erreurs
 * Hibernate sur des propriétés inexistantes et empêche l'injection de propriétés arbitraires.
 */
public class InvalidSortException extends BusinessException {

    // Construit l'exception avec la liste des champs autorisés par exemple
    public InvalidSortException(String message) {
        super(message);
    }
}
