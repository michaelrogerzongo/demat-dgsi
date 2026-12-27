package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class ProcedureVersionDto {

    private UUID id;

    @NotNull
    private Integer versionNumero;

    @NotBlank
    @Size(max = 255)
    private String libelle;

    @Size(max = 2000)
    private String description;

    @NotNull
    private LocalDate dateDebutValidite;

    private LocalDate dateFinValidite;

    private Boolean active = true;

    private List<OperationDto> operations;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Integer getVersionNumero() { return versionNumero; }
    public void setVersionNumero(Integer versionNumero) { this.versionNumero = versionNumero; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDate getDateDebutValidite() { return dateDebutValidite; }
    public void setDateDebutValidite(LocalDate dateDebutValidite) { this.dateDebutValidite = dateDebutValidite; }

    public LocalDate getDateFinValidite() { return dateFinValidite; }
    public void setDateFinValidite(LocalDate dateFinValidite) { this.dateFinValidite = dateFinValidite; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public List<OperationDto> getOperations() { return operations; }
    public void setOperations(List<OperationDto> operations) { this.operations = operations; }
}