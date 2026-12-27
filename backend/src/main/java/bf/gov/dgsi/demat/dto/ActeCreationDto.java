package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

/**
 * Payload de creation d'un acte. Distinct de {@link ActeDelivreDto} (DTO de vue)
 * car la reference est generee cote serveur par {@code ActeDelivreService.delivrer}
 * et ne doit pas etre fournie par le client (contrainte @NotBlank sur le DTO de vue
 * bloquait la creation -> 400 "reference must not be blank").
 * Le titre et le texte viennent du modele de la procedure, jamais du client.
 */
public class ActeCreationDto {

    @NotNull(message = "L'identifiant du dossier est obligatoire.")
    private UUID dossierId;

    private Instant dateExpiration;

    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }

    public Instant getDateExpiration() { return dateExpiration; }
    public void setDateExpiration(Instant dateExpiration) { this.dateExpiration = dateExpiration; }
}
