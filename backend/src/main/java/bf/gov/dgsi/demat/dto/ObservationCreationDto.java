package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ObservationCreationDto {

    @NotBlank(message = "Le contenu de l'observation est obligatoire.")
    @Size(max = 4000, message = "L'observation ne peut pas dépasser 4000 caractères.")
    private String contenu;

    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
}
