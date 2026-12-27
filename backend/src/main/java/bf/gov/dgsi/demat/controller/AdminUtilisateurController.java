package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.AffectationDto;
import bf.gov.dgsi.demat.utilisateur.AffectationService;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.UtilisateurDto;
import bf.gov.dgsi.demat.utilisateur.UtilisateurService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/utilisateurs")
@PreAuthorize("@droits.voirProcedures()")
public class AdminUtilisateurController {

    private final UtilisateurService utilisateurService;
    private final AffectationService affectationService;
    private final DroitsAdministration droits;

    public AdminUtilisateurController(UtilisateurService utilisateurService,
                                       AffectationService affectationService,
                                       DroitsAdministration droits) {
        this.droits = droits;
        this.utilisateurService = utilisateurService;
        this.affectationService = affectationService;
    }

    @GetMapping
    public List<UtilisateurDto.Vue> lister(@RequestParam(required = false) String type) {
        Utilisateur.TypeUtilisateur typeFiltre = null;
        if (type != null && !type.isBlank()) {
            try {
                typeFiltre = Utilisateur.TypeUtilisateur.valueOf(type.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Type invalide : " + type + ". Valeurs : AGENT, CITOYEN.");
            }
        }
        return droits.utilisateursVisibles(utilisateurService.lister(typeFiltre));
    }

    @GetMapping("/{id}")
    public UtilisateurDto.Vue consulter(@PathVariable UUID id) {
        UtilisateurDto.Vue vue = utilisateurService.consulter(id);
        if (!droits.voirUtilisateur(vue)) {
            throw new AccessDeniedException("Cet utilisateur n'est pas dans votre organisation.");
        }
        return vue;
    }

    @PreAuthorize("@droits.gererUtilisateur(#id)")
    @PutMapping("/{id}")
    public UtilisateurDto.Vue modifier(@PathVariable UUID id,
                                       @Valid @RequestBody UtilisateurDto.Modification demande,
                                       Authentication auth, HttpServletRequest http) {
        return utilisateurService.modifier(id, demande, auteur(auth, http));
    }

    @PreAuthorize("@droits.gererUtilisateur(#id)")
    @PostMapping("/{id}/activer")
    public UtilisateurDto.Vue activer(@PathVariable UUID id, Authentication auth, HttpServletRequest http) {
        return utilisateurService.changerActivation(id, true, auteur(auth, http));
    }

    @PreAuthorize("@droits.gererUtilisateur(#id)")
    @PostMapping("/{id}/desactiver")
    public UtilisateurDto.Vue desactiver(@PathVariable UUID id, Authentication auth, HttpServletRequest http) {
        return utilisateurService.changerActivation(id, false, auteur(auth, http));
    }

    @GetMapping("/{id}/affectations")
    public List<AffectationDto.Vue> affectations(@PathVariable UUID id) {
        consulter(id); // vérifie que l'utilisateur est visible
        return affectationService.listerParUtilisateur(id);
    }

    @PreAuthorize("@droits.donnerProfil(#demande.organisationId(), #demande.profilId()) and @droits.peutNommer(#demande.utilisateurId())")
    @PostMapping("/affectations")
    public ResponseEntity<AffectationDto.Vue> creerAffectation(@Valid @RequestBody AffectationDto.Creation demande,
                                                                Authentication auth, HttpServletRequest http) {
        var cree = affectationService.creer(demande, auteur(auth, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @PreAuthorize("@droits.retirerProfil(#affectationId)")
    @DeleteMapping("/affectations/{affectationId}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void revoquerAffectation(@PathVariable UUID affectationId,
                                    Authentication auth, HttpServletRequest http) {
        affectationService.revoquer(affectationId, auteur(auth, http));
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        String type = "AGENT";
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            String utilisateur = jwt.getClaimAsString("preferred_username");
            if (utilisateur != null && !utilisateur.isBlank()) nom = utilisateur;
        }
        return new AuteurInfo(id, nom, type, http.getRemoteAddr(), http.getHeader("User-Agent"));
    }
}
