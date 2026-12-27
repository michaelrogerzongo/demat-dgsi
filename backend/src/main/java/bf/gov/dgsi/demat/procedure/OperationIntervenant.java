package bf.gov.dgsi.demat.procedure;

import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Association M2M entre une opération et un utilisateur (agent intervenant).
 * Le cas complet (page 4) : « les intervenants de l'opération 2 sont Awa et Salimata ».
 */
@Entity
@Table(name = "operation_intervenants",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_operation_intervenants", columnNames = {"operation_id", "utilisateur_id"})
    },
    indexes = {
        @Index(name = "idx_operation_intervenants_operation_id", columnList = "operationId"),
        @Index(name = "idx_operation_intervenants_utilisateur_id", columnList = "utilisateurId")
    })
public class OperationIntervenant {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }

    public Utilisateur getUtilisateur() { return utilisateur; }
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    @PrePersist
    protected void onCreate() {
        dateCreation = Instant.now();
    }
}
