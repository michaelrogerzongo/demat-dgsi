package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.Operation;
import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.procedure.Champ;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ChampRepository extends JpaRepository<Champ, UUID> {

    List<Champ> findByOperationOrderByOrdre(Operation operation);

    Champ findByOperationAndCode(Operation operation, String code);
}