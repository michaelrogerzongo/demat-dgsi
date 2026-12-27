package bf.gov.dgsi.demat.dto;

import bf.gov.dgsi.demat.procedure.StatutVersion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Données échangées par l'API d'administration des versions de procédure. */
public final class ProcedureVersionAdminDto {

    private ProcedureVersionAdminDto() {
    }

    /** Création : le numéro est attribué par le serveur, la version naît inactive. */
    public record Creation(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            @NotNull(message = "La date de début de validité est obligatoire.")
            LocalDate dateDebutValidite,
            LocalDate dateFinValidite) {
    }

    /** Modification d'une version non utilisée. Le statut passe par activer / désactiver. */
    public record Modification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            @NotNull(message = "La date de début de validité est obligatoire.")
            LocalDate dateDebutValidite,
            LocalDate dateFinValidite) {
    }

    /** Ce que l'API renvoie : aucune entité, donc aucun chargement différé à la sérialisation. */
    public record Vue(
            UUID id,
            String procedureCode,
            Integer versionNumero,
            String libelle,
            String description,
            LocalDate dateDebutValidite,
            LocalDate dateFinValidite,
            StatutVersion statut,
            boolean utilisee,
            int nombreOperations,
            Instant datePublication,
            String modeleDocumentFinal) {
    }
}
