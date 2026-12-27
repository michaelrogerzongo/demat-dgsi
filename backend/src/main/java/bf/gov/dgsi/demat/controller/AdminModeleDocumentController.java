package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleDocumentService;
import jakarta.servlet.http.HttpServletRequest;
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
import java.util.UUID;

/** Modèles Word des documents délivrés. Gérés par les administrateurs d'organisation et les managers. */
@RestController
@RequestMapping("/admin/modeles-document")
public class AdminModeleDocumentController {

    private static final MediaType DOCX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final ModeleDocumentService service;
    private final DroitsAdministration droits;

    public AdminModeleDocumentController(ModeleDocumentService service, DroitsAdministration droits) {
        this.service = service;
        this.droits = droits;
    }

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
