package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;

public class PriseEnChargeDto {

    @NotNull(message = "Le numéro de révision est obligatoire.")
    private Long revision;

    public Long getRevision() { return revision; }
    public void setRevision(Long revision) { this.revision = revision; }
}
