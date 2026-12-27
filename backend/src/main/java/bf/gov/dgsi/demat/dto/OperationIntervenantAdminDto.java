package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Vue d'un intervenant (utilisateur lié à une opération) et payload de remplacement. */
public final class OperationIntervenantAdminDto {

    private OperationIntervenantAdminDto() {
    }

    public record Vue(UUID id, UUID utilisateurId, String utilisateurNom) {
    }

    public record Remplacement(
            @NotNull(message = "La liste des identifiants utilisateurs est obligatoire.")
            List<UUID> utilisateurIds) {
    }
}
