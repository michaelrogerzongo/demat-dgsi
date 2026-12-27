package bf.gov.dgsi.demat.dossier;

import bf.gov.dgsi.demat.procedure.Operation;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
@Table(name = "historique_etats")
public class HistoriqueEtat {

    @Id @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private Dossier dossier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operation_id")
    private Operation operation;

    @Column(name = "ancien_statut", length = 30)
    private String ancienStatut;

    @Column(name = "nouveau_statut", nullable = false, length = 30)
    private String nouveauStatut;

    @Column(columnDefinition = "TEXT")
    private String commentaire;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadonnees_json")
    private String metadonneesJson;

    @Column(name = "date_transition", nullable = false)
    private Instant dateTransition;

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

    @PrePersist
    protected void onCreate() { dateTransition = Instant.now(); }

    public UUID getId() { return id; }
    public Dossier getDossier() { return dossier; }
    public void setDossier(Dossier v) { dossier = v; }
    public Operation getOperation() { return operation; }
    public void setOperation(Operation v) { operation = v; }
    public String getAncienStatut() { return ancienStatut; }
    public void setAncienStatut(String v) { ancienStatut = v; }
    public String getNouveauStatut() { return nouveauStatut; }
    public void setNouveauStatut(String v) { nouveauStatut = v; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String v) { commentaire = v; }
    public String getMetadonneesJson() { return metadonneesJson; }
    public void setMetadonneesJson(String v) { metadonneesJson = v; }
    public Instant getDateTransition() { return dateTransition; }
    public void setDateTransition(Instant dateTransition) { this.dateTransition = dateTransition; }
    public String getAuteurId() { return auteurId; }
    public void setAuteurId(String v) { auteurId = v; }
    public String getAuteurNom() { return auteurNom; }
    public void setAuteurNom(String v) { auteurNom = v; }
    public String getAuteurType() { return auteurType; }
    public void setAuteurType(String v) { auteurType = v; }
    public String getIpAdresse() { return ipAdresse; }
    public void setIpAdresse(String v) { ipAdresse = v; }
    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String v) { userAgent = v; }
}
