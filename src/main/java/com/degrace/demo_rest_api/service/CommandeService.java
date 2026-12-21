// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.filter.CommandeFilter;
import com.degrace.demo_rest_api.dto.request.CommandeRequest;
import com.degrace.demo_rest_api.dto.request.LigneCommandeRequest;
import com.degrace.demo_rest_api.dto.response.CommandeResponse;
import com.degrace.demo_rest_api.dto.response.CommandeSummaryResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.entities.Article;
import com.degrace.demo_rest_api.entities.Client;
import com.degrace.demo_rest_api.entities.Commande;
import com.degrace.demo_rest_api.entities.LigneCommande;
import com.degrace.demo_rest_api.entities.StatutCommande;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.mapper.CommandeMapper;
import com.degrace.demo_rest_api.repository.ArticleRepository;
import com.degrace.demo_rest_api.repository.ClientRepository;
import com.degrace.demo_rest_api.repository.CommandeRepository;
import com.degrace.demo_rest_api.specification.CommandeSpecifications;
import com.degrace.demo_rest_api.util.PageUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Service métier des commandes.
 * <p>
 * Règles de gestion garanties par ce service :
 * <ul>
 *   <li>le prix unitaire et le montant total sont calculés par le serveur (jamais fait confiance au client) ;</li>
 *   <li>le stock est vérifié et décrémenté à la création, restauré en cas d'annulation ou de suppression ;</li>
 *   <li>une commande ne peut être modifiée que tant qu'elle est au statut EN_ATTENTE ;</li>
 *   <li>les transitions de statut suivent une machine à états stricte ;</li>
 *   <li>une commande ne peut être supprimée que si elle est EN_ATTENTE ou ANNULEE.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CommandeService {

    // Liste blanche des champs de tri autorisés
    private static final Map<String, String> CHAMPS_TRI = champsTri();

    // Machine à états des statuts de commande : statut courant → statuts autorisés
    private static final Map<StatutCommande, Set<StatutCommande>> TRANSITIONS = transitions();

    // Repositories nécessaires au service
    private final CommandeRepository commandeRepository;
    private final ClientRepository clientRepository;
    private final ArticleRepository articleRepository;

    /**
     * Construit la liste blanche ordonnée des champs de tri.
     */
    private static Map<String, String> champsTri() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("id", "id");
        champs.put("reference", "reference");
        champs.put("statut", "statut");
        champs.put("dateCommande", "dateCommande");
        champs.put("montantTotal", "montantTotal");
        champs.put("createdAt", "createdAt");
        champs.put("updatedAt", "updatedAt");
        return Collections.unmodifiableMap(champs);
    }

    /**
     * Définit les transitions autorisées du cycle de vie d'une commande.
     * LIVREE et ANNULEE sont des états terminaux (aucune transition sortante).
     */
    private static Map<StatutCommande, Set<StatutCommande>> transitions() {
        Map<StatutCommande, Set<StatutCommande>> transitions = new EnumMap<>(StatutCommande.class);
        transitions.put(StatutCommande.EN_ATTENTE, EnumSet.of(StatutCommande.CONFIRMEE, StatutCommande.ANNULEE));
        transitions.put(StatutCommande.CONFIRMEE, EnumSet.of(StatutCommande.EN_PREPARATION, StatutCommande.ANNULEE));
        transitions.put(StatutCommande.EN_PREPARATION, EnumSet.of(StatutCommande.EXPEDIEE, StatutCommande.ANNULEE));
        transitions.put(StatutCommande.EXPEDIEE, EnumSet.of(StatutCommande.LIVREE));
        transitions.put(StatutCommande.LIVREE, EnumSet.noneOf(StatutCommande.class));
        transitions.put(StatutCommande.ANNULEE, EnumSet.noneOf(StatutCommande.class));
        return Collections.unmodifiableMap(transitions);
    }

    // ============================ LECTURE ============================

    /**
     * Liste paginée des commandes (résumés) avec recherche, filtres (statut, client, période) et tri.
     */
    @Transactional(readOnly = true)
    public PageResponse<CommandeSummaryResponse> lister(CommandeFilter filtre, int page, int taille, List<String> tris) {
        // Cohérence de la période demandée
        if (filtre.getDateDebut() != null && filtre.getDateFin() != null
                && filtre.getDateDebut().isAfter(filtre.getDateFin())) {
            throw new BusinessException("La date de début doit être antérieure ou égale à la date de fin.");
        }
        Pageable pageable = PageUtils.construire(page, taille, tris, CHAMPS_TRI, "dateCommande,desc");
        Page<Commande> resultat = commandeRepository.findAll(CommandeSpecifications.avecFiltre(filtre), pageable);
        return PageResponse.depuis(resultat, CommandeMapper::toSummary);
    }

    /**
     * Retourne le détail complet d'une commande (avec ses lignes).
     */
    @Transactional(readOnly = true)
    public CommandeResponse obtenir(Long id) {
        return CommandeMapper.toResponse(chargerDetaillee(id));
    }

    // ============================ CRÉATION / MODIFICATION ============================

    /**
     * Crée une commande : validation du client et des articles, contrôle et décrément du stock,
     * historisation des prix, calcul du montant et génération de la référence métier.
     */
    @Transactional
    public CommandeResponse creer(CommandeRequest requete) {
        Client client = chargerClient(requete.clientId());

        Commande commande = new Commande();
        commande.setClient(client);
        commande.setStatut(StatutCommande.EN_ATTENTE);
        commande.setDateCommande(Instant.now());

        // Référence temporaire unique (la colonne est NOT NULL + UNIQUE) en attendant l'identifiant généré
        commande.setReference("TMP-" + UUID.randomUUID());
        construireLignes(commande, requete.lignes());
        commande.recalculerMontantTotal();

        // Premier enregistrement : la base génère l'identifiant
        Commande enregistree = commandeRepository.saveAndFlush(commande);

        // Référence métier définitive à partir de l'identifiant : CMD-AAAA-NNNNNN
        int annee = enregistree.getDateCommande().atZone(ZoneOffset.UTC).getYear();
        enregistree.setReference(String.format("CMD-%d-%06d", annee, enregistree.getId()));
        enregistree = commandeRepository.saveAndFlush(enregistree);

        return CommandeMapper.toResponse(enregistree);
    }

    /**
     * Modifie une commande au statut EN_ATTENTE : restaure l'ancien stock, remplace les lignes
     * et applique éventuellement un nouveau client.
     */
    @Transactional
    public CommandeResponse modifier(Long id, CommandeRequest requete) {
        Commande commande = chargerDetaillee(id);
        if (commande.getStatut() != StatutCommande.EN_ATTENTE) {
            throw new BusinessException("Seule une commande au statut EN_ATTENTE peut être modifiée. Statut actuel : "
                    + commande.getStatut() + ".");
        }

        // 1. Restauration du stock des anciennes lignes
        restaurerStock(commande);
        // 2. Suppression des anciennes lignes (orphanRemoval = true les supprime de la base)
        commande.getLignes().clear();

        // 3. Application du nouveau client et des nouvelles lignes (avec contrôle du stock)
        commande.setClient(chargerClient(requete.clientId()));
        construireLignes(commande, requete.lignes());
        commande.recalculerMontantTotal();

        Commande enregistree = commandeRepository.saveAndFlush(commande);
        return CommandeMapper.toResponse(enregistree);
    }

    /**
     * Change le statut d'une commande en respectant la machine à états.
     * L'annulation restaure le stock des articles.
     */
    @Transactional
    public CommandeResponse changerStatut(Long id, StatutCommande nouveauStatut) {
        Commande commande = chargerDetaillee(id);
        StatutCommande statutActuel = commande.getStatut();

        if (statutActuel == nouveauStatut) {
            throw new BusinessException("La commande est déjà au statut " + nouveauStatut + ".");
        }
        Set<StatutCommande> autorises = TRANSITIONS.getOrDefault(statutActuel, Set.of());
        if (!autorises.contains(nouveauStatut)) {
            String liste = autorises.isEmpty() ? "aucune (statut terminal)" : autorises.toString();
            throw new BusinessException("Transition de statut invalide : " + statutActuel + " → " + nouveauStatut
                    + ". Transitions autorisées depuis " + statutActuel + " : " + liste + ".");
        }

        // L'annulation libère les quantités réservées
        if (nouveauStatut == StatutCommande.ANNULEE) {
            restaurerStock(commande);
        }
        commande.setStatut(nouveauStatut);
        Commande enregistree = commandeRepository.saveAndFlush(commande);
        return CommandeMapper.toResponse(enregistree);
    }

    /**
     * Supprime une commande :
     * <ul>
     *   <li>EN_ATTENTE : le stock réservé est restauré puis la commande est supprimée ;</li>
     *   <li>ANNULEE : le stock a déjà été restauré, la commande est supprimée ;</li>
     *   <li>autres statuts : suppression refusée (historique commercial).</li>
     * </ul>
     */
    @Transactional
    public void supprimer(Long id) {
        Commande commande = chargerDetaillee(id);
        if (commande.getStatut() == StatutCommande.EN_ATTENTE) {
            restaurerStock(commande);
        } else if (commande.getStatut() != StatutCommande.ANNULEE) {
            throw new BusinessException("Seule une commande EN_ATTENTE ou ANNULEE peut être supprimée. Statut actuel : "
                    + commande.getStatut() + ".");
        }
        commandeRepository.delete(commande);
        commandeRepository.flush();
    }

    // ============================ MÉTHODES INTERNES ============================

    /**
     * Charge une commande complète (client, lignes, articles) ou lève une exception 404.
     */
    private Commande chargerDetaillee(Long id) {
        return commandeRepository.findDetailleeParId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + id));
    }

    /**
     * Charge un client ou lève une exception 404.
     */
    private Client chargerClient(Long clientId) {
        return clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + clientId));
    }

    /**
     * Valide les lignes demandées, contrôle le stock, le décrémente et ajoute les lignes à la commande.
     * Le prix unitaire est copié depuis l'article (historisation) : le client ne le fournit jamais.
     */
    private void construireLignes(Commande commande, List<LigneCommandeRequest> lignesRequete) {
        Set<Long> articlesVus = new HashSet<>();

        for (LigneCommandeRequest ligneRequete : lignesRequete) {
            // Un même article ne doit apparaître qu'une seule fois (contrôle de stock fiable et lisible)
            if (!articlesVus.add(ligneRequete.articleId())) {
                throw new BusinessException("L'article " + ligneRequete.articleId()
                        + " apparaît plusieurs fois dans les lignes de la commande. Regroupez les quantités.");
            }

            Article article = articleRepository.findById(ligneRequete.articleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Article introuvable : " + ligneRequete.articleId()));

            int quantite = ligneRequete.quantite();
            if (article.getStock() < quantite) {
                throw new BusinessException("Stock insuffisant pour l'article « " + article.getLibelle()
                        + " » : quantité demandée = " + quantite + ", stock disponible = " + article.getStock() + ".");
            }

            // Réservation du stock
            article.setStock(article.getStock() - quantite);

            // Création de la ligne avec le prix courant de l'article
            LigneCommande ligne = new LigneCommande();
            ligne.setArticle(article);
            ligne.setQuantite(quantite);
            ligne.setPrixUnitaire(article.getPrix());
            commande.ajouterLigne(ligne);
        }
    }

    /**
     * Restaure le stock des articles pour toutes les lignes d'une commande.
     * Les lignes et leurs articles doivent être chargés (findDetailleeParId).
     */
    private void restaurerStock(Commande commande) {
        for (LigneCommande ligne : commande.getLignes()) {
            Article article = ligne.getArticle();
            article.setStock(article.getStock() + ligne.getQuantite());
        }
    }
}
