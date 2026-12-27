package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.Procedure;
import java.util.UUID;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProcedureVersionRepository extends JpaRepository<ProcedureVersion, UUID> {

    ProcedureVersion findByProcedureAndVersionNumero(Procedure procedure, Integer versionNumero);

    List<ProcedureVersion> findByProcedureOrderByVersionNumero(Procedure procedure);
}