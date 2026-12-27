package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Administration des référentiels communs (cas complet 0.2) :
 * types d'opérations, types de documents, règles d'escalade.
 * Réservés au SUPER_ADMIN (cf. @PreAuthorize sur les contrôleurs).
 */
public final class ReferentielAdminDto {

    private ReferentielAdminDto() {
    }

    // ---------------------------------------------------------------- types d'opérations

    public record TypeOperationVue(String code, String nom, boolean active) {
    }

    public record TypeOperationCreation(
            @NotBlank(message = "Le code est obligatoire.")
            @Size(max = 50, message = "Le code ne doit pas dépasser 50 caractères.")
            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$",
                    message = "Le code commence par une lettre et ne contient que des lettres, chiffres et _.")
            String code,
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères.")
            String nom) {
    }

    public record TypeOperationModification(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères.")
            String nom,
            Boolean active) {
    }

    // ---------------------------------------------------------------- types de documents

    public record TypeDocumentVue(UUID id, String nom, List<String> formats, int tailleMaxMo) {
    }

    public record TypeDocumentCreation(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères.")
            String nom,
            @NotEmpty(message = "Au moins un format est obligatoire.")
            List<@NotBlank @Size(max = 20, message = "Un format ne doit pas dépasser 20 caractères.") String> formats,
            @NotNull(message = "La taille maximale est obligatoire.")
            @Min(value = 1, message = "La taille maximale est au moins 1 Mo.")
            @Max(value = 100, message = "La taille maximale est au plus 100 Mo.")
            Integer tailleMaxMo) {
    }

    public record TypeDocumentModification(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères.")
            String nom,
            @NotEmpty(message = "Au moins un format est obligatoire.")
            List<@NotBlank @Size(max = 20) String> formats,
            @NotNull @Min(1) @Max(100) Integer tailleMaxMo) {
    }

    // ---------------------------------------------------------------- règles d'escalade

    public record RegleEscaladeVue(UUID id, String nom, int delaiDeclenchementJours,
                                   String action, String destinataire, boolean active) {
    }

    public record RegleEscaladeCreation(
            @NotBlank(message = "Le nom est obligatoire.")
            @Size(max = 255, message = "Le nom ne doit pas dépasser 255 caractères.")
            String nom,
            @NotNull(message = "Le délai de déclenchement est obligatoire.")
            @Min(value = 1, message = "Le délai est au moins 1 jour.")
            @Max(value = 365, message = "Le délai est au plus 365 jours.")
            Integer delaiDeclenchementJours,
            @NotBlank(message = "L'action est obligatoire.")
            String action,
            @NotBlank(message = "Le destinataire est obligatoire.")
            String destinataire) {
    }

    public record RegleEscaladeModification(
            @NotBlank @Size(max = 255) String nom,
            @NotNull @Min(1) @Max(365) Integer delaiDeclenchementJours,
            @NotBlank String action,
            @NotBlank String destinataire,
            Boolean active) {
    }
}
