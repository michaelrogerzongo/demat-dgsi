package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeVue;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.RegleEscaladeService;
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

/** Référentiel des règles d'escalade. Réservé au SUPER_ADMIN (cas complet 0.2). */
@RestController
@RequestMapping("/admin/referentiels/regles-escalade")
@PreAuthorize("@droits.voirProcedures()")
public class AdminRegleEscaladeController {

    private final RegleEscaladeService service;

    public AdminRegleEscaladeController(RegleEscaladeService service) {
        this.service = service;
    }

    @GetMapping
    public List<RegleEscaladeVue> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    public RegleEscaladeVue consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<RegleEscaladeVue> creer(
            @Valid @RequestBody RegleEscaladeCreation demande,
            Authentication authentication, HttpServletRequest http) {
        RegleEscaladeVue creee = service.creer(demande, auteur(authentication, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(creee);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public RegleEscaladeVue modifier(
            @PathVariable UUID id,
            @Valid @RequestBody RegleEscaladeModification demande,
            Authentication authentication, HttpServletRequest http) {
        return service.modifier(id, demande, auteur(authentication, http));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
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
