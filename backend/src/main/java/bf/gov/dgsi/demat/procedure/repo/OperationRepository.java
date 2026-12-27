package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.procedure.Operation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface OperationRepository extends JpaRepository<Operation, UUID> {

    List<Operation> findByProcedureVersionOrderByOrdre(ProcedureVersion procedureVersion);

    Operation findByProcedureVersionAndCode(ProcedureVersion procedureVersion, String code);
    /** Une règle d'escalade référencée par au moins une opération ne peut être supprimée. */
    boolean existsByRegleEscaladeId(UUID regleEscaladeId);
}