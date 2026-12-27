package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public class ProcedureDto {

    private UUID id;

    @NotBlank
    @Size(max = 50)
    private String code;

    @NotBlank
    @Size(max = 255)
    private String libelle;

    @Size(max = 2000)
    private String description;

    private Boolean active = true;
    private String organisationNom;
    // Renseignés pour l'administration seulement
    private String statut;
    private UUID organisationId;
    private UUID responsableId;
    private String responsableNom;
    private Boolean administrable;
    private Boolean configurable;

    private List<ProcedureVersionDto> versions;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public List<ProcedureVersionDto> getVersions() { return versions; }
    public void setVersions(List<ProcedureVersionDto> versions) { this.versions = versions; }

    public String getOrganisationNom() { return organisationNom; }
    public void setOrganisationNom(String organisationNom) { this.organisationNom = organisationNom; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public UUID getOrganisationId() { return organisationId; }
    public void setOrganisationId(UUID organisationId) { this.organisationId = organisationId; }

    public UUID getResponsableId() { return responsableId; }
    public void setResponsableId(UUID responsableId) { this.responsableId = responsableId; }

    public String getResponsableNom() { return responsableNom; }
    public void setResponsableNom(String responsableNom) { this.responsableNom = responsableNom; }

    public Boolean getAdministrable() { return administrable; }
    public void setAdministrable(Boolean administrable) { this.administrable = administrable; }

    public Boolean getConfigurable() { return configurable; }
    public void setConfigurable(Boolean configurable) { this.configurable = configurable; }
}
