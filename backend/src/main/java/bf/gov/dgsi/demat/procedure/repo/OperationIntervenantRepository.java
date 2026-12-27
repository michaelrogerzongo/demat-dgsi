package bf.gov.dgsi.demat.procedure.repo;

import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OperationIntervenantRepository extends JpaRepository<OperationIntervenant, UUID> {

    List<OperationIntervenant> findByOperationId(UUID operationId);

    List<OperationIntervenant> findByOperationIdIn(List<UUID> operationIds);

    boolean existsByOperationIdAndUtilisateurId(UUID operationId, UUID utilisateurId);

    boolean existsByOperationProcedureVersionIdAndUtilisateurId(UUID procedureVersionId, UUID utilisateurId);
    void deleteByOperationId(UUID operationId);

    Optional<OperationIntervenant> findFirstByUtilisateurIdAndOperationProcedureVersionProcedureOrganisationId(
            UUID utilisateurId, UUID organisationId);
}
