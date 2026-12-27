package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.ContenuVersionAdminDto.*;
import bf.gov.dgsi.demat.service.ContenuVersionAdminService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Éditeur de version : opérations et champs. Réservé aux rôles ADMIN et SUPER_ADMIN.
 * Toute écriture sur une version publiée, remplacée ou utilisée renvoie 409.
 */
@RestController
@RequestMapping("/admin")
@PreAuthorize("@droits.configurerProcedure(#code)")
public class AdminContenuVersionController {

    private static final String BASE = "/procedures/{code}/versions/{numero}";

    private final ContenuVersionAdminService service;

    public AdminContenuVersionController(ContenuVersionAdminService service) {
        this.service = service;
    }

    /** Types de champ et d'opération proposés dans l'éditeur. */
    @PreAuthorize("@droits.voirProcedures()")
    @GetMapping("/editeur/types")
    public Types types() {
        return service.types();
    }

    @PreAuthorize("@droits.voirProcedure(#code)")
    @GetMapping(BASE + "/contenu")
    public Contenu contenu(@PathVariable String code, @PathVariable int numero) {
        return service.contenu(code, numero);
    }

    // ------------------------------------------------------------ opérations

    @PostMapping(BASE + "/operations")
    public ResponseEntity<OperationVue> creerOperation(@PathVariable String code, @PathVariable int numero,
                                                       @Valid @RequestBody OperationCreation demande,
                                                       Authentication authentication, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.creerOperation(code, numero, demande, auteur(authentication, http)));
    }

    @PutMapping(BASE + "/operations/{operationId}")
    public OperationVue modifierOperation(@PathVariable String code, @PathVariable int numero,
                                          @PathVariable UUID operationId,
                                          @Valid @RequestBody OperationModification demande,
                                          Authentication authentication, HttpServletRequest http) {
        return service.modifierOperation(code, numero, operationId, demande, auteur(authentication, http));
    }

    @PutMapping(BASE + "/operations/ordre")
    public List<OperationVue> reordonnerOperations(@PathVariable String code, @PathVariable int numero,
                                                   @Valid @RequestBody NouvelOrdre demande,
                                                   Authentication authentication, HttpServletRequest http) {
        return service.reordonnerOperations(code, numero, demande, auteur(authentication, http));
    }

    @DeleteMapping(BASE + "/operations/{operationId}")
    public ResponseEntity<Void> supprimerOperation(@PathVariable String code, @PathVariable int numero,
                                                   @PathVariable UUID operationId,
                                                   Authentication authentication, HttpServletRequest http) {
        service.supprimerOperation(code, numero, operationId, auteur(authentication, http));
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------ champs

    @PostMapping(BASE + "/operations/{operationId}/champs")
    public ResponseEntity<ChampVue> creerChamp(@PathVariable String code, @PathVariable int numero,
                                               @PathVariable UUID operationId,
                                               @Valid @RequestBody ChampCreation demande,
                                               Authentication authentication, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.creerChamp(code, numero, operationId, demande, auteur(authentication, http)));
    }

    @PutMapping(BASE + "/operations/{operationId}/champs/ordre")
    public List<ChampVue> reordonnerChamps(@PathVariable String code, @PathVariable int numero,
                                           @PathVariable UUID operationId,
                                           @Valid @RequestBody NouvelOrdre demande,
                                           Authentication authentication, HttpServletRequest http) {
        return service.reordonnerChamps(code, numero, operationId, demande, auteur(authentication, http));
    }

    @PutMapping(BASE + "/champs/{champId}")
    public ChampVue modifierChamp(@PathVariable String code, @PathVariable int numero,
                                  @PathVariable UUID champId,
                                  @Valid @RequestBody ChampModification demande,
                                  Authentication authentication, HttpServletRequest http) {
        return service.modifierChamp(code, numero, champId, demande, auteur(authentication, http));
    }

    /** Glisser-déposer : déplace le champ dans une opération (même version) à une position. */
    @PutMapping(BASE + "/champs/{champId}/deplacement")
    public Contenu deplacerChamp(@PathVariable String code, @PathVariable int numero,
                                 @PathVariable UUID champId,
                                 @Valid @RequestBody Deplacement demande,
                                 Authentication authentication, HttpServletRequest http) {
        return service.deplacerChamp(code, numero, champId, demande, auteur(authentication, http));
    }

    @DeleteMapping(BASE + "/champs/{champId}")
    public ResponseEntity<Void> supprimerChamp(@PathVariable String code, @PathVariable int numero,
                                               @PathVariable UUID champId,
                                               Authentication authentication, HttpServletRequest http) {
        service.supprimerChamp(code, numero, champId, auteur(authentication, http));
        return ResponseEntity.noContent().build();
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
