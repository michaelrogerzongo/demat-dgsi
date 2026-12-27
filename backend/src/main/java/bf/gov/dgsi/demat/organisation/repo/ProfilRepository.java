package bf.gov.dgsi.demat.organisation.repo;

import bf.gov.dgsi.demat.organisation.Profil;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ProfilRepository extends JpaRepository<Profil, UUID> {
    Profil findByCode(String code);
    boolean existsByCode(String code);
}
