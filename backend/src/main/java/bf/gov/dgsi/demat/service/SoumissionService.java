package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.document.repo.DocumentRepository;
import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationCircuitRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class SoumissionService {

    private final OperationCircuitRepository operationCircuitRepository;
    private final CircuitOperationService circuitOperationService;
    private final HistoriqueOperationRepository historiqueRepository;
    private final DossierRepository dossierRepository;
    private final ChampValeurService champValeurService;
    private final OperationDocumentExigeRepository documentExigeRepository;
    private final DocumentRepository documentRepository;

    public SoumissionService(OperationCircuitRepository operationCircuitRepository,
                              CircuitOperationService circuitOperationService,
                              HistoriqueOperationRepository historiqueRepository,
                              DossierRepository dossierRepository,
                              ChampValeurService champValeurService,
                              OperationDocumentExigeRepository documentExigeRepository,
                              DocumentRepository documentRepository) {
        this.operationCircuitRepository = operationCircuitRepository;
        this.circuitOperationService = circuitOperationService;
        this.historiqueRepository = historiqueRepository;
        this.dossierRepository = dossierRepository;
        this.champValeurService = champValeurService;
        this.documentExigeRepository = documentExigeRepository;
        this.documentRepository = documentRepository;
    }

    public void demarrer(Dossier dossier, AuteurInfo auteur) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (auteur == null || auteur.id() == null || auteur.id().isBlank())
            throw new IllegalArgumentException("L'auteur est obligatoire.");

        if (circuitOperationService.lireCourante(dossier.getId()).isPresent()) {
            return;
        }

        List<Operation> operations = operationCircuitRepository
                .findAllOrdered(dossier.getProcedureVersion().getId());
        if (operations.isEmpty()) {
            throw new IllegalStateException(
                    "La version de procédure n'a aucune opération active.");
        }

        Operation premiere = operations.get(0);
        champValeurService.validerCompletude(dossier, premiere);
        verifierDocumentsExiges(dossier, premiere);
        Instant now = Instant.now();

        HistoriqueOperation ligneDepot = new HistoriqueOperation();
        ligneDepot.setDossier(dossier);
        ligneDepot.setOperation(premiere);
        ligneDepot.setNumeroOrdre(premiere.getOrdre());
        ligneDepot.setArrivee(now);
        ligneDepot.setPrisEnChargeParId(dossier.getUsagerId());
        ligneDepot.setPrisEnChargeParNom(dossier.getUsagerNom());
        ligneDepot.setPrisEnChargeLe(now);
        ligneDepot.setDecision(DecisionOperation.VALIDE);
        ligneDepot.setDateDecision(now);
        ligneDepot.setCourante(false);
        ligneDepot.setCreePar(auteur.id());
        historiqueRepository.save(ligneDepot);

        if (operations.size() > 1) {
            circuitOperationService.ouvrir(dossier, operations.get(1), auteur);
        } else {
            dossier.setOperationCourante(premiere);
            dossierRepository.save(dossier);
        }
    }

    private void verifierDocumentsExiges(Dossier dossier, Operation operation) {
        List<OperationDocumentExige> exiges = documentExigeRepository.findByOperationId(operation.getId());
        if (exiges.isEmpty()) {
            return;
        }
        List<String> erreurs = new ArrayList<>();
        for (OperationDocumentExige exige : exiges) {
            TypeDocument type = exige.getTypeDocument();
            if (type == null || type.getId() == null) {
                continue;
            }
            if (!documentRepository.existsByDossierIdAndTypeDocumentId(dossier.getId(), type.getId())) {
                erreurs.add("Le document « " + type.getNom() + " » est obligatoire.");
            }
        }
        if (!erreurs.isEmpty()) {
            throw new ChampValidationException(erreurs);
        }
    }

}
