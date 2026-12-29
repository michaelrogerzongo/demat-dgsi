package bf.gov.dgsi.demat.organisation.repo;

import bf.gov.dgsi.demat.organisation.Organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OrganisationRepository extends JpaRepository<Organisation, UUID> {
    List<Organisation> findByParentId(UUID parentId);
    List<Organisation> findByParentIsNull();
    boolean existsByNom(String nom);

    long countByActiveTrue();
}
