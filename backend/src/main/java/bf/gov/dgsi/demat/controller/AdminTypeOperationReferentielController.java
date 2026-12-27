package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationVue;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.TypeOperationReferentielService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Référentiel des types d'opérations. Réservé au SUPER_ADMIN (cas complet 0.2). */
@RestController
@RequestMapping("/admin/referentiels/types-operations")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminTypeOperationReferentielController {

    private final TypeOperationReferentielService service;

    public AdminTypeOperationReferentielController(TypeOperationReferentielService service) {
        this.service = service;
    }

    @GetMapping
    public List<TypeOperationVue> lister() {
        return service.lister();
    }

    @GetMapping("/{code}")
    public TypeOperationVue consulter(@PathVariable String code) {
        return service.consulter(code);
    }

    @PostMapping
    public ResponseEntity<TypeOperationVue> creer(
            @Valid @RequestBody TypeOperationCreation demande,
            Authentication authentication, HttpServletRequest http) {
        TypeOperationVue creee = service.creer(demande, auteur(authentication, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(creee);
    }

    @PutMapping("/{code}")
    public TypeOperationVue modifier(
            @PathVariable String code,
            @Valid @RequestBody TypeOperationModification demande,
            Authentication authentication, HttpServletRequest http) {
        return service.modifier(code, demande, auteur(authentication, http));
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
