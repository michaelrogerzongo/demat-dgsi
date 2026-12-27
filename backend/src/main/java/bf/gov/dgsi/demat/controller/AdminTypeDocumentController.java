package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentVue;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.TypeDocumentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Référentiel des types de documents. Réservé au SUPER_ADMIN (cas complet 0.2). */
@RestController
@RequestMapping("/admin/referentiels/types-documents")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminTypeDocumentController {

    private final TypeDocumentService service;

    public AdminTypeDocumentController(TypeDocumentService service) {
        this.service = service;
    }

    /** Lu aussi par les managers, qui choisissent les documents exigés. */
    @PreAuthorize("@droits.voirProcedures()")
    @GetMapping
    public List<TypeDocumentVue> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    public TypeDocumentVue consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    @PostMapping
    public ResponseEntity<TypeDocumentVue> creer(
            @Valid @RequestBody TypeDocumentCreation demande,
            Authentication authentication, HttpServletRequest http) {
        TypeDocumentVue cree = service.creer(demande, auteur(authentication, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @PutMapping("/{id}")
    public TypeDocumentVue modifier(
            @PathVariable UUID id,
            @Valid @RequestBody TypeDocumentModification demande,
            Authentication authentication, HttpServletRequest http) {
        return service.modifier(id, demande, auteur(authentication, http));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(
            @PathVariable UUID id,
            Authentication authentication, HttpServletRequest http) {
        service.supprimer(id, auteur(authentication, http));
        return ResponseEntity.noContent().build();
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String utilisateur = jwt.getClaimAsString("preferred_username");
            if (utilisateur != null && !utilisateur.isBlank()) {
                nom = utilisateur;
            }
        }
        return new AuteurInfo(id, nom, "ADMIN", http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
