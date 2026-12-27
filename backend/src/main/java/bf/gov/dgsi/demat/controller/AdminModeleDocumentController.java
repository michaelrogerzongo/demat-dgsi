package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleActeService;
import bf.gov.dgsi.demat.service.ModeleDocumentService;
import bf.gov.dgsi.demat.wopi.EditionModeleService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Modèles Word des documents délivrés. Gérés par les administrateurs d'organisation et les managers. */
@RestController
@RequestMapping("/admin/modeles-document")
public class AdminModeleDocumentController {

    private static final MediaType DOCX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private static final String VOIR = "@droits.utiliserModeles(@modeleDocumentService.organisationDe(#id))";
    private static final String GERER = "@droits.gererModeles(@modeleDocumentService.organisationDe(#id))";
    private static final String PROCEDURE_VISIBLE = "(#procedure == null or #procedure.isBlank() or @droits.voirProcedure(#procedure))";

    private final ModeleDocumentService service;
    private final DroitsAdministration droits;
    private final EditionModeleService edition;
    private final ModeleActeService actes;

    public AdminModeleDocumentController(ModeleDocumentService service, DroitsAdministration droits,
                                         EditionModeleService edition, ModeleActeService actes) {
        this.service = service;
        this.droits = droits;
        this.edition = edition;
        this.actes = actes;
    }

    // ------------------------------------------------------------ atelier des modèles

    /** Ouvre le modèle dans Collabora. En lecture seule si l'utilisateur ne peut pas le modifier, avec la raison. */
    @PreAuthorize(VOIR)
    @GetMapping("/{id}/edition")
    public EditionModeleService.Session ouvrir(@PathVariable UUID id, @RequestParam(required = false) String mode,
                                               Authentication authentication) {
        return edition.ouvrir(id, mode, droits.gererModeles(service.organisationDe(id)), authentication.getName());
    }

    /** Le panneau des variables : les champs de la procédure donnée, par opération. Vide sans procédure. */
    @PreAuthorize(VOIR + " and " + PROCEDURE_VISIBLE)
    @GetMapping("/{id}/variables")
    public List<ModeleActeService.Groupe> variables(@PathVariable UUID id, @RequestParam(required = false) String procedure) {
        return actes.groupes(procedure);
    }

    /** « Dans ce modèle » : les codes connus et inconnus du document enregistré. */
    @PreAuthorize(VOIR + " and " + PROCEDURE_VISIBLE)
    @GetMapping("/{id}/analyse")
    public ModeleActeService.Analyse analyser(@PathVariable UUID id, @RequestParam(required = false) String procedure) {
        return actes.analyser(id, procedure);
    }

    /** « Créer le modèle » : document vide, copie d'un modèle, ou fichier importé. */
    @PreAuthorize("@droits.gererModeles(#organisationId)")
    @PostMapping(value = "/creer", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ModeleDocumentDto creer(@RequestParam UUID organisationId, @RequestParam(required = false) String nom,
                                   @RequestParam String source, @RequestParam(required = false) UUID modeleSourceId,
                                   @RequestParam(value = "file", required = false) MultipartFile fichier,
                                   Authentication authentication, HttpServletRequest http) throws IOException {
        ModeleDocumentService.Source depart;
        try {
            depart = ModeleDocumentService.Source.valueOf(source.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Choisissez : page vide, copie d'un modèle ou import d'un fichier Word.");
        }
        if (depart == ModeleDocumentService.Source.COPIE && modeleSourceId != null
                && !droits.utiliserModeles(service.organisationDe(modeleSourceId))) {
            throw new AccessDeniedException("Modèle à copier non autorisé.");
        }
        return service.creer(organisationId, nom, depart, modeleSourceId,
                fichier == null ? null : fichier.getOriginalFilename(), fichier == null ? null : fichier.getBytes(),
                auteur(authentication, http));
    }

    @PreAuthorize(GERER)
    @PostMapping("/{id}/verrouiller")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verrouiller(@PathVariable UUID id, Authentication authentication, HttpServletRequest http) {
        edition.verrouiller(id, true, auteur(authentication, http));
    }

    @PreAuthorize(GERER)
    @PostMapping("/{id}/deverrouiller")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deverrouiller(@PathVariable UUID id, Authentication authentication, HttpServletRequest http) {
        edition.verrouiller(id, false, auteur(authentication, http));
    }

    // ------------------------------------------------------------ bibliothèque

    /** Ceux de mes organisations. Vide pour les autres utilisateurs. */
    @GetMapping
    public List<ModeleDocumentDto> lister() {
        return service.lister(droits.organisationsDesModeles());
    }

    @PreAuthorize("@droits.gererModeles(#organisationId)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ModeleDocumentDto ajouter(@RequestParam UUID organisationId, @RequestParam(required = false) String nom,
                                     @RequestParam("file") MultipartFile fichier,
                                     Authentication authentication, HttpServletRequest http) throws IOException {
        return service.ajouter(organisationId, nom, fichier.getOriginalFilename(), fichier.getBytes(), auteur(authentication, http));
    }

    @PreAuthorize("@droits.gererModeles(@modeleDocumentService.organisationDe(#id))")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable UUID id, Authentication authentication, HttpServletRequest http) {
        service.supprimer(id, auteur(authentication, http));
    }

    @PreAuthorize("@droits.utiliserModeles(@modeleDocumentService.organisationDe(#id))")
    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> telecharger(@PathVariable UUID id) {
        ModeleDocumentService.Fichier f = service.fichier(id);
        return ResponseEntity.ok().contentType(DOCX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(f.nom(), StandardCharsets.UTF_8).build().toString())
                .body(f.donnees());
    }

    @PreAuthorize("@droits.utiliserModeles(@modeleDocumentService.organisationDe(#id))")
    @GetMapping(value = "/{id}/apercu", produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] apercu(@PathVariable UUID id) {
        return service.apercu(id);
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String nom = authentication.getPrincipal() instanceof Jwt jwt
                && jwt.getClaimAsString("preferred_username") != null
                ? jwt.getClaimAsString("preferred_username") : authentication.getName();
        return new AuteurInfo(authentication.getName(), nom, "AGENT", http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
