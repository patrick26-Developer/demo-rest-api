// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.util.HashSet;
import java.util.Set;

/**
 * Compte utilisateur de l'API (utilisateur, gestionnaire, administrateur...).
 * <p>
 * Un utilisateur possède un ou plusieurs rôles ({@link Role}), chaque rôle regroupant
 * un ensemble de permissions fines ({@link Permission}). Le mot de passe n'est jamais stocké
 * en clair : seul son condensé BCrypt est conservé dans {@code motDePasse}.
 * <p>
 * {@code @BatchSize} limite le problème des requêtes N+1 lors du chargement des rôles
 * pour les listes paginées (un lot de 25 utilisateurs = une requête supplémentaire).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "utilisateurs")
public class Utilisateur extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom de famille
    @Column(nullable = false, length = 100)
    private String nom;

    // Prénom
    @Column(nullable = false, length = 100)
    private String prenom;

    // Adresse email normalisée en minuscules : identifiant de connexion unique
    @Column(nullable = false, unique = true, length = 150)
    private String email;

    // Numéro de téléphone (facultatif)
    @Column(length = 30)
    private String telephone;

    // Condensé BCrypt du mot de passe (jamais exposé dans les réponses JSON)
    @Column(name = "mot_de_passe", nullable = false, length = 255)
    private String motDePasse;

    // Compte actif ou désactivé (un compte désactivé ne peut plus s'authentifier)
    @Column(nullable = false)
    private boolean actif = true;

    // Rôles attribués à l'utilisateur ; relation plusieurs-à-plusieurs via la table utilisateur_roles
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "utilisateur_roles",
            joinColumns = @JoinColumn(name = "utilisateur_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @BatchSize(size = 25)
    private Set<Role> roles = new HashSet<>();
}
