package bf.gov.dgsi.demat.document;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Référentiel des types de documents (cas complet 0.2).
 * Commun à toutes les organisations ; seul le SuperAdmin le modifie.
 * Formats autorisés : liste séparée par des virgules ("pdf,jpg,png").
 */
@Entity
@Table(name = "types_documents", uniqueConstraints = {
    @UniqueConstraint(name = "uk_types_documents_nom", columnNames = "nom")
})
public class TypeDocument {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(nullable = false, length = 255)
    private String nom;

    @Column(name = "formats_autorises", nullable = false, length = 500)
    private String formatsAutorises;

    @Column(name = "taille_max_mo", nullable = false)
    private Integer tailleMaxMo;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getFormatsAutorises() { return formatsAutorises; }
    public void setFormatsAutorises(String formatsAutorises) { this.formatsAutorises = formatsAutorises; }

    public Integer getTailleMaxMo() { return tailleMaxMo; }
    public void setTailleMaxMo(Integer tailleMaxMo) { this.tailleMaxMo = tailleMaxMo; }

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
