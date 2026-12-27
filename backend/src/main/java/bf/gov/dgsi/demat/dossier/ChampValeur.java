package bf.gov.dgsi.demat.dossier;

import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "champ_valeurs", indexes = {
    @Index(name = "idx_champ_valeurs_dossier_id", columnList = "dossierId"),
    @Index(name = "idx_champ_valeurs_champ_id", columnList = "champId"),
    @Index(name = "idx_champ_valeurs_operation_id", columnList = "operationId")
})
public class ChampValeur {

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private Dossier dossier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "champ_id", nullable = false)
    private Champ champ;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Column(name = "valeur_text", columnDefinition = "TEXT")
    private String valeurText;

    @Column(name = "valeur_nombre", precision = 20, scale = 6)
    private BigDecimal valeurNombre;

    @Column(name = "valeur_date")
    private LocalDate valeurDate;

    @Column(name = "valeur_boolean")
    private Boolean valeurBoolean;

    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    @Column(name = "valeur_json", columnDefinition = "JSONB")
    private String valeurJson;

    @Column(name = "fichier_nom", length = 255)
    private String fichierNom;

    @Column(name = "fichier_type", length = 100)
    private String fichierType;

    @Column(name = "fichier_taille")
    private Long fichierTaille;

    @Column(name = "fichier_donnees", columnDefinition = "BYTEA")
    private byte[] fichierDonnees;

    @Column(nullable = false)
    private Boolean courante = true;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    @Column(name = "modifie_par", length = 100)
    private String modifiePar;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Dossier getDossier() { return dossier; }
    public void setDossier(Dossier dossier) { this.dossier = dossier; }

    public Champ getChamp() { return champ; }
    public void setChamp(Champ champ) { this.champ = champ; }

    public Operation getOperation() { return operation; }
    public void setOperation(Operation operation) { this.operation = operation; }

    public String getValeurText() { return valeurText; }
    public void setValeurText(String valeurText) { this.valeurText = valeurText; }

    public BigDecimal getValeurNombre() { return valeurNombre; }
    public void setValeurNombre(BigDecimal valeurNombre) { this.valeurNombre = valeurNombre; }

    public LocalDate getValeurDate() { return valeurDate; }
    public void setValeurDate(LocalDate valeurDate) { this.valeurDate = valeurDate; }

    public Boolean getValeurBoolean() { return valeurBoolean; }
    public void setValeurBoolean(Boolean valeurBoolean) { this.valeurBoolean = valeurBoolean; }

    public String getValeurJson() { return valeurJson; }
    public void setValeurJson(String valeurJson) { this.valeurJson = valeurJson; }

    public String getFichierNom() { return fichierNom; }
    public void setFichierNom(String fichierNom) { this.fichierNom = fichierNom; }

    public String getFichierType() { return fichierType; }
    public void setFichierType(String fichierType) { this.fichierType = fichierType; }

    public Long getFichierTaille() { return fichierTaille; }
    public void setFichierTaille(Long fichierTaille) { this.fichierTaille = fichierTaille; }

    public byte[] getFichierDonnees() { return fichierDonnees; }
    public void setFichierDonnees(byte[] fichierDonnees) { this.fichierDonnees = fichierDonnees; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public Boolean getCourante() { return courante; }
    public void setCourante(Boolean courante) { this.courante = courante; }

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