package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

/** Un modèle de document, sans son contenu. */
public record ModeleDocumentDto(UUID id, String nom, String fichierNom, UUID organisationId, String organisationNom,
                                Instant dateCreation, long nombreProcedures) {
}
