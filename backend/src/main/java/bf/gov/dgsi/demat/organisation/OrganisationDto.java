package bf.gov.dgsi.demat.organisation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrganisationDto {

    private OrganisationDto() {
    }

    public record Creation(
            @NotBlank @Size(max = 255) String nom,
            UUID parentId) {
    }

    public record Modification(
            @NotBlank @Size(max = 255) String nom,
            UUID parentId) {
    }

    public record Vue(
            UUID id,
            String nom,
            UUID parentId,
            String parentNom,
            boolean active,
            Instant dateCreation,
            List<Vue> enfants) {
    }
}
