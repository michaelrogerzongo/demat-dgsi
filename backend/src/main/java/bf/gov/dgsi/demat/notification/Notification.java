package bf.gov.dgsi.demat.notification;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", indexes = {
    @Index(name = "idx_notifications_destinataire", columnList = "destinataireId"),
    @Index(name = "idx_notifications_statut", columnList = "statut"),
    @Index(name = "idx_notifications_type_canal", columnList = "typeNotification, canal"),
    @Index(name = "idx_notifications_date_creation", columnList = "dateCreation"),
    @Index(name = "idx_notifications_priorite", columnList = "priorite DESC, dateCreation")
})
public class Notification {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(name = "destinataire_id", nullable = false, length = 100)
    private String destinataireId;

    @Column(name = "destinataire_email", length = 255)
    private String destinataireEmail;

    @Column(name = "destinataire_telephone", length = 50)
    private String destinataireTelephone;

    @Column(name = "type_notification", nullable = false, length = 30)
    private String typeNotification;

    @Column(nullable = false, length = 30)
    private String canal;

    @Column(nullable = false, length = 255)
    private String sujet;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String corps;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "metadonnees_json", columnDefinition = "JSONB")
    private String metadonneesJson;

    @Column(nullable = false)
    private Integer priorite = 0;

    @Column(nullable = false, length = 30)
    private String statut = "EN_ATTENTE";

    @Column(nullable = false)
    private Integer tentatives = 0;

    @Column(name = "max_tentatives", nullable = false)
    private Integer maxTentatives = 3;

    @Column(name = "dernier_essai")
    private Instant dernierEssai;

    @Column(name = "date_envoi")
    private Instant dateEnvoi;

    @Column(name = "erreur_message", columnDefinition = "TEXT")
    private String erreurMessage;

    /** Quand le destinataire l'a lue dans l'application. Vide : pas encore. */
    @Column(name = "lue_le")
    private Instant lueLe;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    @Column(name = "cree_par", length = 100)
    private String creePar;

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

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public Instant getLueLe() { return lueLe; }
    public void setLueLe(Instant lueLe) { this.lueLe = lueLe; }

    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }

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