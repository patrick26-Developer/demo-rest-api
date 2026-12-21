// Package des entités
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Commande passée par un client.
 * <p>
 * Une commande possède une référence métier unique ({@code CMD-AAAA-NNNNNN}), un statut
 * (voir {@link StatutCommande}), une date et un montant total recalculé à partir de ses lignes.
 * Les lignes sont la propriété exclusive de la commande : {@code cascade = ALL} et
 * {@code orphanRemoval = true} garantissent leur persistance et leur suppression avec la commande.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "commandes")
public class Commande extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Référence métier lisible et unique (ex. CMD-2026-000001), générée après l'insertion
    // (longueur 40 pour accueillir une référence temporaire unique avant l'obtention de l'identifiant)
    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    // Client ayant passé la commande (plusieurs commandes pour un même client)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    // Statut courant de la commande dans son cycle de vie
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutCommande statut = StatutCommande.EN_ATTENTE;

    // Date et heure de création de la commande
    @Column(name = "date_commande", nullable = false)
    private Instant dateCommande;

    // Montant total de la commande (somme des quantités × prix unitaires historisés)
    @Column(name = "montant_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantTotal = BigDecimal.ZERO;

    // Lignes de la commande ; la clé étrangère est portée par LigneCommande.commande
    @OneToMany(mappedBy = "commande", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LigneCommande> lignes = new ArrayList<>();

    /**
     * Ajoute une ligne à la commande en maintenant les DEUX côtés de la relation cohérents
     * (la liste en mémoire et la clé étrangère de la ligne).
     */
    public void ajouterLigne(LigneCommande ligne) {
        lignes.add(ligne);
        ligne.setCommande(this);
    }

    /**
     * Retire une ligne de la commande (orphanRemoval la supprimera de la base).
     */
    public void retirerLigne(LigneCommande ligne) {
        lignes.remove(ligne);
        ligne.setCommande(null);
    }

    /**
     * Recalcule le montant total à partir des lignes courantes.
     * Méthode système : le montant n'est jamais accepté depuis le client HTTP.
     */
    public void recalculerMontantTotal() {
        this.montantTotal = lignes.stream()
                .map(ligne -> ligne.getPrixUnitaire().multiply(BigDecimal.valueOf(ligne.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
