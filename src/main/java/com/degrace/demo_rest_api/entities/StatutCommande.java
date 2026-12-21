// Package des entités
package com.degrace.demo_rest_api.entities;

/**
 * Cycle de vie d'une commande.
 * <p>
 * Les transitions autorisées sont définies et contrôlées dans {@code CommandeService} :
 * EN_ATTENTE → CONFIRMEE | ANNULEE ; CONFIRMEE → EN_PREPARATION | ANNULEE ;
 * EN_PREPARATION → EXPEDIEE | ANNULEE ; EXPEDIEE → LIVREE.
 * LIVREE et ANNULEE sont des états terminaux.
 */
public enum StatutCommande {
    EN_ATTENTE,
    CONFIRMEE,
    EN_PREPARATION,
    EXPEDIEE,
    LIVREE,
    ANNULEE
}
