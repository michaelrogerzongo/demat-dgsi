package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ReponseComplementService {

    private static final String ENTITE = "DOSSIER";

    private final DossierRepository dossierRepository;
    private final CircuitOperationService circuitOperationService;
    private final DossierService dossierService;
    private final AuditService auditService;

    public ReponseComplementService(DossierRepository dossierRepository,
                                    CircuitOperationService circuitOperationService,
                                    DossierService dossierService,
                                    AuditService auditService) {
        this.dossierRepository = dossierRepository;
        this.circuitOperationService = circuitOperationService;
        this.dossierService = dossierService;
        this.auditService = auditService;
    }

    public Dossier repondre(String reference, String codeSuivi, String commentaire) {
        if (reference == null || reference.isBlank())
            throw new IllegalArgumentException("La référence du dossier est obligatoire.");
        if (codeSuivi == null || codeSuivi.isBlank())
            throw new IllegalArgumentException("Le code de suivi est obligatoire.");

        Dossier dossier = dossierRepository.findByReference(reference);
        if (dossier == null || dossier.getCodeSuivi() == null
                || !dossier.getCodeSuivi().equalsIgnoreCase(codeSuivi.trim())) {
            throw new RessourceIntrouvableException(
                    "Aucun dossier ne correspond à cette référence et ce code de suivi.");
        }

        return reprendre(dossier, commentaire, AuteurInfo.of(dossier.getUsagerId(), "USAGER"));
    }

    /** L'usager a répondu : l'opération est rouverte chez l'agent qui avait demandé le complément. */
    public Dossier reprendre(Dossier dossier, String commentaire, AuteurInfo auteurUsager) {
        if (dossier.getStatut() != StatutDossier.EN_ATTENTE_COMPLEMENT) {
            throw new ConflitException("Ce dossier n'est pas en attente de complément (statut : "
                    + dossier.getStatut() + ").");
        }

        HistoriqueOperation derniere = trouverDerniereComplement(dossier);
        if (derniere == null) {
            throw new IllegalStateException(
                    "Aucune demande de complément trouvée pour ce dossier.");
        }
        Operation operation = derniere.getOperation();
        String agentPrecedentId = derniere.getPrisEnChargeParId();
        String agentPrecedentNom = derniere.getPrisEnChargeParNom();

        circuitOperationService.ouvrirAvecAgentPrecedent(
                dossier, operation, auteurUsager, agentPrecedentId, agentPrecedentNom);

        dossier = dossierService.transitionnerEtat(
                dossier, StatutDossier.EN_COURS, commentaire, auteurUsager);

        auditService.enregistrerSucces(ENTITE, dossier.getId(), "REPONSE_COMPLEMENT",
                null,
                AuditService.jsonObjet(
                        "operationCode", operation.getCode(),
                        "commentaire", commentaire == null ? "" : commentaire.trim()),
                auteurUsager);

        return dossier;
    }

    private HistoriqueOperation trouverDerniereComplement(Dossier dossier) {
        List<HistoriqueOperation> historique = circuitOperationService.lireHistorique(dossier.getId());
        for (int i = historique.size() - 1; i >= 0; i--) {
            HistoriqueOperation h = historique.get(i);
            if (h.getDecision() == bf.gov.dgsi.demat.dossier.DecisionOperation.COMPLEMENT_DEMANDE) {
                return h;
            }
        }
        return null;
    }
}
