package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.HistoriqueOperationDto;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.security.ContexteUtilisateurService;
import bf.gov.dgsi.demat.service.CircuitOperationService;
import bf.gov.dgsi.demat.service.DossierService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/dossiers")
public class HistoriqueOperationController {

    private final CircuitOperationService circuitOperationService;
    private final DossierService dossierService;
    private final ContexteUtilisateurService securite;

    public HistoriqueOperationController(CircuitOperationService circuitOperationService,
                                         DossierService dossierService,
                                         ContexteUtilisateurService securite) {
        this.circuitOperationService = circuitOperationService;
        this.dossierService = dossierService;
        this.securite = securite;
    }

    @GetMapping("/{reference}/historique-operations")
    public ResponseEntity<List<HistoriqueOperationDto>> lister(@PathVariable String reference,
                                                                Authentication authentication) {
        Dossier dossier = dossierService.findByReference(reference);
        if (dossier == null) {
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);
        }
        var ctx = securite.extraire(authentication);
        securite.exigerAccesDossier(dossier, ctx);

        List<HistoriqueOperationDto> dtos = circuitOperationService
                .lireHistorique(dossier.getId()).stream()
                .map(HistoriqueOperationController::toDto)
                .toList();
        return ResponseEntity.ok(dtos);
    }

    private static HistoriqueOperationDto toDto(HistoriqueOperation h) {
        HistoriqueOperationDto dto = new HistoriqueOperationDto();
        dto.setId(h.getId());
        dto.setDossierId(h.getDossier().getId());
        if (h.getOperation() != null) {
            dto.setOperationId(h.getOperation().getId());
            dto.setOperationCode(h.getOperation().getCode());
            dto.setOperationLibelle(h.getOperation().getLibelle());
            dto.setOperationOrdre(h.getOperation().getOrdre());
            dto.setOperationType(h.getOperation().getTypeOperation());
        }
        dto.setNumeroOrdre(h.getNumeroOrdre());
        dto.setArrivee(h.getArrivee());
        dto.setEcheance(h.getEcheance());
        dto.setPrisEnChargeParId(h.getPrisEnChargeParId());
        dto.setPrisEnChargeParNom(h.getPrisEnChargeParNom());
        dto.setPrisEnChargeLe(h.getPrisEnChargeLe());
        dto.setDecision(h.getDecision() == null ? null : h.getDecision().name());
        dto.setCommentaire(h.getCommentaire());
        dto.setDateDecision(h.getDateDecision());
        dto.setCourante(h.getCourante());
        return dto;
    }
}
