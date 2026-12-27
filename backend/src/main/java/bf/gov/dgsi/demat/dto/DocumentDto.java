package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

/** Vue d'un document rattaché à un dossier. */
public record DocumentDto(
        UUID id,
        String reference,
        String titre,
        String fichierNom,
        String fichierType,
        Long fichierTaille,
        UUID typeDocumentId,
        String typeDocumentNom,
        String statut,
        Instant dateCreation) {
}
