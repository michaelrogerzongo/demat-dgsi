package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.Operation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OperationCircuitRepository extends JpaRepository<Operation, UUID> {

    @Query("""
        SELECT o FROM Operation o
         WHERE o.procedureVersion.id = :procedureVersionId
           AND o.active = true
         ORDER BY o.ordre ASC
        """)
    List<Operation> findAllOrdered(@Param("procedureVersionId") UUID procedureVersionId);

    @Query("""
        SELECT o FROM Operation o
         WHERE o.procedureVersion.id = :procedureVersionId
           AND o.ordre > :ordreCourant
           AND o.active = true
         ORDER BY o.ordre ASC
        """)
    List<Operation> findSuivantes(@Param("procedureVersionId") UUID procedureVersionId,
                                   @Param("ordreCourant") Integer ordreCourant);
}
