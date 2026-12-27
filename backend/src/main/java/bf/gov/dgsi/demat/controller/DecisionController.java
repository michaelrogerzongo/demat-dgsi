package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.DecisionOperationDto;
import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.mapper.DossierMapper;
import bf.gov.dgsi.demat.service.DecisionService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/dossiers")
public class DecisionController {

    private final DecisionService service;
    private final DossierMapper mapper;

    public DecisionController(DecisionService service, DossierMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping("/{reference}/decider")
    public ResponseEntity<DossierDto> decider(@PathVariable String reference,
                                               @Valid @RequestBody DecisionOperationDto dto,
                                               Authentication authentication,
                                               HttpServletRequest http) {
        AuteurInfo agent = auteur(authentication, http);
        Dossier dossier = service.decider(reference, dto.getRevision(),
                dto.getDecision(), dto.getCommentaire(), agent);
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
