// Package des entités JPA (classes persistées telles quelles en base de données)
package com.degrace.demo_rest_api.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Classe mère de toutes les entités métier.
 * <p>
 * Elle centralise les champs techniques communs :
 * <ul>
 *   <li>{@code createdAt} / {@code updatedAt} : traçabilité temporelle (audit) ;</li>
 *   <li>{@code createdBy} / {@code lastModifiedBy} : traçabilité de l'auteur (email ou "system") ;</li>
 *   <li>{@code version} : verrouillage optimiste pour éviter qu'une mise à jour concurrente
 *       n'écrase silencieusement les modifications d'un autre utilisateur.</li>
 * </ul>
 * {@code @MappedSuperclass} signifie que ces colonnes sont ajoutées aux tables des classes filles,
 * sans créer de table propre pour cette classe abstraite.
 */
@Getter
@Setter
@MappedSuperclass
// Active l'écouteur Spring Data qui remplit automatiquement les champs d'audit
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    // Date et heure de création (remplie une seule fois par Spring Data Auditing)
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Date et heure de la dernière modification (mise à jour à chaque sauvegarde)
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // Auteur de la création (renseigné par AuditorAware : email de l'utilisateur connecté ou "system")
    @CreatedBy
    @Column(name = "created_by", updatable = false, length = 150)
    private String createdBy;

    // Auteur de la dernière modification
    @LastModifiedBy
    @Column(name = "last_modified_by", length = 150)
    private String lastModifiedBy;

    // Numéro de version incrémenté par Hibernate à chaque mise à jour (verrouillage optimiste)
    @Version
    @Column(name = "version", nullable = false)
    private Long version;
}
