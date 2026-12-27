package bf.gov.dgsi.demat.acte.repo;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface ModeleDocumentRepository extends JpaRepository<ModeleDocument, UUID> {

    boolean existsByOrganisationIdAndNomIgnoreCase(UUID organisationId, String nom);

    /** Sans le contenu des fichiers, qui peut être lourd. */
    @Query("SELECT new bf.gov.dgsi.demat.dto.ModeleDocumentDto(m.id, m.nom, m.fichierNom, o.id, o.nom, m.dateCreation, "
            + "(SELECT COUNT(p) FROM Procedure p WHERE p.modeleDocumentId = m.id)) "
            + "FROM ModeleDocument m JOIN m.organisation o WHERE o.id IN :organisations ORDER BY o.nom, m.nom")
    List<ModeleDocumentDto> lister(@Param("organisations") Collection<UUID> organisations);

    @Query("SELECT m.organisation.id FROM ModeleDocument m WHERE m.id = :id")
    UUID organisationDe(@Param("id") UUID id);
}
