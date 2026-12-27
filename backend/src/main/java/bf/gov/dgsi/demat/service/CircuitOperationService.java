package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class CircuitOperationService {

    private final HistoriqueOperationRepository historiqueRepository;
    private final DossierRepository dossierRepository;

    public CircuitOperationService(HistoriqueOperationRepository historiqueRepository,
                                   DossierRepository dossierRepository) {
        this.historiqueRepository = historiqueRepository;
        this.dossierRepository = dossierRepository;
    }

    public HistoriqueOperation ouvrir(Dossier dossier, Operation operation, AuteurInfo auteur) {
        return ouvrirInterne(dossier, operation, auteur, null, null);
    }

    public HistoriqueOperation ouvrirAvecAgentPrecedent(Dossier dossier, Operation operation, AuteurInfo auteur,
                                                         String agentPrecedentId, String agentPrecedentNom) {
        return ouvrirInterne(dossier, operation, auteur, agentPrecedentId, agentPrecedentNom);
    }

    private HistoriqueOperation ouvrirInterne(Dossier dossier, Operation operation, AuteurInfo auteur,
                                               String agentPrecedentId, String agentPrecedentNom) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (operation == null) throw new IllegalArgumentException("L'opération est obligatoire.");
        if (auteur == null || auteur.id() == null || auteur.id().isBlank())
            throw new IllegalArgumentException("L'auteur est obligatoire.");

        historiqueRepository.findFirstByDossierIdAndCouranteTrue(dossier.getId())
                .ifPresent(h -> {
                    throw new IllegalStateException(
                            "Une opération est déjà en cours sur ce dossier : " + h.getOperation().getLibelle());
                });

        Instant now = Instant.now();
        HistoriqueOperation ligne = new HistoriqueOperation();
        ligne.setDossier(dossier);
        ligne.setOperation(operation);
        ligne.setNumeroOrdre(operation.getOrdre() == null ? 0 : operation.getOrdre());
        ligne.setArrivee(now);
        if (operation.getDelaiJours() != null && operation.getDelaiJours() > 0) {
            ligne.setEcheance(now.plus(operation.getDelaiJours(), ChronoUnit.DAYS));
        }
        if (agentPrecedentId != null && !agentPrecedentId.isBlank()) {
            ligne.setPrisEnChargeParId(agentPrecedentId);
            ligne.setPrisEnChargeParNom(agentPrecedentNom);
            ligne.setPrisEnChargeLe(now);
        }
        ligne.setCourante(true);
        ligne.setCreePar(auteur.id());
        HistoriqueOperation saved = historiqueRepository.save(ligne);

        dossier.setOperationCourante(operation);
        dossier.setDateDerniereModification(now);
        dossierRepository.save(dossier);

        return saved;
    }

    public HistoriqueOperation fermerCourante(Dossier dossier, DecisionOperation decision,
                                              String commentaire, AuteurInfo auteur) {
        if (dossier == null) throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (decision == null) throw new IllegalArgumentException("La décision est obligatoire.");
        if (auteur == null || auteur.id() == null || auteur.id().isBlank())
            throw new IllegalArgumentException("L'auteur est obligatoire.");

        HistoriqueOperation courante = historiqueRepository
                .findFirstByDossierIdAndCouranteTrue(dossier.getId())
                .orElseThrow(() -> new IllegalStateException("Aucune opération en cours sur ce dossier."));

        if (courante.getDecision() != null)
            throw new IllegalStateException("L'opération courante est déjà fermée (décision : "
                    + courante.getDecision() + ").");

        if ((decision == DecisionOperation.REFUSE || decision == DecisionOperation.COMPLEMENT_DEMANDE)
                && (commentaire == null || commentaire.isBlank())) {
            throw new IllegalArgumentException(
                    "Un commentaire est obligatoire pour la décision " + decision + ".");
        }

        courante.setDecision(decision);
        courante.setCommentaire(commentaire);
        courante.setDateDecision(Instant.now());
        courante.setCourante(false);
        courante.setModifiePar(auteur.id());
        return historiqueRepository.save(courante);
    }

    public Optional<HistoriqueOperation> lireCourante(UUID dossierId) {
        return historiqueRepository.findFirstByDossierIdAndCouranteTrue(dossierId);
    }

    public List<HistoriqueOperation> lireHistorique(UUID dossierId) {
        return historiqueRepository.findByDossierIdOrderByArriveeAsc(dossierId);
    }
}
