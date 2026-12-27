package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.RegleEscalade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RegleEscaladeRepository extends JpaRepository<RegleEscalade, UUID> {

    List<RegleEscalade> findAllByOrderByNomAsc();

    List<RegleEscalade> findByActiveTrueOrderByNomAsc();
    boolean existsByNomIgnoreCase(String nom);

    java.util.Optional<RegleEscalade> findByNomIgnoreCase(String nom);
}
