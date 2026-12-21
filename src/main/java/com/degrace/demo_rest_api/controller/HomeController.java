// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.response.ApiInfoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée public de l'API : présente l'application et pointe vers la documentation
 * et l'endpoint de santé.
 */
@RestController
@Tag(name = "Accueil", description = "Informations générales sur l'API")
public class HomeController {

    // Nom de l'application issu de la configuration
    private final String nomApplication;

    /**
     * Injection du nom de l'application depuis application.properties.
     */
    public HomeController(@Value("${spring.application.name:demo-rest-api}") String nomApplication) {
        this.nomApplication = nomApplication;
    }

    /**
     * GET / : informations générales (public).
     */
    @GetMapping("/")
    @Operation(summary = "Informations générales sur l'API")
    public ResponseEntity<ApiInfoResponse> index() {
        return ResponseEntity.ok(new ApiInfoResponse(
                nomApplication,
                "v1",
                "API REST de référence : articles, clients, commandes, fichiers, utilisateurs et sécurité JWT/RBAC.",
                "/swagger-ui.html",
                "/actuator/health"
        ));
    }
}
