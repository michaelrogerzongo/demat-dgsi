package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "procedure_versions", indexes = {
    @Index(name = "idx_procedure_versions_procedure_id", columnList = "procedureId"),
    @Index(name = "idx_procedure_versions_dates", columnList = "dateDebutValidite, dateFinValidite")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_procedure_versions_procedure_numero", columnNames = {"procedure_id", "version_numero"})
})
public class ProcedureVersion {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedure_id", nullable = false)
    private Procedure procedure;

    @Column(name = "version_numero", nullable = false)
    private Integer versionNumero;

    @Column(nullable = false, length = 255)
    private String libelle;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "date_debut_validite", nullable = false)
    private LocalDate dateDebutValidite;

    @Column(name = "date_fin_validite")
    private LocalDate dateFinValidite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutVersion statut = StatutVersion.BROUILLON;

    @Column(name = "date_publication")
    private Instant datePublication;

    @Column(name = "modele_document_final", length = 255)
    private String modeleDocumentFinal;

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

    public Procedure getProcedure() { return procedure; }
    public void setProcedure(Procedure procedure) { this.procedure = procedure; }

    public Integer getVersionNumero() { return versionNumero; }
    public void setVersionNumero(Integer versionNumero) { this.versionNumero = versionNumero; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDate getDateDebutValidite() { return dateDebutValidite; }
    public void setDateDebutValidite(LocalDate dateDebutValidite) { this.dateDebutValidite = dateDebutValidite; }

    public LocalDate getDateFinValidite() { return dateFinValidite; }
    public void setDateFinValidite(LocalDate dateFinValidite) { this.dateFinValidite = dateFinValidite; }

    public StatutVersion getStatut() { return statut; }
    public void setStatut(StatutVersion statut) { this.statut = statut; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }

    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }

    public Instant getDatePublication() { return datePublication; }
    public void setDatePublication(Instant datePublication) { this.datePublication = datePublication; }

    public String getModeleDocumentFinal() { return modeleDocumentFinal; }
    public void setModeleDocumentFinal(String modeleDocumentFinal) { this.modeleDocumentFinal = modeleDocumentFinal; }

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