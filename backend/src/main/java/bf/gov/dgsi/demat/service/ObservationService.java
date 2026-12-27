package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.Observation;
import bf.gov.dgsi.demat.dossier.repo.ObservationRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ObservationService {

    private final ObservationRepository repository;

    public ObservationService(ObservationRepository repository) {
        this.repository = repository;
    }

    public Observation ajouter(Dossier dossier, String contenu, AuteurInfo auteur) {
        if (dossier == null)
            throw new IllegalArgumentException("Le dossier est obligatoire.");
        if (contenu == null || contenu.isBlank())
            throw new IllegalArgumentException("Le contenu de l'observation est obligatoire.");
        if (contenu.length() > 4000)
            throw new IllegalArgumentException("L'observation ne peut pas dépasser 4000 caractères.");
        if (auteur == null || auteur.id() == null || auteur.id().isBlank())
            throw new IllegalArgumentException("L'auteur est obligatoire.");
        if (!"AGENT".equals(auteur.type()))
            throw new IllegalStateException("Les observations sont réservées aux agents.");

        Observation o = new Observation();
        o.setDossier(dossier);
        o.setAuteurId(auteur.id());
        o.setAuteurNom(auteur.nom());
        o.setAuteurType(auteur.type());
        o.setContenu(contenu.trim());
        return repository.save(o);
    }

    public List<Observation> lister(UUID dossierId) {
        if (dossierId == null)
            throw new IllegalArgumentException("L'identifiant du dossier est obligatoire.");
        return repository.findByDossierIdOrderByDateCreationAsc(dossierId);
    }
}
