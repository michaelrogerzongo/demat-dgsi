package bf.gov.dgsi.demat.acte.repo;

import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.StatutActe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ActeDelivreRepository extends JpaRepository<ActeDelivre, UUID> {

    ActeDelivre findByReference(String reference);

    List<ActeDelivre> findByDossierId(UUID dossierId);

    long countByDossierIdAndStatut(UUID dossierId, StatutActe statut);
}