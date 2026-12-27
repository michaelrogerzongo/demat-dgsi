package bf.gov.dgsi.demat.document.repo;

import bf.gov.dgsi.demat.document.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByDossierIdOrderByDateCreationDesc(UUID dossierId);

    @Query("""
        SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END
          FROM Document d
         WHERE d.dossier.id = :dossierId
           AND d.typeDocumentRef.id = :typeDocumentId
        """)
    boolean existsByDossierIdAndTypeDocumentId(@Param("dossierId") UUID dossierId,
                                                @Param("typeDocumentId") UUID typeDocumentId);
}
