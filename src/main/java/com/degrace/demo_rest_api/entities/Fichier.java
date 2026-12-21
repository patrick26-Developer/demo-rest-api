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
 * Métadonnées d'un fichier stocké sur le disque (image).
 * <p>
 * Le contenu binaire n'est jamais stocké en base : seules les métadonnées le sont.
 * Le fichier physique est nommé avec un UUID ({@code nomStocke}) afin d'éviter toute
 * collision et toute attaque par traversée de répertoire ; le nom d'origine
 * ({@code nomOriginal}) n'est conservé que pour l'affichage et le téléchargement.
 * {@code hashSha256} permet de vérifier l'intégrité du contenu.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "fichiers")
public class Fichier extends BaseEntity {

    // Clé primaire générée par la base
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom fourni par l'utilisateur (nettoyé), utilisé pour Content-Disposition
    @Column(name = "nom_original", nullable = false, length = 255)
    private String nomOriginal;

    // Nom réel sur le disque : UUID + extension déduite du type réel (jamais du nom client)
    @Column(name = "nom_stocke", nullable = false, unique = true, length = 100)
    private String nomStocke;

    // Type MIME détecté à partir du contenu binaire (pas de l'en-tête déclaré par le client)
    @Column(name = "type_contenu", nullable = false, length = 100)
    private String typeContenu;

    // Taille du fichier en octets
    @Column(nullable = false)
    private long taille;

    // Empreinte SHA-256 du contenu (hexadécimal, 64 caractères) pour le contrôle d'intégrité
    @Column(name = "hash_sha256", nullable = false, length = 64)
    private String hashSha256;

    // Email de l'utilisateur ayant déposé le fichier
    @Column(name = "uploade_par", length = 150)
    private String uploadePar;
}
