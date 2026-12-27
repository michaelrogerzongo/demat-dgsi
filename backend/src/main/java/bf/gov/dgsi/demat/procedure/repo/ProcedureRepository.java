package bf.gov.dgsi.demat.procedure.repo;

import java.util.UUID;
import bf.gov.dgsi.demat.procedure.Procedure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProcedureRepository extends JpaRepository<Procedure, UUID> {

    Procedure findByCode(String code);

    boolean existsByResponsableId(UUID responsableId);
    java.util.List<Procedure> findByResponsableId(UUID responsableId);
    java.util.List<Procedure> findByModeleDocumentId(UUID modeleDocumentId);
    boolean existsByCode(String code);
}