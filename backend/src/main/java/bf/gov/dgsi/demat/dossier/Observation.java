package bf.gov.dgsi.demat.dossier;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "observations", indexes = {
    @Index(name = "idx_observations_dossier_id", columnList = "dossier_id"),
    @Index(name = "idx_observations_date_creation", columnList = "date_creation")
})
public class Observation {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private Dossier dossier;

    @Column(name = "auteur_id", nullable = false, length = 100)
    private String auteurId;

    @Column(name = "auteur_nom", length = 255)
    private String auteurNom;

    @Column(name = "auteur_type", nullable = false, length = 20)
    private String auteurType = "AGENT";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Dossier getDossier() { return dossier; }
    public void setDossier(Dossier dossier) { this.dossier = dossier; }

    public String getAuteurId() { return auteurId; }
    public void setAuteurId(String auteurId) { this.auteurId = auteurId; }

    public String getAuteurNom() { return auteurNom; }
    public void setAuteurNom(String auteurNom) { this.auteurNom = auteurNom; }

    public String getAuteurType() { return auteurType; }
    public void setAuteurType(String auteurType) { this.auteurType = auteurType; }

    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    @PrePersist
    protected void onCreate() {
        if (dateCreation == null) dateCreation = Instant.now();
    }
}
