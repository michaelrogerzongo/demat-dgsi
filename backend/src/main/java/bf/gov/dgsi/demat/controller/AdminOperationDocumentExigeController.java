package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.OperationDocumentExigeAdminDto.*;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.OperationDocumentExigeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Documents exigés par une opération. Réservé aux rôles ADMIN et SUPER_ADMIN. */
@RestController
@RequestMapping("/admin")
@PreAuthorize("@droits.configurerProcedure(#code)")
public class AdminOperationDocumentExigeController {

    private static final String BASE =
            "/procedures/{code}/versions/{numero}/operations/{operationId}/documents-exiges";

    private final OperationDocumentExigeService service;

    public AdminOperationDocumentExigeController(OperationDocumentExigeService service) {
        this.service = service;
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
