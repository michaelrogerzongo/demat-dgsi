package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public class ChampValeurDto {

    private UUID id;

    @NotNull
    private UUID dossierId;

    @NotNull
    private UUID champId;

    @NotNull
    private UUID operationId;

    private String champCode;

    private String champLibelle;

    private String champType;

    private Integer champOrdre;

    @Size(max = 10000)
    private String valeurText;

    private BigDecimal valeurNombre;

    private LocalDate valeurDate;

    private Boolean valeurBoolean;

    private String valeurJson;

    @Size(max = 255)
    private String fichierNom;

    @Size(max = 100)
    private String fichierType;

    private Long fichierTaille;

    private Boolean courante = true;

    private Instant dateCreation;

    private Instant dateModification;

    private String modifiePar;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }

    public UUID getChampId() { return champId; }
    public void setChampId(UUID champId) { this.champId = champId; }

    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }

    public String getChampCode() { return champCode; }
    public void setChampCode(String champCode) { this.champCode = champCode; }

    public String getChampLibelle() { return champLibelle; }
    public void setChampLibelle(String champLibelle) { this.champLibelle = champLibelle; }

    public String getChampType() { return champType; }
    public void setChampType(String champType) { this.champType = champType; }

    public Integer getChampOrdre() { return champOrdre; }
    public void setChampOrdre(Integer champOrdre) { this.champOrdre = champOrdre; }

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

    public Boolean getCourante() { return courante; }
    public void setCourante(Boolean courante) { this.courante = courante; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }
}