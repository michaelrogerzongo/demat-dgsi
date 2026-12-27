package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Référentiel des types d'opérations (cas complet 0.2).
 * Commun à toutes les organisations ; seul le SuperAdmin le modifie.
 * Le code (SAISIE, VALIDATION, ...) est la clé primaire et reste immuable après création.
 */
@Entity
@Table(name = "types_operations", uniqueConstraints = {
    @UniqueConstraint(name = "uk_types_operations_nom", columnNames = "nom")
})
public class TypeOperationReferentiel {

    @Id
    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 255)
    private String nom;

    @Column(nullable = false)
    private Boolean actif = true;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    public TypeOperationReferentiel() {
    }

    public TypeOperationReferentiel(String code, String nom) {
        this.code = code;
        this.nom = nom;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public Boolean getActif() { return actif; }
    public void setActif(Boolean actif) { this.actif = actif; }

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
