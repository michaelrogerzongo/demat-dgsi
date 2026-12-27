package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.OperationIntervenantAdminDto.*;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.OperationIntervenantService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Intervenants d'une opération. Réservé aux rôles ADMIN et SUPER_ADMIN. */
@RestController
@RequestMapping("/admin")
@PreAuthorize("@droits.configurerProcedure(#code)")
public class AdminOperationIntervenantController {

    private static final String BASE =
            "/procedures/{code}/versions/{numero}/operations/{operationId}/intervenants";

    private final OperationIntervenantService service;
    private final DroitsAdministration droits;

    public AdminOperationIntervenantController(OperationIntervenantService service, DroitsAdministration droits) {
        this.service = service;
        this.droits = droits;
    }

    @PreAuthorize("@droits.voirProcedure(#code)")
    @GetMapping(BASE)
    public List<Vue> lister(@PathVariable String code, @PathVariable int numero,
                            @PathVariable UUID operationId) {
        return service.lister(code, numero, operationId);
    }

    @PutMapping(BASE)
    public List<Vue> remplacer(@PathVariable String code, @PathVariable int numero,
                               @PathVariable UUID operationId,
                               @Valid @RequestBody Remplacement demande,
                               Authentication authentication, HttpServletRequest http) {
        // Un agent déjà associé peut rester ; un nouveau doit être dans l'organisation du manager.
        Set<UUID> dejaLa = service.lister(code, numero, operationId).stream()
                .map(Vue::utilisateurId).collect(Collectors.toSet());
        for (UUID id : demande.utilisateurIds()) {
            if (id != null && !dejaLa.contains(id) && !droits.peutNommer(id)) {
                throw new AccessDeniedException("Cet agent n'est pas dans votre organisation.");
            }
        }
        return service.remplacer(code, numero, operationId, demande, auteur(authentication, http));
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
