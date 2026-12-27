package bf.gov.dgsi.demat.procedure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "champs", indexes = {
    @Index(name = "idx_champs_operation_id", columnList = "operationId"),
    @Index(name = "idx_champs_ordre", columnList = "operationId, ordre"),
    @Index(name = "idx_champs_type", columnList = "typeChamp")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_champs_operation_code", columnNames = {"operation_id", "code"})
})
public class Champ {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 255)
    private String libelle;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_champ", nullable = false, length = 30)
    private TypeChamp typeChamp;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "options_json", columnDefinition = "JSONB")
    private String optionsJson;

    @OneToMany(mappedBy = "champ", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("ordre ASC")
    private List<Validation> validations = new ArrayList<>();

    @Column(nullable = false)
    private Integer ordre = 0;

    @Column(name = "est_obligatoire", nullable = false)
    private Boolean estObligatoire = false;

    @Column(name = "est_visible", nullable = false)
    private Boolean estVisible = true;

    @Column(name = "est_en_ligne", nullable = false)
    private Boolean estEnLigne = true;

    @Column(name = "valeur_defaut", columnDefinition = "TEXT")
    private String valeurDefaut;

    @Column(name = "aide_contextuelle", columnDefinition = "TEXT")
    private String aideContextuelle;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    @Column(name = "cree_par", length = 100)
    private String creePar;

    @Column(name = "modifie_par", length = 100)
    private String modifiePar;

    public enum TypeChamp {
        TEXTE, NOMBRE, DATE, BOOLEAN, LISTE, CASES, FICHIER, MONTANT, EMAIL, TELEPHONE;

        /** Le manager définit les valeurs proposées (une seule ou plusieurs réponses). */
        public boolean aDesOptions() {
            return this == LISTE || this == CASES;
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public TypeChamp getTypeChamp() { return typeChamp; }
    public void setTypeChamp(TypeChamp typeChamp) { this.typeChamp = typeChamp; }

    public String getOptionsJson() { return optionsJson; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }

    public List<Validation> getValidations() { return validations; }
    public void setValidations(List<Validation> validations) { this.validations = validations; }

    /**
     * Dérivé : première validation REGEX (compat avec le contrat public ChampDto.
     * et CatalogueMapper, qui continuent de lire validationRegex / validationMessage).
     */
    public String getValidationRegex() {
        return validations.stream()
                .filter(v -> v.getType() == Validation.TypeValidation.REGEX)
                .map(Validation::getParametre)
                .findFirst().orElse(null);
    }

    /** Dérivé : message de la première validation REGEX. */
    public String getValidationMessage() {
        return validations.stream()
                .filter(v -> v.getType() == Validation.TypeValidation.REGEX)
                .map(Validation::getMessage)
                .findFirst().orElse(null);
    }

    public Integer getOrdre() { return ordre; }
    public void setOrdre(Integer ordre) { this.ordre = ordre; }

    public Boolean getEstObligatoire() { return estObligatoire; }
    public void setEstObligatoire(Boolean estObligatoire) { this.estObligatoire = estObligatoire; }

    public Boolean getEstVisible() { return estVisible; }
    public void setEstVisible(Boolean estVisible) { this.estVisible = estVisible; }

    public Boolean getEstEnLigne() { return estEnLigne; }
    public void setEstEnLigne(Boolean estEnLigne) { this.estEnLigne = estEnLigne; }

    public String getValeurDefaut() { return valeurDefaut; }
    public void setValeurDefaut(String valeurDefaut) { this.valeurDefaut = valeurDefaut; }

    public String getAideContextuelle() { return aideContextuelle; }
    public void setAideContextuelle(String aideContextuelle) { this.aideContextuelle = aideContextuelle; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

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
    }

    @PreUpdate
    protected void onUpdate() {
        dateModification = Instant.now();
    }
}