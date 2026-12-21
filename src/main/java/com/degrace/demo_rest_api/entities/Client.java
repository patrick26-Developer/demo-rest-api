// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Client de l'entreprise.
 * <p>
 * Table historique conservée sous le nom {@code clients}. L'email est unique (clé naturelle
 * d'identification d'un client) ; le champ {@code vip} permet de filtrer les clients privilégiés.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "clients")
public class Client extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom de famille (obligatoire)
    @Column(nullable = false, length = 100)
    private String nom;

    // Prénom (obligatoire)
    @Column(nullable = false, length = 100)
    private String prenom;

    // Email unique : identifie le client et sert de clé de recherche
    @Column(nullable = false, unique = true, length = 150)
    private String email;

    // Numéro de téléphone (facultatif)
    @Column(length = 30)
    private String telephone;

    // Adresse postale (facultative)
    @Column(length = 100)
    private String adresse;

    // Indique si le client bénéficie du statut VIP (valeur par défaut : false)
    @Column(nullable = false)
    private boolean vip = false;
}
