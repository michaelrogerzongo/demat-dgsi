package bf.gov.dgsi.demat.acte;

import bf.gov.dgsi.demat.dossier.Dossier;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "actes_delivres", indexes = {
    @Index(name = "idx_actes_delivres_dossier_id", columnList = "dossierId"),
    @Index(name = "idx_actes_delivres_reference", columnList = "reference"),
    @Index(name = "idx_actes_delivres_type_acte", columnList = "typeActe"),
    @Index(name = "idx_actes_delivres_date_delivrance", columnList = "dateDelivrance"),
    @Index(name = "idx_actes_delivres_statut", columnList = "statut")
})
public class ActeDelivre {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private Dossier dossier;

    @Column(name = "type_acte", nullable = false, length = 50)
    private String typeActe;

    @Column(nullable = false, unique = true, length = 100)
    private String reference;

    @Column(nullable = false, length = 255)
    private String libelle;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "contenu_json", columnDefinition = "JSONB")
    private String contenuJson;

    @Column(name = "fichier_nom", length = 255)
    private String fichierNom;

    @Column(name = "fichier_type", length = 100)
    private String fichierType;

    @Column(name = "fichier_taille")
    private Long fichierTaille;

    @Column(name = "fichier_donnees", columnDefinition = "BYTEA")
    private byte[] fichierDonnees;

    @Column(name = "date_delivrance", nullable = false)
    private Instant dateDelivrance = Instant.now();

    @Column(name = "date_expiration")
    private Instant dateExpiration;

    @Column(name = "agent_delivreur_id", length = 100)
    private String agentDelivreurId;

    @Column(name = "agent_delivreur_nom", length = 255)
    private String agentDelivreurNom;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutActe statut = StatutActe.VALIDE;

    @Column(name = "motif_revocation", columnDefinition = "TEXT")
    private String motifRevocation;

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

    public byte[] getFichierDonnees() { return fichierDonnees; }
    public void setFichierDonnees(byte[] fichierDonnees) { this.fichierDonnees = fichierDonnees; }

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
        dateDelivrance = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        dateModification = Instant.now();
    }
}