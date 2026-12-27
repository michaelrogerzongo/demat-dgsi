package bf.gov.dgsi.demat.dto;

import bf.gov.dgsi.demat.acte.StatutActe;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public class ActeDelivreDto {

    private UUID id;

    @NotNull
    private UUID dossierId;

    @NotBlank
    @Size(max = 50)
    private String typeActe;

    @NotBlank
    @Size(max = 100)
    private String reference;

    @NotBlank
    @Size(max = 255)
    private String libelle;

    private String contenuJson;

    @Size(max = 255)
    private String fichierNom;

    @Size(max = 100)
    private String fichierType;

    private Long fichierTaille;

    private Instant dateDelivrance;

    private Instant dateExpiration;

    @Size(max = 100)
    private String agentDelivreurId;

    @Size(max = 255)
    private String agentDelivreurNom;

    private StatutActe statut = StatutActe.VALIDE;

    @Size(max = 2000)
    private String motifRevocation;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }

    public String getTypeActe() { return typeActe; }
    public void setTypeActe(String typeActe) { this.typeActe = typeActe; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getContenuJson() { return contenuJson; }
    public void setContenuJson(String contenuJson) { this.contenuJson = contenuJson; }

    public String getFichierNom() { return fichierNom; }
    public void setFichierNom(String fichierNom) { this.fichierNom = fichierNom; }

    public String getFichierType() { return fichierType; }
    public void setFichierType(String fichierType) { this.fichierType = fichierType; }

    public Long getFichierTaille() { return fichierTaille; }
    public void setFichierTaille(Long fichierTaille) { this.fichierTaille = fichierTaille; }

    public Instant getDateDelivrance() { return dateDelivrance; }
    public void setDateDelivrance(Instant dateDelivrance) { this.dateDelivrance = dateDelivrance; }

    public Instant getDateExpiration() { return dateExpiration; }
    public void setDateExpiration(Instant dateExpiration) { this.dateExpiration = dateExpiration; }

    public String getAgentDelivreurId() { return agentDelivreurId; }
    public void setAgentDelivreurId(String agentDelivreurId) { this.agentDelivreurId = agentDelivreurId; }

    public String getAgentDelivreurNom() { return agentDelivreurNom; }
    public void setAgentDelivreurNom(String agentDelivreurNom) { this.agentDelivreurNom = agentDelivreurNom; }

    public StatutActe getStatut() { return statut; }
    public void setStatut(StatutActe statut) { this.statut = statut; }

    public String getMotifRevocation() { return motifRevocation; }
    public void setMotifRevocation(String motifRevocation) { this.motifRevocation = motifRevocation; }
}