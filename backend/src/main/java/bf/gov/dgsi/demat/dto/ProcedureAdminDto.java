package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Données reçues par l'API d'administration des procédures. */
public final class ProcedureAdminDto {

    private ProcedureAdminDto() {
    }

    /** Création : le code est fixé ici et ne changera plus. */
    public record Creation(
            @NotBlank(message = "Le code est obligatoire.")
            @Size(max = 50, message = "Le code ne doit pas dépasser 50 caractères.")
            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$",
                    message = "Le code commence par une lettre et ne contient que des lettres, chiffres et _.")
            String code,
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            Boolean active,

            UUID organisationId) {

        public Creation(String code, String libelle, String description, Boolean active) {
            this(code, libelle, description, active, null);
        }
    }

    /** Modification : pas de code (immuable), pas de statut (voir activer / désactiver). */
    public record Modification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description) {
    }
}
