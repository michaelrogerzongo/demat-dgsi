package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.dto.ActeADelivrerDto;
import bf.gov.dgsi.demat.dto.ActeCreationDto;
import bf.gov.dgsi.demat.dto.ActeDelivreDto;
import bf.gov.dgsi.demat.dto.MotifRevocationDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.ActeMapper;
import bf.gov.dgsi.demat.service.ActeDelivreService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/actes")
public class ActeController {

    private final bf.gov.dgsi.demat.service.ActePdfService actePdfService;
    private final ActeDelivreRepository acteRepository;
    private final ActeMapper mapper;
    private final ActeDelivreService acteService;

    private final ContexteUtilisateurService securite;

    public ActeController(bf.gov.dgsi.demat.service.ActePdfService actePdfService,
                          ActeDelivreRepository acteRepository,
                          ActeMapper mapper,
                          ActeDelivreService acteService,
                          ContexteUtilisateurService securite) {
        this.securite = securite;
        this.actePdfService = actePdfService;
        this.acteRepository = acteRepository;
        this.mapper = mapper;
        this.acteService = acteService;
    }

    @PostMapping
    public ResponseEntity<ActeDelivreDto> creerActe(@Valid @RequestBody ActeCreationDto dto,
                                                     Authentication authentication,
                                                     HttpServletRequest http) {
        AuteurInfo auteur = auteur(authentication, http);
        ActeDelivre acte = acteService.delivrer(dto.getDossierId(), dto.getDateExpiration(), auteur);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(acte));
    }

    /** Dossiers acceptés en attente de leur acte, pour le manager connecté. */
    @GetMapping("/a-delivrer")
    public List<ActeADelivrerDto> aDelivrer(Authentication authentication) {
        return acteService.aDelivrer(authentication.getName());
    }

    @GetMapping("/dossier/{dossierId}")
    public ResponseEntity<List<ActeDelivreDto>> listerParDossier(@PathVariable UUID dossierId,
                                                                 Authentication authentication) {
        List<ActeDelivre> actes = acteRepository.findByDossierId(dossierId);
        actes.forEach(a -> exigerLecture(a, authentication));
        return ResponseEntity.ok(mapper.toDtoList(actes));
    }

    @GetMapping("/{reference}")
    public ResponseEntity<ActeDelivreDto> getParReference(@PathVariable String reference,
                                                          Authentication authentication) {
        ActeDelivre acte = acteRepository.findByReference(reference);
        if (acte == null) {
            throw new RessourceIntrouvableException("Acte introuvable : " + reference);
        }
        exigerLecture(acte, authentication);
        return ResponseEntity.ok(mapper.toDto(acte));
    }

    @GetMapping(value = "/{reference}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable String reference, Authentication authentication) {
        ActeDelivre acte = acteRepository.findByReference(reference);
        if (acte != null) securite.exigerTelechargement(acte.getDossier(), securite.extraire(authentication));
        byte[] pdf = actePdfService.genererPdf(reference);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + reference + ".pdf\"")
                .body(pdf);
    }

    @PutMapping("/{id}/annuler")
    public ResponseEntity<ActeDelivreDto> annulerActe(@PathVariable UUID id,
                                                       @Valid @RequestBody MotifRevocationDto dto,
                                                       Authentication authentication,
                                                       HttpServletRequest http) {
        AuteurInfo auteur = auteur(authentication, http);
        ActeDelivre acte = acteService.annuler(id, dto.getMotif(), auteur);
        return ResponseEntity.ok(mapper.toDto(acte));
    }

    private void exigerLecture(ActeDelivre acte, Authentication authentication) {
        securite.exigerAccesDossier(acte.getDossier(), securite.extraire(authentication));
    }

    private static AuteurInfo auteur(Authentication authentication, HttpServletRequest http) {
        String id = authentication.getName();
        String nom = id;
        String type = "USAGER";
        if (authentication.getPrincipal() instanceof Jwt jwt) {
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
