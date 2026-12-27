package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedurePublicationDto;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ProcedurePublicationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Publication d'une version de procédure. Réservé aux rôles ADMIN et SUPER_ADMIN.
 * Un seul appel transactionnel : voir ProcedurePublicationService.
 */
@RestController
@RequestMapping("/admin/procedures/{code}/versions/{numero}")
@PreAuthorize("@droits.configurerProcedure(#code)")
public class AdminProcedurePublicationController {

    private final ProcedurePublicationService service;

    public AdminProcedurePublicationController(ProcedurePublicationService service) {
        this.service = service;
    }

    @PostMapping("/publier")
    public ProcedurePublicationDto publier(@PathVariable String code,
                                            @PathVariable int numero,
                                            Authentication authentication,
                                            HttpServletRequest http) {
        return service.publier(code, numero, auteur(authentication, http));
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
