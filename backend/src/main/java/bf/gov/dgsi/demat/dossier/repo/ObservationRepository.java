package bf.gov.dgsi.demat.dossier.repo;

import bf.gov.dgsi.demat.dossier.Observation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ObservationRepository extends JpaRepository<Observation, UUID> {

    List<Observation> findByDossierIdOrderByDateCreationAsc(UUID dossierId);
}
