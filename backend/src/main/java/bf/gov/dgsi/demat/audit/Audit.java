package bf.gov.dgsi.demat.audit;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@org.hibernate.annotations.Immutable
@Table(name = "audits", indexes = {
    @Index(name = "idx_audits_entite", columnList = "entiteType, entiteId"),
    @Index(name = "idx_audits_auteur", columnList = "auteurId"),
    @Index(name = "idx_audits_date", columnList = "dateAction"),
    @Index(name = "idx_audits_action", columnList = "action"),
    @Index(name = "idx_audits_correlation", columnList = "correlationId"),
    @Index(name = "idx_audits_session", columnList = "sessionId")
})
public class Audit {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(name = "entite_type", nullable = false, length = 50)
    private String entiteType;

    @Column(name = "entite_id", nullable = false)
    private UUID entiteId;

    @Column(nullable = false, length = 30)
    private String action;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "ancienne_valeur_json", columnDefinition = "JSONB")
    private String ancienneValeurJson;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "nouvelle_valeur_json", columnDefinition = "JSONB")
    private String nouvelleValeurJson;

    @Column(name = "auteur_id", nullable = false, length = 100)
    private String auteurId;

    @Column(name = "auteur_nom", length = 255)
    private String auteurNom;

    @Column(name = "auteur_type", nullable = false, length = 20)
    private String auteurType = "USAGER";

    @Column(name = "ip_adresse", length = 45)
    private String ipAdresse;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @Column(name = "session_id", length = 100)
    private String sessionId;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(nullable = false)
    private Boolean succes = true;

    @Column(name = "message_erreur", columnDefinition = "TEXT")
    private String messageErreur;

    @Column(name = "date_action", nullable = false, updatable = false)
    private Instant dateAction = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getEntiteType() { return entiteType; }
    public void setEntiteType(String entiteType) { this.entiteType = entiteType; }

    public UUID getEntiteId() { return entiteId; }
    public void setEntiteId(UUID entiteId) { this.entiteId = entiteId; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getAncienneValeurJson() { return ancienneValeurJson; }
    public void setAncienneValeurJson(String ancienneValeurJson) { this.ancienneValeurJson = ancienneValeurJson; }

    public String getNouvelleValeurJson() { return nouvelleValeurJson; }
    public void setNouvelleValeurJson(String nouvelleValeurJson) { this.nouvelleValeurJson = nouvelleValeurJson; }

    public String getAuteurId() { return auteurId; }
    public void setAuteurId(String auteurId) { this.auteurId = auteurId; }

    public String getAuteurNom() { return auteurNom; }
    public void setAuteurNom(String auteurNom) { this.auteurNom = auteurNom; }

    public String getAuteurType() { return auteurType; }
    public void setAuteurType(String auteurType) { this.auteurType = auteurType; }

    public String getIpAdresse() { return ipAdresse; }
    public void setIpAdresse(String ipAdresse) { this.ipAdresse = ipAdresse; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }

    public Boolean getSucces() { return succes; }
    public void setSucces(Boolean succes) { this.succes = succes; }

    public String getMessageErreur() { return messageErreur; }
    public void setMessageErreur(String messageErreur) { this.messageErreur = messageErreur; }

    public Instant getDateAction() { return dateAction; }
    public void setDateAction(Instant dateAction) { this.dateAction = dateAction; }

    @PrePersist
    protected void onCreate() {
        dateAction = Instant.now();
    }

    // PAS de @PreUpdate - cette entité est immutable (INSERT ONLY)
}