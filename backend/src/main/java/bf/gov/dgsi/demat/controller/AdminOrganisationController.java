package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.organisation.OrganisationDto;
import bf.gov.dgsi.demat.organisation.OrganisationService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/organisations")
@PreAuthorize("@droits.superAdmin()")
public class AdminOrganisationController {

    private final OrganisationService service;

    private final DroitsAdministration droits;

    public AdminOrganisationController(OrganisationService service, DroitsAdministration droits) {
        this.service = service;
        this.droits = droits;
    }

    @PreAuthorize("@droits.voirProcedures()")
    @GetMapping
    public List<OrganisationDto.Vue> arborescence() {
        return droits.organisationsVisibles(service.listerArborescence());
    }

    @GetMapping("/{id}")
    public OrganisationDto.Vue consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    @PostMapping
    public ResponseEntity<OrganisationDto.Vue> creer(@Valid @RequestBody OrganisationDto.Creation demande,
                                                     Authentication auth, HttpServletRequest http) {
        var cree = service.creer(demande, auteur(auth, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @PutMapping("/{id}")
    public OrganisationDto.Vue modifier(@PathVariable UUID id,
                                        @Valid @RequestBody OrganisationDto.Modification demande,
                                        Authentication auth, HttpServletRequest http) {
        return service.modifier(id, demande, auteur(auth, http));
    }

    @PostMapping("/{id}/activer")
    public OrganisationDto.Vue activer(@PathVariable UUID id, Authentication auth, HttpServletRequest http) {
        return service.changerActivation(id, true, auteur(auth, http));
    }

    @PostMapping("/{id}/desactiver")
    public OrganisationDto.Vue desactiver(@PathVariable UUID id, Authentication auth, HttpServletRequest http) {
        return service.changerActivation(id, false, auteur(auth, http));
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        String type = "AGENT";
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String utilisateur = jwt.getClaimAsString("preferred_username");
            if (utilisateur != null && !utilisateur.isBlank()) nom = utilisateur;
            Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof java.util.Collection<?> roles) {
                boolean isSuper = roles.stream().anyMatch(r -> String.valueOf(r).equals("ROLE_SUPER_ADMIN"));
                if (isSuper) type = "AGENT";
            }
        }
        return new AuteurInfo(id, nom, type, http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
