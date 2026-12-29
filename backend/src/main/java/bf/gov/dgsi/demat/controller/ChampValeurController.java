package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dto.ChampValeurBulkDto;
import bf.gov.dgsi.demat.dto.ChampValeurDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.ChampValeurMapper;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.ChampValeurService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/champ-valeurs")
@PreAuthorize("isAuthenticated()")
public class ChampValeurController {

    private final ChampValeurService service;
    private final ChampValeurRepository champValeurRepository;
    private final DossierRepository dossierRepository;
    private final ChampRepository champRepository;
    private final OperationRepository operationRepository;
    private final ChampValeurMapper mapper;
    private final ContexteUtilisateurService securite;

    private final HabilitationService habilitation;

    public ChampValeurController(ChampValeurService service,
                                  ChampValeurRepository champValeurRepository,
                                  DossierRepository dossierRepository,
                                  ChampRepository champRepository,
                                  OperationRepository operationRepository,
                                  ChampValeurMapper mapper,
                                  ContexteUtilisateurService securite,
            HabilitationService habilitation) {
        this.habilitation = habilitation;
        this.service = service;
        this.champValeurRepository = champValeurRepository;
        this.dossierRepository = dossierRepository;
        this.champRepository = champRepository;
        this.operationRepository = operationRepository;
        this.mapper = mapper;
        this.securite = securite;
    }

    @PostMapping
    public ResponseEntity<ChampValeurDto> creerChampValeur(@Valid @RequestBody ChampValeurDto dto,
                                                            Authentication auth, HttpServletRequest http) {
        Dossier dossier = chargerDossierModifiable(dto.getDossierId(), auth);
        Champ champ = chargerChamp(dto.getChampId());
        habilitation.exigerChampsUsager(dossier, champ.getOperation(), securite.extraire(auth).id());
        String valeurBrute = extraireValeurBrute(dto, champ.getTypeChamp());
        ChampValeur saved = service.sauvegarderValeur(dossier, champ, valeurBrute, auteurId(auth, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(saved));
    }

    @PostMapping("/operation")
    public ResponseEntity<List<ChampValeurDto>> sauvegarderOperation(@Valid @RequestBody ChampValeurBulkDto demande,
                                                                      Authentication auth, HttpServletRequest http) {
        Dossier dossier = chargerDossierModifiable(demande.dossierId(), auth);
        Operation operation = chargerOperation(demande.operationId());
        habilitation.exigerChampsUsager(dossier, operation, securite.extraire(auth).id());
        List<ChampValeur> sauvegardes = service.sauvegarderValeurs(dossier, operation,
                demande.valeurs(), auteurId(auth, http), demande.verifierObligatoires());
        return ResponseEntity.ok(mapper.toDtoList(sauvegardes));
    }

    @PostMapping(value = "/fichier", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ChampValeurDto> uploadFichier(@RequestParam UUID dossierId,
                                                         @RequestParam UUID champId,
                                                         @RequestParam("file") MultipartFile file,
                                                         Authentication auth, HttpServletRequest http) throws IOException {
        Dossier dossier = chargerDossierModifiable(dossierId, auth);
        Champ champ = chargerChamp(champId);
        ChampValeur saved = service.sauvegarderFichier(dossier, champ,
                file.getOriginalFilename(), file.getContentType(), file.getBytes(),
                auteurId(auth, http));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(saved));
    }

    @GetMapping("/dossier/{dossierId}")
    public ResponseEntity<List<ChampValeurDto>> listerParDossier(@PathVariable UUID dossierId,
                                                                  Authentication auth) {
        Dossier dossier = chargerDossierSecurise(dossierId, auth);
        return ResponseEntity.ok(mapper.toDtoList(service.lireValeurs(dossier)));
    }

    @GetMapping("/dossier/{dossierId}/operation/{operationId}")
    public ResponseEntity<List<ChampValeurDto>> listerParDossierEtOperation(@PathVariable UUID dossierId,
                                                                             @PathVariable UUID operationId,
                                                                             Authentication auth) {
        Dossier dossier = chargerDossierSecurise(dossierId, auth);
        Operation operation = chargerOperation(operationId);
        return ResponseEntity.ok(mapper.toDtoList(service.lireValeursOperation(dossier, operation)));
    }

    @GetMapping("/operation/{operationId}")
    public ResponseEntity<List<ChampValeurDto>> listerParOperation(@PathVariable UUID operationId) {
        var courantes = champValeurRepository.findByOperationId(operationId).stream()
                .filter(v -> Boolean.TRUE.equals(v.getCourante()))
                .toList();
        return ResponseEntity.ok(mapper.toDtoList(courantes));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ChampValeurDto> mettreAJour(@PathVariable UUID id,
                                                       @Valid @RequestBody ChampValeurDto dto,
                                                       Authentication auth, HttpServletRequest http) {
        if (champValeurRepository.findById(id).isEmpty()) {
            throw new RessourceIntrouvableException("Valeur de champ introuvable : " + id);
        }
        Dossier dossier = chargerDossierModifiable(dto.getDossierId(), auth);
        Champ champ = chargerChamp(dto.getChampId());
        habilitation.exigerChampsUsager(dossier, champ.getOperation(), securite.extraire(auth).id());
        String valeurBrute = extraireValeurBrute(dto, champ.getTypeChamp());
        ChampValeur saved = service.sauvegarderValeur(dossier, champ, valeurBrute, auteurId(auth, http));
        return ResponseEntity.ok(mapper.toDto(saved));
    }

    private Dossier chargerDossier(UUID id) {
        return dossierRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Dossier introuvable : " + id));
    }

    private Dossier chargerDossierSecurise(UUID id, Authentication auth) {
        Dossier d = chargerDossier(id);
        securite.exigerAccesDossier(d, securite.extraire(auth));
        return d;
    }

    private Dossier chargerDossierModifiable(UUID id, Authentication auth) {
        Dossier d = chargerDossierSecurise(id, auth);
        String utilisateurId = securite.extraire(auth).id();
        habilitation.exigerEcriture(d, utilisateurId);
        habilitation.exigerCorrectionOuverte(d, utilisateurId);
        return d;
    }

    private Champ chargerChamp(UUID id) {
        return champRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Champ introuvable : " + id));
    }

    private Operation chargerOperation(UUID id) {
        return operationRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Opération introuvable : " + id));
    }

    private static String extraireValeurBrute(ChampValeurDto dto, Champ.TypeChamp type) {
        return switch (type) {
            case NOMBRE, MONTANT -> dto.getValeurNombre() == null ? null : dto.getValeurNombre().toString();
            case DATE -> dto.getValeurDate() == null ? null : dto.getValeurDate().toString();
            case BOOLEAN -> dto.getValeurBoolean() == null ? null : dto.getValeurBoolean().toString();
            case CASES -> dto.getValeurJson() != null ? dto.getValeurJson() : dto.getValeurText();
            case TEXTE, LISTE, EMAIL, TELEPHONE, FICHIER -> dto.getValeurText();
        };
    }

    @GetMapping("/{id}")
    public ResponseEntity<ChampValeurDto> consulter(@PathVariable UUID id, Authentication auth) {
        ChampValeur cv = champValeurRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Valeur de champ introuvable : " + id));
        securite.exigerAccesDossier(cv.getDossier(), securite.extraire(auth));
        return ResponseEntity.ok(mapper.toDto(cv));
    }

    @GetMapping("/{id}/fichier")
    public ResponseEntity<byte[]> telechargerFichier(@PathVariable UUID id, Authentication auth) {
        ChampValeur cv = champValeurRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Valeur de champ introuvable : " + id));
        securite.exigerTelechargement(cv.getDossier(), securite.extraire(auth));
        if (cv.getFichierDonnees() == null || cv.getFichierDonnees().length == 0) {
            throw new RessourceIntrouvableException("Aucun fichier pour cette valeur : " + id);
        }
        String nom = cv.getFichierNom() == null ? "fichier" : cv.getFichierNom();
        String type = cv.getFichierType() == null ? "application/octet-stream" : cv.getFichierType();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header("Content-Disposition", "attachment; filename=\"" + nom + "\"")
                .body(cv.getFichierDonnees());
    }

    private static String auteurId(Authentication auth, HttpServletRequest http) {
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            String pref = jwt.getClaimAsString("preferred_username");
            if (pref != null && !pref.isBlank()) return pref;
        }
        return auth != null ? auth.getName() : "system";
    }
}
