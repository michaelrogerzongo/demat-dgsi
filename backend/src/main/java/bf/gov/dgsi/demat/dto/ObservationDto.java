package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

public class ObservationDto {

    private UUID id;
    private UUID dossierId;
    private String auteurId;
    private String auteurNom;
    private String auteurType;
    private String contenu;
    private Instant dateCreation;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }

    public String getAuteurId() { return auteurId; }
    public void setAuteurId(String auteurId) { this.auteurId = auteurId; }

    public String getAuteurNom() { return auteurNom; }
    public void setAuteurNom(String auteurNom) { this.auteurNom = auteurNom; }

    public String getAuteurType() { return auteurType; }
    public void setAuteurType(String auteurType) { this.auteurType = auteurType; }

    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }
}
