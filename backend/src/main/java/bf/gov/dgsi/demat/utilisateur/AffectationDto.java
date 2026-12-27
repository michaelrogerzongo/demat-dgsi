package bf.gov.dgsi.demat.utilisateur;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class AffectationDto {

    private AffectationDto() {
    }

    public record Creation(
            @NotNull UUID utilisateurId,
            @NotNull UUID organisationId,
            @NotNull UUID profilId) {
    }

    public record Vue(
            UUID id,
            UUID utilisateurId,
            String utilisateurNom,
            UUID organisationId,
            String organisationNom,
            UUID profilId,
            String profilCode,
            String profilNom,
            boolean active,
            Instant dateCreation) {
    }
}
