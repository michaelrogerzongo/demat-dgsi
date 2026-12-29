package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

/** Ce que le destinataire voit de sa notification : rien de l'envoi (adresse, tentatives, erreurs). */
public record MaNotificationDto(UUID id, String type, String message, String reference, String statutDossier,
                                Instant date, boolean lue) {
}
