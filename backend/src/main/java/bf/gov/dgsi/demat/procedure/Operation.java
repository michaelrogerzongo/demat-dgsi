package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "operations", indexes = {
    @Index(name = "idx_operations_procedure_version_id", columnList = "procedureVersionId"),
    @Index(name = "idx_operations_ordre", columnList = "procedureVersionId, ordre"),
    @Index(name = "idx_operations_type", columnList = "typeOperation")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_operations_procedure_version_code", columnNames = {"procedure_version_id", "code"})
})
public class Operation {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedure_version_id", nullable = false)
    private ProcedureVersion procedureVersion;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 255)
    private String libelle;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Integer ordre = 0;

    /** Code du référentiel types_operations (FK ajoutée en V16). */
    @Column(name = "type_operation", nullable = false, length = 50)
    private String typeOperation = "SAISIE";

    @Column(name = "est_obligatoire", nullable = false)
    private Boolean estObligatoire = true;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "delai_jours")
    private Integer delaiJours;

    @Column(name = "regle_escalade_id")
    private UUID regleEscaladeId;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    @Column(name = "cree_par", length = 100)
    private String creePar;

    @Column(name = "modifie_par", length = 100)
    private String modifiePar;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public ProcedureVersion getProcedureVersion() { return procedureVersion; }
    public void setProcedureVersion(ProcedureVersion procedureVersion) { this.procedureVersion = procedureVersion; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getOrdre() { return ordre; }
    public void setOrdre(Integer ordre) { this.ordre = ordre; }

    public String getTypeOperation() { return typeOperation; }
    public void setTypeOperation(String typeOperation) { this.typeOperation = typeOperation; }

    public Boolean getEstObligatoire() { return estObligatoire; }
    public void setEstObligatoire(Boolean estObligatoire) { this.estObligatoire = estObligatoire; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public Integer getDelaiJours() { return delaiJours; }
    public void setDelaiJours(Integer delaiJours) { this.delaiJours = delaiJours; }

    public UUID getRegleEscaladeId() { return regleEscaladeId; }
    public void setRegleEscaladeId(UUID regleEscaladeId) { this.regleEscaladeId = regleEscaladeId; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }

    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }

    @PrePersist
    protected void onCreate() {
        dateCreation = Instant.now();
        dateModification = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        dateModification = Instant.now();
    }
}
