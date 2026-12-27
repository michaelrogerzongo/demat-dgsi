package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AnnulationPubliqueDto {

    @NotBlank(message = "Le code de suivi est obligatoire.")
    private String codeSuivi;

    @Size(max = 2000, message = "Le motif ne peut pas dépasser 2000 caractères.")
    private String motif;

    public String getCodeSuivi() { return codeSuivi; }
    public void setCodeSuivi(String codeSuivi) { this.codeSuivi = codeSuivi; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
}
