package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public class NotificationDto {

    private UUID id;

    @NotBlank
    @Size(max = 100)
    private String destinataireId;

    @Size(max = 255)
    private String destinataireEmail;

    @Size(max = 50)
    private String destinataireTelephone;

    @NotBlank
    @Size(max = 30)
    private String typeNotification;

    @NotBlank
    @Size(max = 30)
    private String canal;

    @NotBlank
    @Size(max = 255)
    private String sujet;

    @NotBlank
    private String corps;

    private String metadonneesJson;

    @NotNull
    private Integer priorite = 0;

    @NotBlank
    @Size(max = 30)
    private String statut = "EN_ATTENTE";

    @NotNull
    private Integer tentatives = 0;

    @NotNull
    private Integer maxTentatives = 3;

    private Instant dernierEssai;

    private Instant dateEnvoi;

    @Size(max = 2000)
    private String erreurMessage;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getDestinataireId() { return destinataireId; }
    public void setDestinataireId(String destinataireId) { this.destinataireId = destinataireId; }

    public String getDestinataireEmail() { return destinataireEmail; }
    public void setDestinataireEmail(String destinataireEmail) { this.destinataireEmail = destinataireEmail; }

    public String getDestinataireTelephone() { return destinataireTelephone; }
    public void setDestinataireTelephone(String destinataireTelephone) { this.destinataireTelephone = destinataireTelephone; }

    public String getTypeNotification() { return typeNotification; }
    public void setTypeNotification(String typeNotification) { this.typeNotification = typeNotification; }

    public String getCanal() { return canal; }
    public void setCanal(String canal) { this.canal = canal; }

    public String getSujet() { return sujet; }
    public void setSujet(String sujet) { this.sujet = sujet; }

    public String getCorps() { return corps; }
    public void setCorps(String corps) { this.corps = corps; }

    public String getMetadonneesJson() { return metadonneesJson; }
    public void setMetadonneesJson(String metadonneesJson) { this.metadonneesJson = metadonneesJson; }

    public Integer getPriorite() { return priorite; }
    public void setPriorite(Integer priorite) { this.priorite = priorite; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public Integer getTentatives() { return tentatives; }
    public void setTentatives(Integer tentatives) { this.tentatives = tentatives; }

    public Integer getMaxTentatives() { return maxTentatives; }
    public void setMaxTentatives(Integer maxTentatives) { this.maxTentatives = maxTentatives; }

    public Instant getDernierEssai() { return dernierEssai; }
    public void setDernierEssai(Instant dernierEssai) { this.dernierEssai = dernierEssai; }

    public Instant getDateEnvoi() { return dateEnvoi; }
    public void setDateEnvoi(Instant dateEnvoi) { this.dateEnvoi = dateEnvoi; }

    public String getErreurMessage() { return erreurMessage; }
    public void setErreurMessage(String erreurMessage) { this.erreurMessage = erreurMessage; }
}