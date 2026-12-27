package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dto.ObservationCreationDto;
import bf.gov.dgsi.demat.dto.ObservationDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.Observation;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.DossierService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ObservationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/dossiers")
public class ObservationController {

    private final ObservationService service;
    private final DossierService dossierService;
    private final ContexteUtilisateurService securite;

    private final HabilitationService habilitation;

    public ObservationController(ObservationService service,
                                  DossierService dossierService,
                                  ContexteUtilisateurService securite,
            HabilitationService habilitation) {
        this.habilitation = habilitation;
        this.service = service;
        this.dossierService = dossierService;
        this.securite = securite;
    }

    @PostMapping("/{reference}/observations")
    public ResponseEntity<ObservationDto> ajouter(@PathVariable String reference,
                                                   @Valid @RequestBody ObservationCreationDto dto,
                                                   Authentication authentication,
                                                   HttpServletRequest http) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null)
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);

        habilitation.exigerEcriture(dossier, ctx.id());
        AuteurInfo auteur = auteur(authentication, http);
        Observation o = service.ajouter(dossier, dto.getContenu(), auteur);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(o));
    }

    @GetMapping("/{reference}/observations")
    public ResponseEntity<List<ObservationDto>> lister(@PathVariable String reference,
                                                       Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null)
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);

        List<ObservationDto> dtos = service.lister(dossier.getId()).stream()
                .map(ObservationController::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    private static ObservationDto toDto(Observation o) {
        ObservationDto dto = new ObservationDto();
        dto.setId(o.getId());
        dto.setDossierId(o.getDossier().getId());
        dto.setAuteurId(o.getAuteurId());
        dto.setAuteurNom(o.getAuteurNom());
        dto.setAuteurType(o.getAuteurType());
        dto.setContenu(o.getContenu());
        dto.setDateCreation(o.getDateCreation());
        return dto;
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        String type = "USAGER";
        if (authentication.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt jwt) {
            String sub = jwt.getSubject();
            if (sub != null && !sub.isBlank()) id = sub;
            String utilisateur = jwt.getClaimAsString("preferred_username");
            if (utilisateur != null && !utilisateur.isBlank()) nom = utilisateur;
            java.util.Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
            if (realm != null && realm.get("roles") instanceof java.util.Collection<?> roles) {
                boolean isAgent = roles.stream().anyMatch(r -> {
                    String s = String.valueOf(r);
                    return s.equals("ROLE_AGENT") || s.equals("ROLE_ADMIN") || s.equals("ROLE_SUPER_ADMIN");
                });
                if (isAgent) type = "AGENT";
            }
        }
        return new AuteurInfo(id, nom, type, http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
