package bf.gov.dgsi.demat.utilisateur;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class UtilisateurDto {

    private UtilisateurDto() {
    }

    public record Modification(
            @NotBlank @Size(max = 255) String nom,
            @Email @Size(max = 255) String email,
            @Size(max = 50) String telephone,
            LocalDate dateNaissance) {
    }

    public record AffectationVue(
            UUID id,
            UUID organisationId,
            String organisationNom,
            UUID profilId,
            String profilCode,
            String profilNom,
            boolean active) {
    }

    public record Vue(
            UUID id,
            String nom,
            String email,
            String telephone,
            String typeUtilisateur,
            String numeroCnib,
            LocalDate dateNaissance,
            boolean actif,
            Instant dateCreation,
            List<AffectationVue> affectations) {
    }
}
