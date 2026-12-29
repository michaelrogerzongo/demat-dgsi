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

    long countByActifTrue();

    /** Agents actifs qu'aucune organisation n'a encore placés, sans compter la personne connectée. */
    @org.springframework.data.jpa.repository.Query("""
        SELECT count(u) FROM Utilisateur u
         WHERE u.actif = true AND u.id <> :moi
           AND u.typeUtilisateur = bf.gov.dgsi.demat.utilisateur.Utilisateur.TypeUtilisateur.AGENT
           AND NOT EXISTS (SELECT a.id FROM Affectation a WHERE a.utilisateur = u AND a.active = true)
        """)
    long compterAgentsSansRole(@org.springframework.data.repository.query.Param("moi") UUID moi);
}
