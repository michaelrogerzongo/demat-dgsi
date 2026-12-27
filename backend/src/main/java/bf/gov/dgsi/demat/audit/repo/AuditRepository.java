package bf.gov.dgsi.demat.audit.repo;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.audit.Audit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditRepository extends JpaRepository<Audit, UUID> {

    List<Audit> findByEntiteTypeAndEntiteId(String entiteType, UUID entiteId);

    List<Audit> findByAuteurId(String auteurId);

    List<Audit> findByAction(String action);

    // Requêtes triées par date décroissante (utilisées par AuditService)
    List<Audit> findByEntiteTypeAndEntiteIdOrderByDateActionDesc(String entiteType, UUID entiteId);

    List<Audit> findByAuteurIdOrderByDateActionDesc(String auteurId);

    List<Audit> findByActionOrderByDateActionDesc(String action);

    // Bornes incluses
    List<Audit> findByDateActionBetweenOrderByDateActionDesc(Instant debut, Instant fin);
}
