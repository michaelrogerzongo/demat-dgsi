package bf.gov.dgsi.demat.dto;

import java.time.Instant;

/**
 * Réponse de l'endpoint POST .../versions/{numero}/publier.
 * Décrit la version publiée et son horodatage de publication.
 */
public record ProcedurePublicationDto(
        String procedureCode,
        int versionNumero,
        String statut,
        Instant datePublication) {
}
