package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.document.Document;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dto.DocumentDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.DocumentService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Documents d'un dossier : upload, listing, téléchargement. */
@RestController
@RequestMapping("/dossiers/{reference}/documents")
public class DocumentController {

    private final DocumentService documentService;
    private final bf.gov.dgsi.demat.service.DossierService dossierService;
    private final ContexteUtilisateurService securite;

    private final HabilitationService habilitation;

    public DocumentController(DocumentService documentService,
                              bf.gov.dgsi.demat.service.DossierService dossierService,
                              ContexteUtilisateurService securite,
            HabilitationService habilitation) {
        this.habilitation = habilitation;
        this.documentService = documentService;
        this.dossierService = dossierService;
        this.securite = securite;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentDto> uploader(@PathVariable String reference,
                                                @RequestParam UUID typeDocumentId,
                                                @RequestParam(required = false) String titre,
                                                @RequestPart("fichier") MultipartFile fichier,
                                                Authentication authentication, HttpServletRequest http) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        }
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);
        habilitation.exigerEcriture(dossier, ctx.id());
        habilitation.exigerCorrectionOuverte(dossier, ctx.id());
        AuteurInfo auteur = auteur(authentication, http);
        Document doc = documentService.enregistrer(dossier, typeDocumentId, titre, fichier, auteur);
        return ResponseEntity.status(HttpStatus.CREATED).body(DocumentService.toDto(doc));
    }

    @GetMapping
    public List<DocumentDto> lister(@PathVariable String reference, Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        }
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);
        return documentService.lister(dossier.getId()).stream()
                .map(DocumentService::toDto).toList();
    }

    @GetMapping("/{documentId}/fichier")
    public ResponseEntity<byte[]> lireFichier(@PathVariable String reference,
                                              @PathVariable UUID documentId,
                                              Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        }
        var ctx = securite.extraire(authentication);
        securite.exigerTelechargement(dossier, ctx);
        Document doc = documentService.trouver(documentId);
        if (doc.getDossier() == null || !dossier.getId().equals(doc.getDossier().getId())) {
            throw new RessourceIntrouvableException("Document introuvable.");
        }
        byte[] donnees = doc.getFichierDonnees();
        if (donnees == null) {
            return ResponseEntity.noContent().build();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(doc.getFichierType() != null
                ? MediaType.parseMediaType(doc.getFichierType())
                : MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment",
                doc.getFichierNom() != null ? doc.getFichierNom() : "document.bin");
        return new ResponseEntity<>(donnees, headers, HttpStatus.OK);
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        String type = "USAGER";
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getSubject();
            if (sub != null && !sub.isBlank()) id = sub;
            String utilisateur = jwt.getClaimAsString("preferred_username");
            if (utilisateur != null && !utilisateur.isBlank()) nom = utilisateur;
            Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof java.util.Collection<?> roles) {
                boolean isAgent = roles.stream().anyMatch(r -> {
                    String s = String.valueOf(r);
                    return s.equals("ROLE_AGENT") || s.equals("ROLE_ADMIN") || s.equals("ROLE_SUPER_ADMIN");
                });
                if (isAgent) type = "AGENT";
            }
        }
        return new AuteurInfo(id, nom, type, http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
