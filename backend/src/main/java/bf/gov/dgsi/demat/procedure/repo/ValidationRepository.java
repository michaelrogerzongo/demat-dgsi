package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.Validation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ValidationRepository extends JpaRepository<Validation, UUID> {

    List<Validation> findByChampIdOrderByOrdreAsc(UUID champId);

    /** Pour batcher les lookups : un seul SELECT IN pour plusieurs champs. */
    List<Validation> findByChampIdInOrderByChampIdAscOrdreAsc(List<UUID> champIds);

    void deleteByChampId(UUID champId);
}
