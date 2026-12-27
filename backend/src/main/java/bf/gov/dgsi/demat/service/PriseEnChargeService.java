package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.security.HabilitationService;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@Transactional
public class PriseEnChargeService {

    private static final String ENTITE = "DOSSIER";

    private final DossierRepository dossierRepository;
    private final HistoriqueOperationRepository historiqueRepository;
    private final CircuitOperationService circuitOperationService;
    private final DossierService dossierService;
    private final AuditService auditService;

    private final HabilitationService habilitation;

    public PriseEnChargeService(DossierRepository dossierRepository,
                                HistoriqueOperationRepository historiqueRepository,
                                CircuitOperationService circuitOperationService,
                                DossierService dossierService,
                                AuditService auditService,
            HabilitationService habilitation) {
        this.habilitation = habilitation;
        this.dossierRepository = dossierRepository;
        this.historiqueRepository = historiqueRepository;
        this.circuitOperationService = circuitOperationService;
        this.dossierService = dossierService;
        this.auditService = auditService;
    }

    public Dossier prendreEnCharge(String reference, Long revisionAttendue, AuteurInfo agent) {
        if (reference == null || reference.isBlank())
            throw new IllegalArgumentException("La référence du dossier est obligatoire.");
        if (revisionAttendue == null)
            throw new IllegalArgumentException("Le numéro de révision est obligatoire.");
        if (agent == null || agent.id() == null || agent.id().isBlank())
            throw new IllegalArgumentException("L'agent est obligatoire.");
        if (!"AGENT".equals(agent.type()))
            throw new IllegalStateException("La prise en charge est réservée aux agents.");

        Dossier dossier = dossierRepository.findByReference(reference);
        if (dossier == null)
            throw new RessourceIntrouvableException("Dossier introuvable : " + reference);

        if (!revisionAttendue.equals(dossier.getRevision())) {
            String detenteur = lireDetenteur(dossier);
            String complement = detenteur != null
                    ? " Il vient d'être pris en charge par " + detenteur + "."
                    : " Actualisez votre liste avant de réessayer.";
            throw new ConflitException("Ce dossier a été modifié entre temps (révision "
                    + revisionAttendue + " → " + dossier.getRevision() + ")." + complement);
        }

        HistoriqueOperation courante = circuitOperationService.lireCourante(dossier.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Aucune opération en cours sur ce dossier."));

        habilitation.exigerIntervenant(dossier, courante.getOperation(), agent.id());
        if (courante.getPrisEnChargeParId() != null) {
            throw new ConflitException("Ce dossier est déjà pris en charge par "
                    + courante.getPrisEnChargeParNom() + ".");
        }

        Instant now = Instant.now();
        courante.setPrisEnChargeParId(agent.id());
        courante.setPrisEnChargeParNom(agent.nom());
        courante.setPrisEnChargeLe(now);
        courante.setModifiePar(agent.id());
        historiqueRepository.save(courante);

        if (dossier.getStatut() == StatutDossier.SOUMIS) {
            dossier = dossierService.transitionnerEtat(
                    dossier, StatutDossier.EN_COURS, null, agent);
        }

        auditService.enregistrerSucces(ENTITE, dossier.getId(), "PRISE_EN_CHARGE",
                null,
                AuditService.jsonObjet("agentId", agent.id(), "agentNom", agent.nom()),
                agent);

        return dossier;
    }

    private String lireDetenteur(Dossier dossier) {
        if (dossier.getAgentInstructeurNom() != null && !dossier.getAgentInstructeurNom().isBlank()) {
            return dossier.getAgentInstructeurNom();
        }
        return circuitOperationService.lireCourante(dossier.getId())
                .map(HistoriqueOperation::getPrisEnChargeParNom)
                .orElse(null);
    }
}
