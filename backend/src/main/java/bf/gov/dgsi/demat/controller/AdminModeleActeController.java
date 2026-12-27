package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleActeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Le document délivré par une procédure. Choisi par l'administrateur de l'organisation ou le manager. */
@RestController
@RequestMapping("/admin/procedures/{code}/modele-acte")
@PreAuthorize("@droits.voirProcedure(#code)")
public class AdminModeleActeController {

    private final ModeleActeService service;

    public AdminModeleActeController(ModeleActeService service) {
        this.service = service;
    }

    @GetMapping
    public ModeleActeService.Vue consulter(@PathVariable String code) {
        return service.consulter(code);
    }

    @PreAuthorize("@droits.administrerProcedure(#code) or @droits.configurerProcedure(#code)")
    @PutMapping
    public ModeleActeService.Vue enregistrer(@PathVariable String code,
                                             @RequestBody ModeleActeService.Modification demande,
                                             Authentication authentication, HttpServletRequest http) {
        String nom = authentication.getPrincipal() instanceof Jwt jwt
                && jwt.getClaimAsString("preferred_username") != null
                ? jwt.getClaimAsString("preferred_username") : authentication.getName();
        return service.enregistrer(code, demande, new AuteurInfo(authentication.getName(), nom, "AGENT",
                http.getRemoteAddr(), http.getHeader("User-Agent")));
    }
}
