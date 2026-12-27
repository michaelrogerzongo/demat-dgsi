package bf.gov.dgsi.demat.dossier.repo;

import bf.gov.dgsi.demat.dossier.Dossier;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Sert uniquement à savoir si une version de procédure est déjà utilisée par un dossier. */
public interface DossierVersionUsageRepository extends Repository<Dossier, UUID> {

    boolean existsByProcedureVersionId(UUID procedureVersionId);
}
