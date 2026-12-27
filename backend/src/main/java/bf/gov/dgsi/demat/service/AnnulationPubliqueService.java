package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AnnulationPubliqueService {

    private final DossierRepository dossierRepository;
    private final DossierService dossierService;

    public AnnulationPubliqueService(DossierRepository dossierRepository,
                                     DossierService dossierService) {
        this.dossierRepository = dossierRepository;
        this.dossierService = dossierService;
    }

    public Dossier annuler(String reference, String codeSuivi, String motif) {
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

        if (dossier.getStatut() != StatutDossier.SOUMIS
                && dossier.getStatut() != StatutDossier.EN_ATTENTE_COMPLEMENT) {
            throw new ConflitException(
                    "Ce dossier ne peut plus être retiré (statut : " + dossier.getStatut() + ").");
        }

        AuteurInfo auteur = AuteurInfo.of(dossier.getUsagerId(), "USAGER");
        return dossierService.transitionnerEtat(dossier, StatutDossier.ANNULE, motif, auteur);
    }
}
