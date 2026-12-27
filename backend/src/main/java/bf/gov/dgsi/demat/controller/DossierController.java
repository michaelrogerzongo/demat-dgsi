package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.HabilitationException;
import bf.gov.dgsi.demat.dto.DossierCreateDto;
import bf.gov.dgsi.demat.dto.DossierDto;
import bf.gov.dgsi.demat.dto.TransitionEtatDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.DossierMapper;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.DossierService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ReponseComplementService;
import bf.gov.dgsi.demat.service.SoumissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/dossiers")
public class DossierController {

    private final DossierService dossierService;
    private final SoumissionService soumissionService;
    private final ReponseComplementService reponseComplementService;
    private final ProcedureVersionRepository procedureVersionRepository;
    private final DossierMapper mapper;
    private final ContexteUtilisateurService securite;

    public DossierController(DossierService dossierService,
                              SoumissionService soumissionService,
                              ReponseComplementService reponseComplementService,
                              ProcedureVersionRepository procedureVersionRepository,
                              DossierMapper mapper,
                              ContexteUtilisateurService securite) {
        this.dossierService = dossierService;
        this.soumissionService = soumissionService;
        this.reponseComplementService = reponseComplementService;
        this.procedureVersionRepository = procedureVersionRepository;
        this.mapper = mapper;
        this.securite = securite;
    }

    @PostMapping
    public ResponseEntity<DossierDto> creerDossier(@Valid @RequestBody DossierCreateDto dto,
                                                    Authentication authentication, HttpServletRequest http) {
        var ctx = securite.extraire(authentication);
        if (!ctx.id().equals(dto.getUsagerId())) {
            throw new AccessDeniedException("Vous ne pouvez créer un dossier que pour vous-même.");
        }
        ProcedureVersion version = procedureVersionRepository.findById(dto.getProcedureVersionId())
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Version de procédure introuvable : " + dto.getProcedureVersionId()));
        if (version.getStatut() != StatutVersion.EN_VIGUEUR) {
            throw new ConflitException("Cette version de la procédure n'est plus en vigueur : reprenez depuis le catalogue.");
        }
        Dossier dossier = dossierService.creerDossier(version, dto.getUsagerId(),
                dto.getUsagerNom(), dto.getUsagerEmail(), dto.getUsagerTelephone());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(dossier));
    }

    @GetMapping("/{reference}")
    public ResponseEntity<DossierDto> getDossier(@PathVariable String reference, Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) return ResponseEntity.notFound().build();
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);
        return ResponseEntity.ok(mapper.toDto(dossier));
    }

    @GetMapping
    public ResponseEntity<List<DossierDto>> listerDossiers(
            @RequestParam(required = false) String usagerId,
            @RequestParam(required = false) String statut,
            @RequestParam(required = false) UUID procedureVersionId,
            Authentication authentication) {
        var ctx = securite.extraire(authentication);
        String usagerIdEffectif = ctx.personnel() ? usagerId : ctx.id();

        StatutDossier statutFiltre = null;
        if (statut != null && !statut.isBlank()) statutFiltre = StatutDossier.depuis(statut);

        List<Dossier> dossiers = dossierService.lister(usagerIdEffectif, statutFiltre, procedureVersionId);
        return ResponseEntity.ok(mapper.toDtoList(securite.dossiersLisibles(dossiers, ctx)));
    }

    @PostMapping("/transition")
    @Transactional
    public ResponseEntity<DossierDto> transitionnerEtat(@Valid @RequestBody TransitionEtatDto dto,
                                                         Authentication authentication, HttpServletRequest http) {
        Dossier dossier = dossierService.findById(dto.getDossierId());
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + dto.getDossierId());
        }
        var ctx = securite.extraire(authentication);
        securite.exigerProprietaireSiCitoyen(dossier, ctx);
        exigerTransitionUsager(dossier, StatutDossier.depuis(dto.getNouveauStatut()), ctx.id());
        AuteurInfo auteur = auteur(authentication, http);
        // Le seul passage à EN_COURS permis ici est la réponse à un complément.
        Dossier maj = StatutDossier.depuis(dto.getNouveauStatut()) == StatutDossier.EN_COURS
                ? reponseComplementService.reprendre(dossier, dto.getCommentaire(), auteur)
                : dossierService.transitionnerEtat(dossier, dto.getNouveauStatut(), dto.getCommentaire(), auteur);
        if (maj.getStatut() == StatutDossier.SOUMIS) {
            soumissionService.demarrer(maj, auteur);
        }
        return ResponseEntity.ok(mapper.toDto(maj));
    }

    /**
     * Les étapes de traitement passent par la prise en charge et la décision, qui contrôlent
     * les habilitations et le circuit. Cette route ne sert qu'aux démarches de l'usager :
     * déposer, annuler, et reprendre son dossier après une demande de complément.
     */
    private static void exigerTransitionUsager(Dossier dossier, StatutDossier cible, String utilisateurId) {
        boolean reprise = cible == StatutDossier.EN_COURS
                && dossier.getStatut() == StatutDossier.EN_ATTENTE_COMPLEMENT
                && utilisateurId.equals(dossier.getUsagerId());
        if (cible != StatutDossier.SOUMIS && cible != StatutDossier.ANNULE && !reprise) {
            throw new HabilitationException("Le passage au statut " + cible
                    + " se fait par la prise en charge ou la décision, pas directement.");
        }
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
