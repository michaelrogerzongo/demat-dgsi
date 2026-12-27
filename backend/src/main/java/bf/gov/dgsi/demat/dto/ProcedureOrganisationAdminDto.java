package bf.gov.dgsi.demat.dto;

import java.util.UUID;

/** Payload de remplacement de l'organisation et du responsable d'une procédure. */
public final class ProcedureOrganisationAdminDto {

    private ProcedureOrganisationAdminDto() {
    }

    public record Remplacement(UUID organisationId, UUID responsableId) {
    }

    public record Vue(UUID organisationId, String organisationNom,
                      UUID responsableId, String responsableNom) {
    }
}
