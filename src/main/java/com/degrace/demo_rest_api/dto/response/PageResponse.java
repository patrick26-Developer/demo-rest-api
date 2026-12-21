// Package des DTO de réponse (objets renvoyés au client HTTP)
package com.degrace.demo_rest_api.dto.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Enveloppe de pagination stable et indépendante de Spring Data.
 * <p>
 * Pourquoi ne pas renvoyer directement {@code Page<T>} de Spring Data ? Parce que sa
 * sérialisation JSON change selon les versions et expose des champs internes inutiles
 * (pageable, sort, etc.). Ce record fige le contrat d'API et facilite les évolutions.
 *
 * @param contenu         éléments de la page courante
 * @param page            numéro de page (commence à 0)
 * @param taille          taille demandée de la page
 * @param totalElements   nombre total d'éléments correspondant aux critères
 * @param totalPages      nombre total de pages
 * @param premiere        vrai s'il s'agit de la première page
 * @param derniere        vrai s'il s'agit de la dernière page
 * @param nombreElements  nombre d'éléments effectivement présents dans cette page
 * @param vide            vrai si la page ne contient aucun élément
 */
public record PageResponse<T>(
        List<T> contenu,
        int page,
        int taille,
        long totalElements,
        int totalPages,
        boolean premiere,
        boolean derniere,
        int nombreElements,
        boolean vide
) {

    /**
     * Convertit une {@link Page} d'entités en {@code PageResponse} de DTO en appliquant
     * la fonction de mapping fournie à chaque élément.
     */
    public static <E, R> PageResponse<R> depuis(Page<E> page, Function<E, R> mapper) {
        List<R> contenu = page.getContent().stream().map(mapper).toList();
        return new PageResponse<>(
                contenu,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast(),
                page.getNumberOfElements(),
                page.isEmpty()
        );
    }
}
