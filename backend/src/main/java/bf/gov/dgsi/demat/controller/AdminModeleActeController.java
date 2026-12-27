package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.DroitsAdministration;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleActeService;
import bf.gov.dgsi.demat.service.ModeleDocumentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

/** Le document délivré par une procédure. Choisi par l'administrateur de l'organisation ou le manager. */
@RestController
@RequestMapping("/admin/procedures/{code}/modele-acte")
@PreAuthorize("@droits.voirProcedure(#code)")
public class AdminModeleActeController {

    private static final String MODIFIER = "@droits.administrerProcedure(#code) or @droits.configurerProcedure(#code)";

    private final ModeleActeService service;
    private final ModeleDocumentService documents;
    private final DroitsAdministration droits;

    public AdminModeleActeController(ModeleActeService service, ModeleDocumentService documents,
                                     DroitsAdministration droits) {
        this.service = service;
        this.documents = documents;
        this.droits = droits;
    }

    @GetMapping
    public ModeleActeService.Vue consulter(@PathVariable String code) {
        return service.consulter(code);
    }

    @PreAuthorize(MODIFIER)
    @PutMapping
    public ModeleActeService.Vue enregistrer(@PathVariable String code,
                                             @RequestBody ModeleActeService.Modification demande,
                                             Authentication authentication, HttpServletRequest http) {
        return service.enregistrer(code, demande, auteur(authentication, http));
    }

    /**
     * « Créer le modèle » : page vide, copie d'un modèle de la bibliothèque ou fichier Word importé.
     * Le fichier créé est propre à la procédure et lui est lié aussitôt.
     */
    @PreAuthorize(MODIFIER)
    @PostMapping(value = "/creer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ModeleActeService.Vue creer(@PathVariable String code, @RequestParam String source,
                                       @RequestParam(required = false) String nom,
                                       @RequestParam(required = false) UUID modeleSourceId,
                                       @RequestParam(value = "file", required = false) MultipartFile fichier,
                                       Authentication authentication, HttpServletRequest http) throws IOException {
        ModeleDocumentService.Source depart;
        try {
            depart = ModeleDocumentService.Source.valueOf(source.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Choisissez : page vide, copie d'un modèle ou import d'un fichier Word.");
        }
        if (depart == ModeleDocumentService.Source.COPIE && modeleSourceId != null
                && !droits.utiliserModeles(documents.organisationDe(modeleSourceId))) {
            throw new AccessDeniedException("Modèle à copier non autorisé.");
        }
        return service.creerModele(code, depart, modeleSourceId, nom,
                fichier == null ? null : fichier.getOriginalFilename(), fichier == null ? null : fichier.getBytes(),
                auteur(authentication, http));
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String nom = authentication.getPrincipal() instanceof Jwt jwt
                && jwt.getClaimAsString("preferred_username") != null
                ? jwt.getClaimAsString("preferred_username") : authentication.getName();
        return new AuteurInfo(authentication.getName(), nom, "AGENT", http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
