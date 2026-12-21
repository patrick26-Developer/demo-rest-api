// Package des services
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.dto.filter.ClientFilter;
import com.degrace.demo_rest_api.dto.request.ClientRequest;
import com.degrace.demo_rest_api.dto.response.ClientResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.entities.Client;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.DuplicateResourceException;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.mapper.ClientMapper;
import com.degrace.demo_rest_api.repository.ClientRepository;
import com.degrace.demo_rest_api.repository.CommandeRepository;
import com.degrace.demo_rest_api.specification.ClientSpecifications;
import com.degrace.demo_rest_api.util.PageUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service métier des clients : CRUD complet, recherche, filtre VIP, tri et pagination.
 */
@Service
@RequiredArgsConstructor
public class ClientService {

    // Liste blanche des champs de tri autorisés
    private static final Map<String, String> CHAMPS_TRI = champsTri();

    // Repository des clients
    private final ClientRepository clientRepository;

    // Repository des commandes (contrôle avant suppression d'un client)
    private final CommandeRepository commandeRepository;

    /**
     * Construit la liste blanche ordonnée des champs de tri.
     */
    private static Map<String, String> champsTri() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("id", "id");
        champs.put("nom", "nom");
        champs.put("prenom", "prenom");
        champs.put("email", "email");
        champs.put("adresse", "adresse");
        champs.put("vip", "vip");
        champs.put("createdAt", "createdAt");
        champs.put("updatedAt", "updatedAt");
        return Collections.unmodifiableMap(champs);
    }

    /**
     * Liste paginée des clients avec recherche multi-champs, filtre VIP et tri.
     */
    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> lister(ClientFilter filtre, int page, int taille, List<String> tris) {
        Pageable pageable = PageUtils.construire(page, taille, tris, CHAMPS_TRI, "nom,asc");
        Page<Client> resultat = clientRepository.findAll(ClientSpecifications.avecFiltre(filtre), pageable);
        return PageResponse.depuis(resultat, ClientMapper::toResponse);
    }

    /**
     * Retourne le détail d'un client ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public ClientResponse obtenir(Long id) {
        return ClientMapper.toResponse(charger(id));
    }

    /**
     * Crée un client après vérification de l'unicité de l'email.
     */
    @Transactional
    public ClientResponse creer(ClientRequest requete) {
        String email = requete.email().trim().toLowerCase();
        if (clientRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un client existe déjà avec l'email : " + email);
        }
        Client client = ClientMapper.toEntity(requete);
        Client sauvegarde = clientRepository.saveAndFlush(client);
        return ClientMapper.toResponse(sauvegarde);
    }

    /**
     * Modifie un client existant (contrôle d'unicité de l'email en cas de changement).
     */
    @Transactional
    public ClientResponse modifier(Long id, ClientRequest requete) {
        Client client = charger(id);
        String nouvelEmail = requete.email().trim().toLowerCase();
        if (!client.getEmail().equalsIgnoreCase(nouvelEmail)
                && clientRepository.existsByEmailIgnoreCase(nouvelEmail)) {
            throw new DuplicateResourceException("Un client existe déjà avec l'email : " + nouvelEmail);
        }
        ClientMapper.appliquer(client, requete);
        Client sauvegarde = clientRepository.saveAndFlush(client);
        return ClientMapper.toResponse(sauvegarde);
    }

    /**
     * Supprime un client après vérification qu'il ne possède aucune commande.
     */
    @Transactional
    public void supprimer(Long id) {
        Client client = charger(id);
        if (commandeRepository.existsByClient_Id(id)) {
            throw new BusinessException("Impossible de supprimer le client « " + client.getNom() + " "
                    + client.getPrenom() + " » : il possède au moins une commande.");
        }
        clientRepository.delete(client);
        clientRepository.flush();
    }

    /**
     * Charge un client ou lève une exception 404.
     */
    private Client charger(Long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + id));
    }
}
