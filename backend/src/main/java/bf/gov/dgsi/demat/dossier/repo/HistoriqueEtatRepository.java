package bf.gov.dgsi.demat.dossier.repo;

import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.dossier.HistoriqueEtat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HistoriqueEtatRepository extends JpaRepository<HistoriqueEtat, UUID> {

    List<HistoriqueEtat> findByDossierIdOrderByDateTransitionDesc(UUID dossierId);

    List<HistoriqueEtat> findByAuteurId(String auteurId);

    List<HistoriqueEtat> findByNouveauStatut(String nouveauStatut);
}