package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OperationDocumentExigeRepository extends JpaRepository<OperationDocumentExige, UUID> {

    List<OperationDocumentExige> findByOperationId(UUID operationId);

    List<OperationDocumentExige> findByOperationIdIn(List<UUID> operationIds);

    boolean existsByOperationIdAndTypeDocumentId(UUID operationId, UUID typeDocumentId);

    boolean existsByTypeDocumentId(UUID typeDocumentId);

    void deleteByOperationId(UUID operationId);
}
