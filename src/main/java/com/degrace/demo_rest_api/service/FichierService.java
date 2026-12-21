// Package des services (couche métier)
package com.degrace.demo_rest_api.service;

import com.degrace.demo_rest_api.config.AppProperties;
import com.degrace.demo_rest_api.dto.filter.FichierFilter;
import com.degrace.demo_rest_api.dto.response.FichierResponse;
import com.degrace.demo_rest_api.dto.response.PageResponse;
import com.degrace.demo_rest_api.entities.Fichier;
import com.degrace.demo_rest_api.exception.BusinessException;
import com.degrace.demo_rest_api.exception.InvalidFileException;
import com.degrace.demo_rest_api.exception.ResourceNotFoundException;
import com.degrace.demo_rest_api.exception.StorageException;
import com.degrace.demo_rest_api.mapper.FichierMapper;
import com.degrace.demo_rest_api.repository.ArticleRepository;
import com.degrace.demo_rest_api.repository.FichierRepository;
import com.degrace.demo_rest_api.security.SecurityUtils;
import com.degrace.demo_rest_api.specification.FichierSpecifications;
import com.degrace.demo_rest_api.util.PageUtils;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service de stockage des fichiers (images).
 * <p>
 * Sécurité appliquée :
 * <ul>
 *   <li>liste blanche de types MIME configurée ({@code app.storage.types-autorises}) ;</li>
 *   <li>détection du type réel par lecture des premiers octets (signature binaire / « magic bytes ») :
 *       un fichier HTML ou exécutable renommé en .png est refusé ;</li>
 *   <li>nom de stockage généré (UUID + extension déduite du type réel) : aucune donnée client
 *       n'est utilisée pour construire le chemin sur disque (protection contre la traversée de répertoire) ;</li>
 *   <li>vérification que le chemin résolu reste bien dans le répertoire de stockage ;</li>
 *   <li>empreinte SHA-256 enregistrée pour contrôler l'intégrité ;</li>
 *   <li>suppression physique du fichier planifiée après commit de la transaction (pas de fichier
 *       orphelin si la transaction est annulée) ;</li>
 *   <li>compensation en cas d'échec d'enregistrement en base : le fichier écrit est supprimé.</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FichierService {

    // Liste blanche des champs de tri autorisés pour les fichiers
    private static final Map<String, String> CHAMPS_TRI = champsTri();

    // Repository des métadonnées de fichiers
    private final FichierRepository fichierRepository;

    // Repository des articles (contrôle d'utilisation d'un fichier comme image)
    private final ArticleRepository articleRepository;

    // Propriétés de stockage (répertoire, taille max, types autorisés)
    private final AppProperties proprietes;

    // Répertoire absolu normalisé où sont écrits les fichiers
    private Path repertoire;

    /**
     * Initialise le répertoire de stockage au démarrage (le crée s'il n'existe pas).
     * En cas d'échec, l'application refuse de démarrer (fail fast).
     */
    @PostConstruct
    void initialiserRepertoire() {
        try {
            this.repertoire = Paths.get(proprietes.getStorage().getRepertoire()).toAbsolutePath().normalize();
            Files.createDirectories(this.repertoire);
            log.info("Répertoire de stockage des fichiers prêt : {}", this.repertoire);
        } catch (IOException ex) {
            throw new StorageException("Impossible de créer le répertoire de stockage : " + this.repertoire, ex);
        }
    }

    /**
     * Contenu téléchargeable d'un fichier : la ressource physique et ses métadonnées.
     */
    public record ContenuFichier(Resource ressource, Fichier fichier) {
    }

    /**
     * Type détecté à partir de la signature binaire du fichier.
     */
    private record TypeDetecte(String typeContenu, String extension) {
    }

    // ============================ OPÉRATIONS MÉTIER ============================

    /**
     * Liste paginée des fichiers avec recherche (nom d'origine, type MIME) et tri sécurisé.
     */
    @Transactional(readOnly = true)
    public PageResponse<FichierResponse> lister(FichierFilter filtre, int page, int taille, List<String> tris) {
        Pageable pageable = PageUtils.construire(page, taille, tris, CHAMPS_TRI, "createdAt,desc");
        Page<Fichier> resultat = fichierRepository.findAll(FichierSpecifications.avecFiltre(filtre), pageable);
        return PageResponse.depuis(resultat, FichierMapper::toResponse);
    }

    /**
     * Construit la liste blanche ordonnée des champs de tri autorisés pour les fichiers.
     */
    private static Map<String, String> champsTri() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("id", "id");
        champs.put("nomOriginal", "nomOriginal");
        champs.put("typeContenu", "typeContenu");
        champs.put("taille", "taille");
        champs.put("createdAt", "createdAt");
        champs.put("updatedAt", "updatedAt");
        return Collections.unmodifiableMap(champs);
    }

    /**
     * Retourne les métadonnées d'un fichier.
     */
    @Transactional(readOnly = true)
    public FichierResponse obtenirMetadonnees(Long id) {
        return FichierMapper.toResponse(obtenirEntite(id));
    }

    /**
     * Retourne l'entité Fichier ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public Fichier obtenirEntite(Long id) {
        return fichierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fichier introuvable : " + id));
    }

    /**
     * Enregistre un nouveau fichier : validation, écriture disque, métadonnées en base.
     * Utilisé par l'endpoint générique d'upload et par l'upload d'image d'article.
     *
     * @param fichier fichier multipart reçu
     */
    @Transactional
    public Fichier enregistrerEntite(MultipartFile fichier) {
        // 1. Contrôles de base : présence et taille
        if (fichier == null || fichier.isEmpty()) {
            throw new InvalidFileException("Le fichier est vide ou absent.");
        }
        long tailleMax = proprietes.getStorage().getTailleMax().toBytes();
        if (fichier.getSize() > tailleMax) {
            throw new InvalidFileException("Le fichier dépasse la taille maximale autorisée de "
                    + proprietes.getStorage().getTailleMax().toMegabytes() + " Mo.");
        }

        // 2. Lecture du contenu (5 Mo maximum : chargement en mémoire acceptable)
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException ex) {
            throw new StorageException("Impossible de lire le fichier envoyé.", ex);
        }

        // 3. Détection du type réel à partir des premiers octets (jamais confiance au client)
        TypeDetecte type = detecterType(contenu);
        if (type == null) {
            throw new InvalidFileException(
                    "Type de fichier non reconnu. Seules les images JPEG, PNG, GIF et WEBP sont acceptées.");
        }
        if (!proprietes.getStorage().getTypesAutorises().contains(type.typeContenu())) {
            throw new InvalidFileException(
                    "Type de fichier non autorisé : " + type.typeContenu()
                            + ". Types autorisés : " + String.join(", ", proprietes.getStorage().getTypesAutorises()) + ".");
        }

        // 4. Nommage sûr : nom d'origine nettoyé pour l'affichage, nom de stockage aléatoire pour le disque
        String nomOriginal = nettoyerNomOriginal(fichier.getOriginalFilename(), type.extension());
        String nomStocke = UUID.randomUUID() + "." + type.extension();
        Path cible = resoudreCheminSecurise(nomStocke);

        // 5. Écriture physique du fichier
        try {
            Files.write(cible, contenu);
        } catch (IOException ex) {
            throw new StorageException("Impossible d'enregistrer le fichier sur le disque.", ex);
        }

        // 6. Enregistrement des métadonnées ; en cas d'échec, compensation : suppression du fichier écrit
        try {
            Fichier entite = new Fichier();
            entite.setNomOriginal(nomOriginal);
            entite.setNomStocke(nomStocke);
            entite.setTypeContenu(type.typeContenu());
            entite.setTaille(contenu.length);
            entite.setHashSha256(calculerSha256(contenu));
            entite.setUploadePar(SecurityUtils.utilisateurCourant()
                    .map(p -> p.email())
                    .orElse("system"));
            Fichier sauvegarde = fichierRepository.saveAndFlush(entite);
            log.info("Fichier enregistré : id={}, type={}, taille={} octets, nom={}",
                    sauvegarde.getId(), type.typeContenu(), contenu.length, nomOriginal);
            return sauvegarde;
        } catch (RuntimeException ex) {
            // Compensation : on ne laisse pas un fichier orphelin sur le disque
            supprimerPhysique(nomStocke);
            throw ex;
        }
    }

    /**
     * Construit le contenu téléchargeable d'un fichier (ressource + métadonnées).
     * Vérifie que le fichier physique existe bien et reste dans le répertoire de stockage.
     */
    public ContenuFichier construireContenu(Fichier fichier) {
        Path chemin = resoudreCheminSecurise(fichier.getNomStocke());
        if (!Files.isRegularFile(chemin)) {
            log.error("Incohérence de stockage : métadonnées présentes (fichier id={}) mais fichier physique absent : {}",
                    fichier.getId(), chemin);
            throw new StorageException("Le contenu physique du fichier est introuvable sur le serveur.");
        }
        return new ContenuFichier(new FileSystemResource(chemin), fichier);
    }

    /**
     * Supprime un fichier déposé via l'API générique, après vérification qu'il n'est pas
     * utilisé comme image d'un article.
     */
    @Transactional
    public void supprimer(Long id) {
        Fichier fichier = obtenirEntite(id);
        if (articleRepository.existsByImage_Id(id)) {
            throw new BusinessException(
                    "Impossible de supprimer ce fichier : il est utilisé comme image par un article.");
        }
        supprimerSansVerification(fichier);
    }

    /**
     * Supprime les métadonnées et planifie la suppression physique du fichier après commit.
     * Réservé aux services métier qui garantissent déjà qu'aucun article ne référence le fichier
     * (changement d'image, suppression d'image ou suppression d'article).
     */
    @Transactional
    public void supprimerSansVerification(Fichier fichier) {
        String nomStocke = fichier.getNomStocke();
        fichierRepository.delete(fichier);
        planifierSuppressionPhysique(nomStocke);
    }

    // ============================ MÉTHODES INTERNES ============================

    /**
     * Planifie la suppression physique du fichier après le commit de la transaction courante.
     * Si la transaction est annulée, le fichier reste sur le disque et les métadonnées aussi :
     * aucune incohérence n'est créée.
     */
    private void planifierSuppressionPhysique(String nomStocke) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    supprimerPhysique(nomStocke);
                }
            });
        } else {
            supprimerPhysique(nomStocke);
        }
    }

    /**
     * Supprime le fichier physique. Une erreur ici est journalisée sans faire échouer la requête
     * (le commit est déjà effectué) : une tâche de nettoyage pourra repérer les orphelins.
     */
    private void supprimerPhysique(String nomStocke) {
        try {
            Path chemin = resoudreCheminSecurise(nomStocke);
            boolean supprime = Files.deleteIfExists(chemin);
            if (supprime) {
                log.info("Fichier physique supprimé : {}", nomStocke);
            }
        } catch (IOException | StorageException ex) {
            log.error("Échec de la suppression physique du fichier {} : {}", nomStocke, ex.getMessage());
        }
    }

    /**
     * Résout le chemin d'un fichier dans le répertoire de stockage et vérifie qu'il ne peut pas
     * en sortir (défense en profondeur contre la traversée de répertoire).
     */
    private Path resoudreCheminSecurise(String nomStocke) {
        Path chemin = repertoire.resolve(nomStocke).normalize();
        if (!chemin.startsWith(repertoire)) {
            throw new StorageException("Nom de fichier invalide (tentative de sortie du répertoire de stockage).");
        }
        return chemin;
    }

    /**
     * Détecte le type MIME réel d'une image à partir de sa signature binaire (magic bytes).
     * Retourne null si la signature ne correspond à aucun format supporté.
     */
    private static TypeDetecte detecterType(byte[] octets) {
        // JPEG : FF D8 FF
        if (octets.length >= 3 && (octets[0] & 0xFF) == 0xFF && (octets[1] & 0xFF) == 0xD8 && (octets[2] & 0xFF) == 0xFF) {
            return new TypeDetecte("image/jpeg", "jpg");
        }
        // PNG : 89 50 4E 47 0D 0A 1A 0A
        if (octets.length >= 8
                && (octets[0] & 0xFF) == 0x89 && octets[1] == 0x50 && octets[2] == 0x4E && octets[3] == 0x47
                && octets[4] == 0x0D && octets[5] == 0x0A && octets[6] == 0x1A && octets[7] == 0x0A) {
            return new TypeDetecte("image/png", "png");
        }
        // GIF : "GIF87a" ou "GIF89a"
        if (octets.length >= 6 && octets[0] == 'G' && octets[1] == 'I' && octets[2] == 'F'
                && octets[3] == '8' && (octets[4] == '7' || octets[4] == '9') && octets[5] == 'a') {
            return new TypeDetecte("image/gif", "gif");
        }
        // WEBP : "RIFF" .... "WEBP"
        if (octets.length >= 12 && octets[0] == 'R' && octets[1] == 'I' && octets[2] == 'F' && octets[3] == 'F'
                && octets[8] == 'W' && octets[9] == 'E' && octets[10] == 'B' && octets[11] == 'P') {
            return new TypeDetecte("image/webp", "webp");
        }
        return null;
    }

    /**
     * Nettoie le nom d'origine fourni par le client : retire le chemin, les caractères de contrôle
     * et limite la longueur. Le résultat n'est utilisé que pour l'affichage et le téléchargement.
     */
    private static String nettoyerNomOriginal(String nomBrut, String extensionParDefaut) {
        String nom = nomBrut == null ? "" : nomBrut;
        // Suppression de tout chemin (Windows ou Unix) : on ne garde que le nom du fichier
        int separateur = Math.max(nom.lastIndexOf('/'), nom.lastIndexOf('\\'));
        if (separateur >= 0) {
            nom = nom.substring(separateur + 1);
        }
        // Suppression des caractères de contrôle (risque d'injection d'en-têtes HTTP)
        nom = nom.replaceAll("[\\p{Cntrl}]", "").trim();
        if (nom.isEmpty()) {
            nom = "fichier." + extensionParDefaut;
        }
        if (nom.length() > 200) {
            nom = nom.substring(0, 200);
        }
        return nom;
    }

    /**
     * Calcule l'empreinte SHA-256 hexadécimale d'un contenu binaire.
     */
    private static String calculerSha256(byte[] contenu) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(contenu));
        } catch (NoSuchAlgorithmException ex) {
            // SHA-256 est garanti par la spécification Java : ne peut pas arriver
            throw new IllegalStateException("Algorithme SHA-256 indisponible", ex);
        }
    }

}
