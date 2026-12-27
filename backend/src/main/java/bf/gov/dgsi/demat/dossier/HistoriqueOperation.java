package bf.gov.dgsi.demat.dossier;

import bf.gov.dgsi.demat.procedure.Operation;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "historique_operations", indexes = {
    @Index(name = "idx_historique_operations_dossier_id", columnList = "dossier_id"),
    @Index(name = "idx_historique_operations_operation_id", columnList = "operation_id"),
    @Index(name = "idx_historique_operations_echeance", columnList = "echeance")
})
public class HistoriqueOperation {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private Dossier dossier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Column(name = "numero_ordre", nullable = false)
    private Integer numeroOrdre;

    @Column(nullable = false)
    private Instant arrivee = Instant.now();

    private Instant echeance;

    @Column(name = "pris_en_charge_par_id", length = 100)
    private String prisEnChargeParId;

    @Column(name = "pris_en_charge_par_nom", length = 255)
    private String prisEnChargeParNom;

    @Column(name = "pris_en_charge_le")
    private Instant prisEnChargeLe;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private DecisionOperation decision;

    @Column(columnDefinition = "TEXT")
    private String commentaire;

    @Column(name = "date_decision")
    private Instant dateDecision;

    @Column(nullable = false)
    private Boolean courante = true;

    @Column(name = "escalade_envoyee_le")
    private Instant escaladeEnvoyeeLe;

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

    public Dossier getDossier() { return dossier; }
    public void setDossier(Dossier dossier) { this.dossier = dossier; }

    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }

    public Integer getNumeroOrdre() { return numeroOrdre; }
    public void setNumeroOrdre(Integer numeroOrdre) { this.numeroOrdre = numeroOrdre; }

    public Instant getArrivee() { return arrivee; }
    public void setArrivee(Instant arrivee) { this.arrivee = arrivee; }

    public Instant getEcheance() { return echeance; }
    public void setEcheance(Instant echeance) { this.echeance = echeance; }

    public String getPrisEnChargeParId() { return prisEnChargeParId; }
    public void setPrisEnChargeParId(String v) { this.prisEnChargeParId = v; }

    public String getPrisEnChargeParNom() { return prisEnChargeParNom; }
    public void setPrisEnChargeParNom(String v) { this.prisEnChargeParNom = v; }

    public Instant getPrisEnChargeLe() { return prisEnChargeLe; }
    public void setPrisEnChargeLe(Instant v) { this.prisEnChargeLe = v; }

    public DecisionOperation getDecision() { return decision; }
    public void setDecision(DecisionOperation decision) { this.decision = decision; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public Instant getDateDecision() { return dateDecision; }
    public void setDateDecision(Instant dateDecision) { this.dateDecision = dateDecision; }

    public Boolean getCourante() { return courante; }
    public void setCourante(Boolean courante) { this.courante = courante; }

    public Instant getEscaladeEnvoyeeLe() { return escaladeEnvoyeeLe; }
    public void setEscaladeEnvoyeeLe(Instant v) { this.escaladeEnvoyeeLe = v; }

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
        if (arrivee == null) arrivee = Instant.now();
        dateCreation = Instant.now();
        dateModification = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        dateModification = Instant.now();
    }
}
