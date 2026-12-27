package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dto.PriseEnChargeDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.mapper.DossierMapper;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.PriseEnChargeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/dossiers")
public class PriseEnChargeController {

    private final PriseEnChargeService service;
    private final DossierMapper mapper;
    private final ContexteUtilisateurService securite;

    public PriseEnChargeController(PriseEnChargeService service,
                                    DossierMapper mapper,
                                    ContexteUtilisateurService securite) {
        this.service = service;
        this.mapper = mapper;
        this.securite = securite;
    }

    @PostMapping("/{reference}/prendre-en-charge")
    public ResponseEntity<DossierDto> prendreEnCharge(@PathVariable String reference,
                                                       @Valid @RequestBody PriseEnChargeDto dto,
                                                       Authentication authentication,
                                                       HttpServletRequest http) {
        AuteurInfo agent = auteur(authentication, http);
        Dossier dossier = service.prendreEnCharge(reference, dto.getRevision(), agent);
        DossierDto sortie = mapper.toDto(dossier);
        sortie.setRevision(dossier.getRevision());
        return ResponseEntity.ok(sortie);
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
