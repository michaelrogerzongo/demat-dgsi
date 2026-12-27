package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ProcedureAdminDto;
import bf.gov.dgsi.demat.dto.ProcedureDto;
import bf.gov.dgsi.demat.mapper.CatalogueMapper;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ProcedureAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Administration des procédures. Chacun selon son périmètre (voir DroitsAdministration). */
@RestController
@RequestMapping("/admin/procedures")
@PreAuthorize("@droits.voirProcedure(#code)")
public class AdminProcedureController {

    private final ProcedureAdminService service;
    private final CatalogueMapper mapper;
    private final DroitsAdministration droits;

    public AdminProcedureController(ProcedureAdminService service, CatalogueMapper mapper,
                                    DroitsAdministration droits) {
        this.droits = droits;
        this.service = service;
        this.mapper = mapper;
    }

    @PreAuthorize("@droits.voirProcedures()")
    @GetMapping
    public List<ProcedureDto> lister() {
        return droits.proceduresVisibles(service.lister()).stream().map(this::vue).toList();
    }

    @GetMapping("/{code}")
    public ProcedureDto consulter(@PathVariable String code) {
        return vue(service.consulter(code));
    }

    @PreAuthorize("@droits.administreOrganisation(#demande.organisationId())")
    @PostMapping
    public ResponseEntity<ProcedureDto> creer(@Valid @RequestBody ProcedureAdminDto.Creation demande,
                                              Authentication authentication, HttpServletRequest http) {
        var cree = service.creer(demande, auteur(authentication, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(vue(cree));
    }

    @PreAuthorize("@droits.administrerProcedure(#code)")
    @PutMapping("/{code}")
    public ProcedureDto modifier(@PathVariable String code,
                                 @Valid @RequestBody ProcedureAdminDto.Modification demande,
                                 Authentication authentication, HttpServletRequest http) {
        return vue(service.modifier(code, demande, auteur(authentication, http)));
    }

    @PreAuthorize("@droits.administrerProcedure(#code)")
    @PostMapping("/{code}/activer")
    public ProcedureDto activer(@PathVariable String code, Authentication authentication,
                                HttpServletRequest http) {
        return vue(service.changerActivation(code, true, auteur(authentication, http)));
    }

    @PreAuthorize("@droits.administrerProcedure(#code)")
    @PostMapping("/{code}/desactiver")
    public ProcedureDto desactiver(@PathVariable String code, Authentication authentication,
                                   HttpServletRequest http) {
        return vue(service.changerActivation(code, false, auteur(authentication, http)));
    }

    private ProcedureDto vue(Procedure p) {
        ProcedureDto dto = mapper.toDto(p);
        dto.setStatut(p.getStatut().name());
        if (p.getOrganisation() != null) dto.setOrganisationId(p.getOrganisation().getId());
        if (p.getResponsable() != null) {
            dto.setResponsableId(p.getResponsable().getId());
            dto.setResponsableNom(p.getResponsable().getNom());
        }
        dto.setAdministrable(droits.administre(p));
        dto.setConfigurable(droits.configure(p));
        return dto;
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
