package bf.gov.dgsi.demat.utilisateur.repo;

import bf.gov.dgsi.demat.utilisateur.Affectation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AffectationRepository extends JpaRepository<Affectation, UUID> {
    List<Affectation> findByUtilisateurId(UUID utilisateurId);
    List<Affectation> findByUtilisateurIdAndActiveTrue(UUID utilisateurId);
    List<Affectation> findByOrganisationId(UUID organisationId);
    boolean existsByUtilisateurIdAndOrganisationIdAndProfilId(UUID utilisateurId, UUID organisationId, UUID profilId);
}
