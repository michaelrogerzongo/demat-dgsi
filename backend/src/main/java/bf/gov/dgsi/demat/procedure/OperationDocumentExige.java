package bf.gov.dgsi.demat.procedure;

import bf.gov.dgsi.demat.document.TypeDocument;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Association M2M entre une opération et un type de document exigé.
 * Le cas complet (page 4) : « L'opération 1 exige un document, l'acte de naissance. »
 */
@Entity
@Table(name = "operation_documents_exiges",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_operation_documents_exiges",
            columnNames = {"operation_id", "type_document_id"})
    },
    indexes = {
        @Index(name = "idx_operation_documents_exiges_operation_id", columnList = "operationId"),
        @Index(name = "idx_operation_documents_exiges_type_document_id", columnList = "typeDocumentId")
    })
public class OperationDocumentExige {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "type_document_id", nullable = false)
    private TypeDocument typeDocument;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }

    public TypeDocument getTypeDocument() { return typeDocument; }
    public void setTypeDocument(TypeDocument typeDocument) { this.typeDocument = typeDocument; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    @PrePersist
    protected void onCreate() {
        dateCreation = Instant.now();
    }
}
