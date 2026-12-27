package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public class ChampDto {

    private UUID id;

    @NotBlank
    @Size(max = 50)
    private String code;

    @NotBlank
    @Size(max = 255)
    private String libelle;

    @Size(max = 2000)
    private String description;

    @NotBlank
    @Size(max = 30)
    private String typeChamp;

    private String optionsJson;

    @Size(max = 500)
    private String validationRegex;

    @Size(max = 255)
    private String validationMessage;

    @NotNull
    private Integer ordre = 0;

    private Boolean estObligatoire = false;

    private Boolean estVisible = true;

    private Boolean estEnLigne = true;

    @Size(max = 2000)
    private String valeurDefaut;

    @Size(max = 2000)
    private String aideContextuelle;

    private Boolean active = true;

    private UUID operationId;

    private String operationCode;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getTypeChamp() { return typeChamp; }
    public void setTypeChamp(String typeChamp) { this.typeChamp = typeChamp; }

    public String getOptionsJson() { return optionsJson; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }

    public String getValidationRegex() { return validationRegex; }
    public void setValidationRegex(String validationRegex) { this.validationRegex = validationRegex; }

    public String getValidationMessage() { return validationMessage; }
    public void setValidationMessage(String validationMessage) { this.validationMessage = validationMessage; }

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

    public UUID getOperationId() { return operationId; }
    public void setOperationId(UUID operationId) { this.operationId = operationId; }

    public String getOperationCode() { return operationCode; }
    public void setOperationCode(String operationCode) { this.operationCode = operationCode; }
}