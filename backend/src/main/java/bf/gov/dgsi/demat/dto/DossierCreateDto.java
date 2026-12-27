package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Création d'un dossier.
 * La référence (D-0042) est générée côté serveur (séquence PostgreSQL, V7).
 */
public class DossierCreateDto {

    @NotNull
    private UUID procedureVersionId;

    @NotBlank
    @Size(max = 100)
    private String usagerId;

    @Size(max = 255)
    private String usagerNom;

    @Size(max = 255)
    private String usagerEmail;

    @Size(max = 50)
    private String usagerTelephone;

    public UUID getProcedureVersionId() { return procedureVersionId; }
    public void setProcedureVersionId(UUID procedureVersionId) { this.procedureVersionId = procedureVersionId; }

    public String getUsagerId() { return usagerId; }
    public void setUsagerId(String usagerId) { this.usagerId = usagerId; }

    public String getUsagerNom() { return usagerNom; }
    public void setUsagerNom(String usagerNom) { this.usagerNom = usagerNom; }

    public String getUsagerEmail() { return usagerEmail; }
    public void setUsagerEmail(String usagerEmail) { this.usagerEmail = usagerEmail; }

    public String getUsagerTelephone() { return usagerTelephone; }
    public void setUsagerTelephone(String usagerTelephone) { this.usagerTelephone = usagerTelephone; }
}
