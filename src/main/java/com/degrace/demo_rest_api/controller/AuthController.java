// Package des contrôleurs REST
package com.degrace.demo_rest_api.controller;

import com.degrace.demo_rest_api.dto.request.ChangementMotDePasseRequest;
import com.degrace.demo_rest_api.dto.request.ConnexionRequest;
import com.degrace.demo_rest_api.dto.request.DeconnexionRequest;
import com.degrace.demo_rest_api.dto.request.InscriptionRequest;
import com.degrace.demo_rest_api.dto.request.RafraichirTokenRequest;
import com.degrace.demo_rest_api.dto.response.AuthResponse;
import com.degrace.demo_rest_api.dto.response.UtilisateurResponse;
import com.degrace.demo_rest_api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrôleur d'authentification (base : {@code /api/v1/auth}).
 * <p>
 * Inscription, connexion et rafraîchissement sont publics (autorisés dans SecurityConfig).
 * Déconnexion, profil et changement de mot de passe exigent un jeton d'accès valide.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentification", description = "Inscription, connexion, jetons JWT, profil et mot de passe")
public class AuthController {

    // Service d'authentification
    private final AuthService authService;

    /**
     * Inscription publique : crée un compte LECTEUR et connecte immédiatement l'utilisateur.
     */
    @PostMapping("/inscription")
    @Operation(summary = "Créer un compte (rôle LECTEUR) et obtenir des jetons")
    public ResponseEntity<AuthResponse> inscrire(@Valid @RequestBody InscriptionRequest requete) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.inscrire(requete));
    }

    /**
     * Connexion par email et mot de passe.
     */
    @PostMapping("/connexion")
    @Operation(summary = "Se connecter et obtenir un jeton d'accès + un jeton de rafraîchissement")
    public ResponseEntity<AuthResponse> connecter(@Valid @RequestBody ConnexionRequest requete) {
        return ResponseEntity.ok(authService.connecter(requete));
    }

    /**
     * Renouvellement du jeton d'accès à partir du jeton de rafraîchissement (avec rotation).
     */
    @PostMapping("/rafraichir")
    @Operation(summary = "Renouveler le jeton d'accès (rotation du jeton de rafraîchissement)")
    public ResponseEntity<AuthResponse> rafraichir(@Valid @RequestBody RafraichirTokenRequest requete) {
        return ResponseEntity.ok(authService.rafraichir(requete));
    }

    /**
     * Déconnexion : révoque le jeton de rafraîchissement fourni.
     */
    @PostMapping("/deconnexion")
    @Operation(summary = "Se déconnecter (révoque le jeton de rafraîchissement)")
    public ResponseEntity<Void> deconnecter(@Valid @RequestBody DeconnexionRequest requete) {
        authService.deconnecter(requete);
        return ResponseEntity.noContent().build();
    }

    /**
     * Profil complet de l'utilisateur connecté (rôles et permissions effectives).
     */
    @GetMapping("/moi")
    @Operation(summary = "Profil de l'utilisateur connecté")
    public ResponseEntity<UtilisateurResponse> profil() {
        return ResponseEntity.ok(authService.profilCourant());
    }

    /**
     * Changement de mot de passe par l'utilisateur connecté (révoque toutes ses sessions).
     */
    @PutMapping("/mot-de-passe")
    @Operation(summary = "Changer son propre mot de passe")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ChangementMotDePasseRequest requete) {
        authService.changerMotDePasse(requete);
        return ResponseEntity.noContent().build();
    }
}
