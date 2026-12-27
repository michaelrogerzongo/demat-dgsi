package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Référentiel des règles d'escalade (cas complet 0.2).
 * Une opération peut référencer une règle via operations.regle_escalade_id.
 * L'action et le destinataire sont des énumérations figées.
 */
@Entity
@Table(name = "regles_escalade", uniqueConstraints = {
    @UniqueConstraint(name = "uk_regles_escalade_nom", columnNames = "nom")
})
public class RegleEscalade {

    public enum ActionEscalade { ALERTE, ESCALADE, NOTIFICATION }
    public enum DestinataireEscalade { RESPONSABLE_PROCEDURE, ADMIN_ORGANISATION, SUPER_ADMIN }

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(nullable = false, length = 255)
    private String nom;

    @Column(name = "delai_declenchement_jours", nullable = false)
    private Integer delaiDeclenchementJours;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ActionEscalade action;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private DestinataireEscalade destinataire;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public Integer getDelaiDeclenchementJours() { return delaiDeclenchementJours; }
    public void setDelaiDeclenchementJours(Integer delaiDeclenchementJours) { this.delaiDeclenchementJours = delaiDeclenchementJours; }

    public ActionEscalade getAction() { return action; }
    public void setAction(ActionEscalade action) { this.action = action; }

    public DestinataireEscalade getDestinataire() { return destinataire; }
    public void setDestinataire(DestinataireEscalade destinataire) { this.destinataire = destinataire; }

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
