package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Payload d'annulation ou revocation d'un acte : le motif est obligatoire. */
public class MotifRevocationDto {

    @NotBlank(message = "Le motif est obligatoire.")
    @Size(max = 2000)
    private String motif;

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
}
