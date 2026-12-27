package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedureOrganisationAdminDto.*;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ProcedureOrganisationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Organisation et responsable d'une procédure. Réservé aux rôles ADMIN et SUPER_ADMIN. */
@RestController
@RequestMapping("/admin/procedures/{code}/organisation-responsable")
@PreAuthorize("@droits.voirProcedure(#code)")
public class AdminProcedureOrganisationController {

    private final ProcedureOrganisationService service;

    public AdminProcedureOrganisationController(ProcedureOrganisationService service) {
        this.service = service;
    }

    @GetMapping
    public Vue consulter(@PathVariable String code) {
        return service.consulter(code);
    }

    @PreAuthorize("@droits.rattacherProcedure(#code, #demande.organisationId(), #demande.responsableId())")
    @PutMapping
    public Vue remplacer(@PathVariable String code,
                         @Valid @RequestBody Remplacement demande,
                         Authentication authentication, HttpServletRequest http) {
        return service.remplacer(code, demande, auteur(authentication, http));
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
