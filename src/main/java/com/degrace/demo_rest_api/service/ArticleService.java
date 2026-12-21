// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.filter.ArticleFilter;
import com.degrace.demo_rest_api.dto.request.ArticleRequest;
import com.degrace.demo_rest_api.dto.response.ArticleResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.entities.Article;
import com.degrace.demo_rest_api.entities.Fichier;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.mapper.ArticleMapper;
import com.degrace.demo_rest_api.repository.ArticleRepository;
import com.degrace.demo_rest_api.repository.CommandeRepository;
import com.degrace.demo_rest_api.specification.ArticleSpecifications;
import com.degrace.demo_rest_api.util.PageUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service métier des articles : CRUD complet, recherche/filtres/tri/pagination
 * et gestion de l'image principale.
 */
@Service
@RequiredArgsConstructor
public class ArticleService {

    // Liste blanche des champs de tri : nom exposé dans l'API → attribut de l'entité JPA
    private static final Map<String, String> CHAMPS_TRI = champsTri();

    // Repository des articles
    private final ArticleRepository articleRepository;

    // Repository des commandes (contrôle avant suppression d'un article)
    private final CommandeRepository commandeRepository;

    // Service de stockage des fichiers (images)
    private final FichierService fichierService;

    /**
     * Construit la liste blanche ordonnée des champs de tri autorisés.
     */
    private static Map<String, String> champsTri() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("id", "id");
        champs.put("libelle", "libelle");
        champs.put("prix", "prix");
        champs.put("poids", "poids");
        champs.put("stock", "stock");
        champs.put("categorie", "categorie");
        champs.put("createdAt", "createdAt");
        champs.put("updatedAt", "updatedAt");
        return Collections.unmodifiableMap(champs);
    }

    /**
     * Liste paginée des articles avec recherche plein texte, filtres et tri.
     */
    @Transactional(readOnly = true)
    public PageResponse<ArticleResponse> lister(ArticleFilter filtre, int page, int taille, List<String> tris) {
        Pageable pageable = PageUtils.construire(page, taille, tris, CHAMPS_TRI, "libelle,asc");
        Page<Article> resultat = articleRepository.findAll(ArticleSpecifications.avecFiltre(filtre), pageable);
        return PageResponse.depuis(resultat, ArticleMapper::toResponse);
    }

    /**
     * Retourne le détail d'un article (avec son image) ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public ArticleResponse obtenir(Long id) {
        return ArticleMapper.toResponse(chargerAvecImage(id));
    }

    /**
     * Crée un nouvel article.
     */
    @Transactional
    public ArticleResponse creer(ArticleRequest requete) {
        Article article = ArticleMapper.toEntity(requete);
        Article sauvegarde = articleRepository.saveAndFlush(article);
        return ArticleMapper.toResponse(sauvegarde);
    }

    /**
     * Modifie un article existant (remplacement complet des champs modifiables).
     */
    @Transactional
    public ArticleResponse modifier(Long id, ArticleRequest requete) {
        Article article = chargerAvecImage(id);
        ArticleMapper.appliquer(article, requete);
        Article sauvegarde = articleRepository.saveAndFlush(article);
        return ArticleMapper.toResponse(sauvegarde);
    }

    /**
     * Supprime un article après vérifications métier :
     * <ul>
     *   <li>refus si l'article figure dans au moins une commande (intégrité historique) ;</li>
     *   <li>suppression de l'image associée (métadonnées + fichier physique) si elle existe.</li>
     * </ul>
     */
    @Transactional
    public void supprimer(Long id) {
        Article article = chargerAvecImage(id);
        if (commandeRepository.existsByLignes_Article_Id(id)) {
            throw new BusinessException("Impossible de supprimer l'article « " + article.getLibelle()
                    + " » : il est utilisé dans une ou plusieurs commandes.");
        }
        // Détache l'image de l'article avant de supprimer le fichier (contrainte de clé étrangère)
        Fichier image = article.getImage();
        if (image != null) {
            article.setImage(null);
            articleRepository.saveAndFlush(article);
            fichierService.supprimerSansVerification(image);
        }
        articleRepository.delete(article);
        articleRepository.flush();
    }

    /**
     * Dépose (ou remplace) l'image principale d'un article.
     * L'ancienne image éventuelle est supprimée après le basculement vers la nouvelle.
     */
    @Transactional
    public ArticleResponse uploaderImage(Long id, MultipartFile fichier) {
        Article article = chargerAvecImage(id);
        Fichier ancienneImage = article.getImage();

        // Enregistrement du nouveau fichier (validation + écriture disque + métadonnées)
        Fichier nouvelleImage = fichierService.enregistrerEntite(fichier);

        // Association à l'article puis flush pour respecter la contrainte d'unicité sur image_id
        article.setImage(nouvelleImage);
        articleRepository.saveAndFlush(article);

        // Suppression de l'ancienne image (métadonnées + fichier physique après commit)
        if (ancienneImage != null) {
            fichierService.supprimerSansVerification(ancienneImage);
        }
        return ArticleMapper.toResponse(article);
    }

    /**
     * Retourne le contenu de l'image d'un article (affichage inline / téléchargement).
     */
    @Transactional(readOnly = true)
    public FichierService.ContenuFichier chargerImage(Long id) {
        Article article = chargerAvecImage(id);
        if (article.getImage() == null) {
            throw new ResourceNotFoundException("Aucune image n'est associée à l'article : " + id);
        }
        return fichierService.construireContenu(article.getImage());
    }

    /**
     * Supprime l'image d'un article (l'article reste, sans image).
     */
    @Transactional
    public void supprimerImage(Long id) {
        Article article = chargerAvecImage(id);
        Fichier image = article.getImage();
        if (image == null) {
            throw new ResourceNotFoundException("Aucune image n'est associée à l'article : " + id);
        }
        article.setImage(null);
        articleRepository.saveAndFlush(article);
        fichierService.supprimerSansVerification(image);
    }

    /**
     * Charge un article avec son image ou lève une exception 404.
     */
    private Article chargerAvecImage(Long id) {
        return articleRepository.findByIdAvecImage(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article introuvable : " + id));
    }
}
