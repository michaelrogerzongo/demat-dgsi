package bf.gov.dgsi.demat.utilisateur;

import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Rattache un utilisateur à une organisation avec un profil donné.
 * Un utilisateur peut avoir plusieurs affectations (ex. RESPONSABLE + INTERVENANT).
 */
@Entity
@Table(name = "affectations",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_affectations_unique",
            columnNames = {"utilisateur_id", "organisation_id", "profil_id"})
    },
    indexes = {
        @Index(name = "idx_affectations_utilisateur", columnList = "utilisateurId"),
        @Index(name = "idx_affectations_organisation", columnList = "organisationId"),
        @Index(name = "idx_affectations_profil", columnList = "profilId")
    })
public class Affectation {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    private Utilisateur utilisateur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profil_id", nullable = false)
    private Profil profil;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Utilisateur getUtilisateur() { return utilisateur; }
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }

    public Organisation getOrganisation() { return organisation; }
    public void setOrganisation(Organisation organisation) { this.organisation = organisation; }

    public Profil getProfil() { return profil; }
    public void setProfil(Profil profil) { this.profil = profil; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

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
