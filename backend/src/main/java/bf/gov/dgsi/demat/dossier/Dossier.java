package bf.gov.dgsi.demat.dossier;

import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dossiers", indexes = {
    @Index(name = "idx_dossiers_reference", columnList = "reference"),
    @Index(name = "idx_dossiers_procedure_version_id", columnList = "procedureVersionId"),
    @Index(name = "idx_dossiers_usager_id", columnList = "usagerId"),
    @Index(name = "idx_dossiers_statut", columnList = "statut"),
    @Index(name = "idx_dossiers_operation_courante_id", columnList = "operationCouranteId"),
    @Index(name = "idx_dossiers_date_depot", columnList = "dateDepot"),
    @Index(name = "idx_dossiers_agent_instructeur_id", columnList = "agentInstructeurId")
})
public class Dossier {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Version
    @Column(nullable = false)
    private Long revision = 1L;

    @Column(nullable = false, unique = true, length = 100)
    private String reference;

    @Column(name = "code_suivi", unique = true, length = 20)
    private String codeSuivi;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "procedure_version_id", nullable = false)
    private ProcedureVersion procedureVersion;

    @Column(name = "usager_id", nullable = false, length = 100)
    private String usagerId;

    @Column(name = "usager_nom", length = 255)
    private String usagerNom;

    @Column(name = "usager_email", length = 255)
    private String usagerEmail;

    @Column(name = "usager_telephone", length = 50)
    private String usagerTelephone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutDossier statut = StatutDossier.BROUILLON;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "operation_courante_id")
    private Operation operationCourante;

    @Column(name = "date_depot")
    private Instant dateDepot;

    @Column(name = "date_derniere_modification", nullable = false)
    private Instant dateDerniereModification = Instant.now();

    @Column(name = "date_cloture")
    private Instant dateCloture;

    @Column(name = "motif_rejet", columnDefinition = "TEXT")
    private String motifRejet;

    @Column(name = "agent_instructeur_id", length = 100)
    private String agentInstructeurId;

    @Column(name = "agent_instructeur_nom", length = 255)
    private String agentInstructeurNom;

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

    public Long getRevision() { return revision; }
    public void setRevision(Long revision) { this.revision = revision; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getCodeSuivi() { return codeSuivi; }
    public void setCodeSuivi(String codeSuivi) { this.codeSuivi = codeSuivi; }

    public ProcedureVersion getProcedureVersion() { return procedureVersion; }
    public void setProcedureVersion(ProcedureVersion procedureVersion) { this.procedureVersion = procedureVersion; }

    public String getUsagerId() { return usagerId; }
    public void setUsagerId(String usagerId) { this.usagerId = usagerId; }

    public String getUsagerNom() { return usagerNom; }
    public void setUsagerNom(String usagerNom) { this.usagerNom = usagerNom; }

    public String getUsagerEmail() { return usagerEmail; }
    public void setUsagerEmail(String usagerEmail) { this.usagerEmail = usagerEmail; }

    public String getUsagerTelephone() { return usagerTelephone; }
    public void setUsagerTelephone(String usagerTelephone) { this.usagerTelephone = usagerTelephone; }

    public StatutDossier getStatut() { return statut; }
    public void setStatut(StatutDossier statut) { this.statut = statut; }

    public Operation getOperationCourante() { return operationCourante; }
    public void setOperationCourante(Operation operationCourante) { this.operationCourante = operationCourante; }

    public Instant getDateDepot() { return dateDepot; }
    public void setDateDepot(Instant dateDepot) { this.dateDepot = dateDepot; }

    public Instant getDateDerniereModification() { return dateDerniereModification; }
    public void setDateDerniereModification(Instant dateDerniereModification) { this.dateDerniereModification = dateDerniereModification; }

    public Instant getDateCloture() { return dateCloture; }
    public void setDateCloture(Instant dateCloture) { this.dateCloture = dateCloture; }

    public String getMotifRejet() { return motifRejet; }
    public void setMotifRejet(String motifRejet) { this.motifRejet = motifRejet; }

    public String getAgentInstructeurId() { return agentInstructeurId; }
    public void setAgentInstructeurId(String agentInstructeurId) { this.agentInstructeurId = agentInstructeurId; }

    public String getAgentInstructeurNom() { return agentInstructeurNom; }
    public void setAgentInstructeurNom(String agentInstructeurNom) { this.agentInstructeurNom = agentInstructeurNom; }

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
        dateDerniereModification = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        dateModification = Instant.now();
        dateDerniereModification = Instant.now();
    }
}
