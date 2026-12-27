package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

public class HistoriqueOperationDto {

    private UUID id;
    private UUID dossierId;
    private UUID operationId;
    private String operationCode;
    private String operationLibelle;
    private Integer operationOrdre;
    private String operationType;
    private Integer numeroOrdre;
    private Instant arrivee;
    private Instant echeance;
    private String prisEnChargeParId;
    private String prisEnChargeParNom;
    private Instant prisEnChargeLe;
    private String decision;
    private String commentaire;
    private Instant dateDecision;
    private Boolean courante;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }
    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }
    public String getOperationCode() { return operationCode; }
    public void setOperationCode(String operationCode) { this.operationCode = operationCode; }
    public String getOperationLibelle() { return operationLibelle; }
    public void setOperationLibelle(String operationLibelle) { this.operationLibelle = operationLibelle; }
    public Integer getOperationOrdre() { return operationOrdre; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public void setOperationOrdre(Integer operationOrdre) { this.operationOrdre = operationOrdre; }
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
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    public Instant getDateDecision() { return dateDecision; }
    public void setDateDecision(Instant dateDecision) { this.dateDecision = dateDecision; }
    public Boolean getCourante() { return courante; }
    public void setCourante(Boolean courante) { this.courante = courante; }
}
