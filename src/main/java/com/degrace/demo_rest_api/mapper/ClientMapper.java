// Package des mappers
package com.degrace.demo_rest_api.mapper;

import com.degrace.demo_rest_api.dto.request.ClientRequest;
import com.degrace.demo_rest_api.dto.response.ClientResponse;
import com.degrace.demo_rest_api.entities.Client;

/**
 * Conversion entre l'entité Client et ses DTO.
 */
public final class ClientMapper {

    // Classe utilitaire
    private ClientMapper() {
    }

    /**
     * Convertit une entité Client en DTO de réponse.
     */
    public static ClientResponse toResponse(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getNom(),
                client.getPrenom(),
                client.getEmail(),
                client.getTelephone(),
                client.getAdresse(),
                client.isVip(),
                client.getCreatedAt(),
                client.getUpdatedAt()
        );
    }

    /**
     * Crée une entité Client à partir d'une requête.
     */
    public static Client toEntity(ClientRequest requete) {
        Client client = new Client();
        appliquer(client, requete);
        return client;
    }

    /**
     * Applique les champs d'une requête sur un client existant.
     * L'email est normalisé en minuscules pour garantir l'unicité insensible à la casse.
     */
    public static void appliquer(Client client, ClientRequest requete) {
        client.setNom(requete.nom().trim());
        client.setPrenom(requete.prenom().trim());
        client.setEmail(requete.email().trim().toLowerCase());
        client.setTelephone(requete.telephone() == null ? null : requete.telephone().trim());
        client.setAdresse(requete.adresse() == null ? null : requete.adresse().trim());
        client.setVip(Boolean.TRUE.equals(requete.vip()));
    }
}
