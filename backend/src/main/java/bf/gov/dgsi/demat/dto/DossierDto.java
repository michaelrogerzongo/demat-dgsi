package bf.gov.dgsi.demat.dto;

import bf.gov.dgsi.demat.dossier.StatutDossier;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class DossierDto {

    private UUID id;

    private Long revision;

    private String reference;

    private UUID procedureVersionId;

    private String procedureCode;

    private String usagerId;

    private String usagerNom;

    private String usagerEmail;

    private String usagerTelephone;

    private StatutDossier statut;

    private UUID operationCouranteId;

    private Instant dateDepot;

    private Instant dateDerniereModification;

    private Instant dateCloture;

    private String motifRejet;

    private String agentInstructeurId;

    private String agentInstructeurNom;

    private List<ChampValeurDto> champValeurs;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Long getRevision() { return revision; }
    public void setRevision(Long revision) { this.revision = revision; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public UUID getProcedureVersionId() { return procedureVersionId; }
    public void setProcedureVersionId(UUID procedureVersionId) { this.procedureVersionId = procedureVersionId; }

    public String getProcedureCode() { return procedureCode; }
    public void setProcedureCode(String procedureCode) { this.procedureCode = procedureCode; }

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

    public UUID getOperationCouranteId() { return operationCouranteId; }
    public void setOperationCouranteId(UUID operationCouranteId) { this.operationCouranteId = operationCouranteId; }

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

    public List<ChampValeurDto> getChampValeurs() { return champValeurs; }
    public void setChampValeurs(List<ChampValeurDto> champValeurs) { this.champValeurs = champValeurs; }
}
