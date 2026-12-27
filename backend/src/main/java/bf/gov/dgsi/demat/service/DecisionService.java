package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.repo.OperationCircuitRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class DecisionService {

    private static final String ENTITE = "DOSSIER";
    private static final String DELIVRANCE = "DELIVRANCE";

    private final DossierRepository dossierRepository;
    private final CircuitOperationService circuitOperationService;
    private final DossierService dossierService;
    private final OperationCircuitRepository operationCircuitRepository;
    private final AuditService auditService;

    private final HabilitationService habilitation;
    private final ActeDelivreService acteService;

    public DecisionService(DossierRepository dossierRepository,
                           CircuitOperationService circuitOperationService,
                           DossierService dossierService,
                           OperationCircuitRepository operationCircuitRepository,
                           AuditService auditService,
            HabilitationService habilitation,
                           ActeDelivreService acteService) {
        this.acteService = acteService;
        this.habilitation = habilitation;
        this.dossierRepository = dossierRepository;
        this.circuitOperationService = circuitOperationService;
        this.dossierService = dossierService;
        this.operationCircuitRepository = operationCircuitRepository;
        this.auditService = auditService;
    }

    public Dossier decider(String reference, Long revisionAttendue,
                           DecisionOperation decision, String commentaire, AuteurInfo agent) {
        if (reference == null || reference.isBlank())
            throw new IllegalArgumentException("La référence du dossier est obligatoire.");
        if (revisionAttendue == null)
            throw new IllegalArgumentException("Le numéro de révision est obligatoire.");
        if (decision == null)
            throw new IllegalArgumentException("La décision est obligatoire.");
        if (agent == null || agent.id() == null || agent.id().isBlank())
            throw new IllegalArgumentException("L'agent est obligatoire.");
        if (!"AGENT".equals(agent.type()))
            throw new IllegalStateException("La décision est réservée aux agents.");

        Dossier dossier = dossierRepository.findByReference(reference);
        if (dossier == null)
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);

        if (!revisionAttendue.equals(dossier.getRevision())) {
            throw new ConflitException("Ce dossier a été modifié entre temps (révision "
                    + revisionAttendue + " → " + dossier.getRevision()
                    + "). Actualisez avant de décider.");
        }

        if (dossier.getStatut() != StatutDossier.EN_COURS) {
            throw new ConflitException("Décision impossible : le dossier est au statut "
                    + dossier.getStatut() + ".");
        }

        HistoriqueOperation courante = circuitOperationService.lireCourante(dossier.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Aucune opération en cours sur ce dossier."));

        if (courante.getDecision() != null)
            throw new ConflitException("L'opération courante est déjà fermée (décision : "
                    + courante.getDecision() + ").");

        Operation operationCourante = courante.getOperation();
        habilitation.exigerIntervenant(dossier, operationCourante, agent.id());
        if (courante.getPrisEnChargeParId() != null
                && !courante.getPrisEnChargeParId().equals(agent.id())) {
            throw new ConflitException("Ce dossier est pris en charge par "
                    + courante.getPrisEnChargeParNom() + ".");
        }
        circuitOperationService.fermerCourante(dossier, decision, commentaire, agent);

        switch (decision) {
            case VALIDE -> valider(dossier, operationCourante, agent, courante);
            case REFUSE -> {
                dossier = dossierService.transitionnerEtat(
                        dossier, StatutDossier.REFUSE, commentaire, agent);
            }
            case COMPLEMENT_DEMANDE -> {
                dossier = dossierService.transitionnerEtat(
                        dossier, StatutDossier.EN_ATTENTE_COMPLEMENT, commentaire, agent);
            }
        }

        auditService.enregistrerSucces(ENTITE, dossier.getId(), "DECISION_OPERATION",
                null,
                AuditService.jsonObjet(
                        "decision", decision.name(),
                        "operationCode", operationCourante.getCode(),
                        "operationOrdre", operationCourante.getOrdre()),
                agent);

        return dossier;
    }

    private void valider(Dossier dossier, Operation operationCourante,
                         AuteurInfo agent, HistoriqueOperation ligneFermee) {
        List<Operation> suivantes = operationCircuitRepository.findSuivantes(
                dossier.getProcedureVersion().getId(), operationCourante.getOrdre());

        if (suivantes.isEmpty()) {
            dossierService.transitionnerEtat(dossier, StatutDossier.ACCEPTE, null, agent);
            // Toutes les opérations sont validées : le citoyen reçoit son acte rempli.
            boolean delivranceValidee = operationCircuitRepository
                    .findAllOrdered(dossier.getProcedureVersion().getId()).stream()
                    .anyMatch(o -> DELIVRANCE.equals(o.getTypeOperation()));
            acteService.delivrerALaFin(dossier, delivranceValidee, agent);
        } else {
            Operation suivante = suivantes.get(0);
            circuitOperationService.ouvrir(dossier, suivante, agent);
        }
    }
}
