package bf.gov.dgsi.demat.utilisateur.repo;

import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, UUID> {
    List<Utilisateur> findByTypeUtilisateur(Utilisateur.TypeUtilisateur type);
    List<Utilisateur> findByActifTrue();
    Optional<Utilisateur> findByEmail(String email);
}
