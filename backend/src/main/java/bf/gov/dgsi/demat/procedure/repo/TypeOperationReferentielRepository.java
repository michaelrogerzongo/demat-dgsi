package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.TypeOperationReferentiel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TypeOperationReferentielRepository
        extends JpaRepository<TypeOperationReferentiel, String> {

    /** Types actifs, triés par nom — utilisés par la palette de l'éditeur. */
    List<TypeOperationReferentiel> findByActifTrueOrderByNomAsc();

    /** Tous les types, triés par nom — utilisé par l'écran d'administration (2b). */
    List<TypeOperationReferentiel> findAllByOrderByNomAsc();

    /** Vérifie l'existence d'un nom (insensible à la casse) — refus de doublon. */
    boolean existsByNomIgnoreCase(String nom);

    /** Retrouve un type par nom (insensible à la casse) — pour vérifier qu'un nom n'est pris que par soi. */
    java.util.Optional<TypeOperationReferentiel> findByNomIgnoreCase(String nom);
}
