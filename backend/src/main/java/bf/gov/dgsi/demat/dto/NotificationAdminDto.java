package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

public class NotificationAdminDto {
    private UUID id;
    private String destinataireId;
    private String destinataireEmail;
    private String typeNotification;
    private String canal;
    private String sujet;
    private String corps;
    private String metadonneesJson;
    private Integer priorite;
    private String statut;
    private Integer tentatives;
    private Integer maxTentatives;
    private Instant dernierEssai;
    private Instant dateEnvoi;
    private String erreurMessage;
    private Instant dateCreation;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getDestinataireId() { return destinataireId; }
    public void setDestinataireId(String v) { this.destinataireId = v; }
    public String getDestinataireEmail() { return destinataireEmail; }
    public void setDestinataireEmail(String v) { this.destinataireEmail = v; }
    public String getTypeNotification() { return typeNotification; }
    public void setTypeNotification(String v) { this.typeNotification = v; }
    public String getCanal() { return canal; }
    public void setCanal(String v) { this.canal = v; }
    public String getSujet() { return sujet; }
    public void setSujet(String v) { this.sujet = v; }
    public String getCorps() { return corps; }
    public void setCorps(String v) { this.corps = v; }
    public String getMetadonneesJson() { return metadonneesJson; }
    public void setMetadonneesJson(String v) { this.metadonneesJson = v; }
    public Integer getPriorite() { return priorite; }
    public void setPriorite(Integer v) { this.priorite = v; }
    public String getStatut() { return statut; }
    public void setStatut(String v) { this.statut = v; }
    public Integer getTentatives() { return tentatives; }
    public void setTentatives(Integer v) { this.tentatives = v; }
    public Integer getMaxTentatives() { return maxTentatives; }
    public void setMaxTentatives(Integer v) { this.maxTentatives = v; }
    public Instant getDernierEssai() { return dernierEssai; }
    public void setDernierEssai(Instant v) { this.dernierEssai = v; }
    public Instant getDateEnvoi() { return dateEnvoi; }
    public void setDateEnvoi(Instant v) { this.dateEnvoi = v; }
    public String getErreurMessage() { return erreurMessage; }
    public void setErreurMessage(String v) { this.erreurMessage = v; }
    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant v) { this.dateCreation = v; }
}
