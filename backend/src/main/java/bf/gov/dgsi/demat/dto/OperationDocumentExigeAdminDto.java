package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Vue d'un document exigé par une opération et payload de remplacement. */
public final class OperationDocumentExigeAdminDto {

    private OperationDocumentExigeAdminDto() {
    }

    public record Vue(UUID id, UUID typeDocumentId, String typeDocumentNom) {
    }

    public record Remplacement(
            @NotNull(message = "La liste des identifiants de types de documents est obligatoire.")
            List<UUID> typeDocumentIds) {
    }
}
