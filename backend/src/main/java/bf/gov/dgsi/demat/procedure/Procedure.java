package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "procedures", indexes = {
    @Index(name = "idx_procedures_code", columnList = "code"),
    @Index(name = "idx_procedures_active", columnList = "active")
})
public class Procedure {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 255)
    private String libelle;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutProcedure statut = StatutProcedure.BROUILLON;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organisation_id")
    private Organisation organisation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Utilisateur responsable;

    /** Faux : un dossier accepté est terminé, sans document à délivrer. */
    @Column(name = "acte_delivre", nullable = false)
    private Boolean acteDelivre = true;

    /** Le modèle Word choisi. Sans modèle, le document utilise le texte ci-dessous. */
    @Column(name = "modele_document_id")
    private UUID modeleDocumentId;

    /** Titre et texte du document délivré ; vides, un modèle standard est utilisé. */
    @Column(name = "acte_titre", length = 255)
    private String acteTitre;

    @Column(name = "acte_texte", columnDefinition = "TEXT")
    private String acteTexte;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    @Column(name = "cree_par", length = 100)
    private String creePar;

    @Column(name = "modifie_par", length = 100)
    private String modifiePar;

    public Boolean getActeDelivre() { return acteDelivre; }
    public void setActeDelivre(Boolean acteDelivre) { this.acteDelivre = acteDelivre; }

    public UUID getModeleDocumentId() { return modeleDocumentId; }
    public void setModeleDocumentId(UUID modeleDocumentId) { this.modeleDocumentId = modeleDocumentId; }

    public String getActeTitre() { return acteTitre; }
    public void setActeTitre(String acteTitre) { this.acteTitre = acteTitre; }

    public String getActeTexte() { return acteTexte; }
    public void setActeTexte(String acteTexte) { this.acteTexte = acteTexte; }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public StatutProcedure getStatut() { return statut; }
    public void setStatut(StatutProcedure statut) { this.statut = statut; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }

    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }

    public Organisation getOrganisation() { return organisation; }
    public void setOrganisation(Organisation organisation) { this.organisation = organisation; }

    public Utilisateur getResponsable() { return responsable; }
    public void setResponsable(Utilisateur responsable) { this.responsable = responsable; }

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