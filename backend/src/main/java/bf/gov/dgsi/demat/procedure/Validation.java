package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Règle de validation typée attachée à un champ (cas complet page 4).
 * Types :
 *  - REGEX         : le paramètre est un motif d'expression régulière
 *  - LONGUEUR_MIN  : longueur minimale (paramètre entier)
 *  - LONGUEUR_MAX  : longueur maximale (paramètre entier)
 *  - DATE_MIN      : date minimale (paramètre = « aujourd'hui » ou « YYYY-MM-DD »)
 *  - DATE_MAX      : date maximale (idem)
 *  - VALEUR_MIN    : valeur numérique minimale (paramètre = décimal)
 *  - VALEUR_MAX    : valeur numérique maximale (idem)
 * L'ordre d'application est croissant. Le premier message non vide est celui qui est
 * remonté à l'utilisateur.
 */
@Entity
@Table(name = "validations", indexes = {
    @Index(name = "idx_validations_champ_id", columnList = "champId"),
    @Index(name = "idx_validations_champ_ordre", columnList = "champId, ordre")
})
public class Validation {

    public enum TypeValidation {
        REGEX, LONGUEUR_MIN, LONGUEUR_MAX,
        DATE_MIN, DATE_MAX, VALEUR_MIN, VALEUR_MAX
    }

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "champ_id", nullable = false)
    private Champ champ;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private TypeValidation type;

    @Column(length = 500)
    private String parametre;

    @Column(length = 500)
    private String message;

    @Column(nullable = false)
    private Integer ordre = 1;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Champ getChamp() { return champ; }
    public void setChamp(Champ champ) { this.champ = champ; }

    public TypeValidation getType() { return type; }
    public void setType(TypeValidation type) { this.type = type; }

    public String getParametre() { return parametre; }
    public void setParametre(String parametre) { this.parametre = parametre; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Integer getOrdre() { return ordre; }
    public void setOrdre(Integer ordre) { this.ordre = ordre; }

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
