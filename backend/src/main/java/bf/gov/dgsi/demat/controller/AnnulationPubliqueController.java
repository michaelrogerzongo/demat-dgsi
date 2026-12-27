package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dto.AnnulationPubliqueDto;
import bf.gov.dgsi.demat.dto.DossierSuiviPublicDto;
import bf.gov.dgsi.demat.mapper.DossierSuiviPublicMapper;
import bf.gov.dgsi.demat.service.AnnulationPubliqueService;
import bf.gov.dgsi.demat.service.CircuitOperationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/public/dossiers")
public class AnnulationPubliqueController {

    private final AnnulationPubliqueService service;
    private final CircuitOperationService circuitOperationService;

    public AnnulationPubliqueController(AnnulationPubliqueService service,
                                         CircuitOperationService circuitOperationService) {
        this.service = service;
        this.circuitOperationService = circuitOperationService;
    }

    @PostMapping("/{reference}/annuler")
    public ResponseEntity<DossierSuiviPublicDto> annuler(@PathVariable String reference,
                                                          @Valid @RequestBody AnnulationPubliqueDto dto) {
        Dossier dossier = service.annuler(reference, dto.getCodeSuivi(), dto.getMotif());
        List<HistoriqueOperation> hist = circuitOperationService.lireHistorique(dossier.getId());
        return ResponseEntity.ok(DossierSuiviPublicMapper.toDto(dossier, hist));
    }
}
