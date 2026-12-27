package bf.gov.dgsi.demat.document.repo;

import bf.gov.dgsi.demat.document.TypeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface TypeDocumentRepository extends JpaRepository<TypeDocument, UUID> {

    List<TypeDocument> findAllByOrderByNomAsc();
    boolean existsByNomIgnoreCase(String nom);

    java.util.Optional<TypeDocument> findByNomIgnoreCase(String nom);
}
