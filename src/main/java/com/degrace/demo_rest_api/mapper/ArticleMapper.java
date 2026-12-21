// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.request.ArticleRequest;
import com.degrace.demo_rest_api.dto.response.ArticleResponse;
import com.degrace.demo_rest_api.entities.Article;

/**
 * Conversion entre l'entité Article et ses DTO.
 */
public final class ArticleMapper {

    // Classe utilitaire
    private ArticleMapper() {
    }

    /**
     * Convertit une entité Article en DTO de réponse.
     * L'image étant en LAZY, cette méthode doit être appelée dans une transaction ouverte
     * (les méthodes de service sont @Transactional).
     */
    public static ArticleResponse toResponse(Article article) {
        return new ArticleResponse(
                article.getId(),
                article.getLibelle(),
                article.getDescription(),
                article.getPoids(),
                article.getPrix(),
                article.getStock(),
                article.getCategorie(),
                FichierMapper.toResponse(article.getImage()),
                article.getCreatedAt(),
                article.getUpdatedAt()
        );
    }

    /**
     * Crée une nouvelle entité Article à partir d'une requête (l'image est gérée séparément).
     */
    public static Article toEntity(ArticleRequest requete) {
        Article article = new Article();
        appliquer(article, requete);
        return article;
    }

    /**
     * Applique les champs modifiables d'une requête sur une entité existante.
     * Les champs techniques (id, image, audit, version) ne sont jamais modifiés ici.
     */
    public static void appliquer(Article article, ArticleRequest requete) {
        article.setLibelle(requete.libelle().trim());
        article.setDescription(requete.description() == null ? null : requete.description().trim());
        article.setPoids(requete.poids());
        article.setPrix(requete.prix());
        article.setStock(requete.stock());
        article.setCategorie(requete.categorie());
    }
}
