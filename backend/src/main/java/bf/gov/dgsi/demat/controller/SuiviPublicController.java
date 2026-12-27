package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dto.DossierSuiviPublicDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.mapper.DossierSuiviPublicMapper;
import bf.gov.dgsi.demat.service.CircuitOperationService;
import bf.gov.dgsi.demat.service.DossierService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/public/dossiers")
public class SuiviPublicController {

    private final DossierService dossierService;
    private final CircuitOperationService circuitOperationService;

    public SuiviPublicController(DossierService dossierService,
                                  CircuitOperationService circuitOperationService) {
        this.dossierService = dossierService;
        this.circuitOperationService = circuitOperationService;
    }

    /**
     * Le numéro seul donne l'état et les dates : les numéros se suivent, chacun peut donc
     * essayer ceux des autres. Le code de suivi ouvre le reste (agent, message, actions).
     */
    @GetMapping("/{reference}")
    public ResponseEntity<DossierSuiviPublicDto> suivre(@PathVariable String reference,
                                                         @RequestParam(required = false) String codeSuivi) {
        Dossier dossier = dossierService.findByReference(reference);
        if (codeSuivi == null || codeSuivi.isBlank()) {
            if (dossier == null || dossier.getStatut() == StatutDossier.BROUILLON) {
                throw new RessourceIntrouvableException("Aucun dossier déposé ne porte ce numéro.");
            }
            return ResponseEntity.ok(DossierSuiviPublicMapper.toResume(dossier));
        }
        if (dossier == null || dossier.getCodeSuivi() == null
                || !dossier.getCodeSuivi().equalsIgnoreCase(codeSuivi.trim())) {
            throw new RessourceIntrouvableException(
                    "Aucun dossier ne correspond à cette référence et ce code de suivi.");
        }
        return ResponseEntity.ok(DossierSuiviPublicMapper.toDto(
                dossier, circuitOperationService.lireHistorique(dossier.getId())));
    }
}
