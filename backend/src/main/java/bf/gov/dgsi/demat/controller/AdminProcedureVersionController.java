package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedureVersionAdminDto;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ProcedureVersionAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Administration des versions d'une procédure. Réservé aux rôles ADMIN et SUPER_ADMIN. */
@RestController
@RequestMapping("/admin/procedures/{code}/versions")
@PreAuthorize("@droits.voirProcedure(#code)")
public class AdminProcedureVersionController {

    private final ProcedureVersionAdminService service;

    public AdminProcedureVersionController(ProcedureVersionAdminService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProcedureVersionAdminDto.Vue> lister(@PathVariable String code) {
        return service.lister(code);
    }

    @GetMapping("/{numero}")
    public ProcedureVersionAdminDto.Vue consulter(@PathVariable String code, @PathVariable int numero) {
        return service.consulter(code, numero);
    }

    /** Crée la version suivante par copie de la dernière ; elle naît inactive. */
    @PreAuthorize("@droits.configurerProcedure(#code)")
    @PostMapping
    public ResponseEntity<ProcedureVersionAdminDto.Vue> creer(
            @PathVariable String code,
            @Valid @RequestBody ProcedureVersionAdminDto.Creation demande,
            Authentication authentication, HttpServletRequest http) {
        var creee = service.creer(code, demande, auteur(authentication, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(creee);
    }

    /** Rend le brouillon à modifier ; en ouvre un, numéroté automatiquement, s'il n'y en a pas. */
    @PreAuthorize("@droits.configurerProcedure(#code)")
    @PostMapping("/brouillon")
    public ProcedureVersionAdminDto.Vue ouvrirBrouillon(@PathVariable String code,
                                                        Authentication authentication, HttpServletRequest http) {
        return service.ouvrirBrouillon(code, auteur(authentication, http));
    }

    @PreAuthorize("@droits.configurerProcedure(#code)")
    @PutMapping("/{numero}")
    public ProcedureVersionAdminDto.Vue modifier(
            @PathVariable String code, @PathVariable int numero,
            @Valid @RequestBody ProcedureVersionAdminDto.Modification demande,
            Authentication authentication, HttpServletRequest http) {
        return service.modifier(code, numero, demande, auteur(authentication, http));
    }

    @PreAuthorize("@droits.configurerProcedure(#code)")
    @PostMapping("/{numero}/activer")
    public ProcedureVersionAdminDto.Vue activer(
            @PathVariable String code, @PathVariable int numero,
            Authentication authentication, HttpServletRequest http) {
        return service.changerActivation(code, numero, true, auteur(authentication, http));
    }

    @PreAuthorize("@droits.configurerProcedure(#code)")
    @PostMapping("/{numero}/desactiver")
    public ProcedureVersionAdminDto.Vue desactiver(
            @PathVariable String code, @PathVariable int numero,
            Authentication authentication, HttpServletRequest http) {
        return service.changerActivation(code, numero, false, auteur(authentication, http));
    }

    /** L'auteur vient toujours du jeton, jamais du corps de la requête. */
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
