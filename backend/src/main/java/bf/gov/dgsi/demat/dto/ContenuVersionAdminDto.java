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

/** Éditeur de version : opérations et champs d'une version de procédure. */
public final class ContenuVersionAdminDto {

    private ContenuVersionAdminDto() {
    }

    // ---------------------------------------------------------------- lecture

    public record ChampVue(UUID id, String code, String libelle, String description, String typeChamp,
                           String optionsJson, List<ValidationVue> validations,
                           int ordre, boolean estObligatoire, boolean estVisible, boolean estEnLigne,
                           String valeurDefaut, String aideContextuelle, boolean active) {
    }

    public record ValidationVue(UUID id, String type, String parametre, String message, int ordre) {
    }

    public record ValidationRule(
            @NotBlank(message = "Le type de validation est obligatoire.")
            String type,
            @Size(max = 500, message = "Le paramètre est trop long.")
            String parametre,
            @Size(max = 500, message = "Le message est trop long.")
            String message) {
    }

    public record OperationVue(UUID id, String code, String libelle, String description, int ordre,
                               String typeOperation, boolean estObligatoire, boolean active,
                               Integer delaiJours, UUID regleEscaladeId, String regleEscaladeNom,
                               List<IntervenantVue> intervenants,
                               List<DocumentExigeVue> documentsExiges,
                               List<ChampVue> champs) {
    }

    public record IntervenantVue(UUID id, UUID utilisateurId, String utilisateurNom) {
    }

    public record DocumentExigeVue(UUID id, UUID typeDocumentId, String typeDocumentNom) {
    }

    /** Contenu d'une version et indication de modifiabilité (avec la raison si elle est verrouillée). */
    public record Contenu(String procedure, int numero, String statut, boolean modifiable,
                          String raisonVerrou, List<OperationVue> operations) {
    }

    // ---------------------------------------------------------------- écriture : opérations

    public record OperationCreation(
            @NotBlank(message = "Le code de l'opération est obligatoire.")
            @Size(max = 50, message = "Le code ne doit pas dépasser 50 caractères.")
            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$",
                    message = "Le code commence par une lettre et ne contient que des lettres, chiffres et _.")
            String code,
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            String typeOperation,
            Boolean estObligatoire,
            @Min(value = 0, message = "Le délai ne peut pas être négatif.")
            @Max(value = 365, message = "Le délai ne peut pas dépasser 365 jours.")
            Integer delaiJours,
            UUID regleEscaladeId) {
    }

    /** Le code d'une opération ne change plus après sa création. */
    public record OperationModification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            String typeOperation,
            Boolean estObligatoire,
            Boolean active,
            @Min(value = 0, message = "Le délai ne peut pas être négatif.")
            @Max(value = 365, message = "Le délai ne peut pas dépasser 365 jours.")
            Integer delaiJours,
            UUID regleEscaladeId) {
    }

    // ---------------------------------------------------------------- écriture : champs

    public record ChampCreation(
            @NotBlank(message = "Le code du champ est obligatoire.")
            @Size(max = 50, message = "Le code ne doit pas dépasser 50 caractères.")
            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$",
                    message = "Le code commence par une lettre et ne contient que des lettres, chiffres et _.")
            String code,
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            @NotBlank(message = "Le type du champ est obligatoire.")
            String typeChamp,
            /** Pour un champ de type LISTE : les choix proposés. */
            List<@Size(max = 200, message = "Une option ne doit pas dépasser 200 caractères.") String> options,
            List<ValidationRule> validations,
            Boolean estObligatoire,
            Boolean estVisible,
            Boolean estEnLigne,
            @Size(max = 2000, message = "La valeur par défaut est trop longue.")
            String valeurDefaut,
            @Size(max = 2000, message = "L'aide est trop longue.")
            String aideContextuelle) {
    }

    /** Le code d'un champ ne change plus après sa création. */
    public record ChampModification(
            @NotBlank(message = "Le libellé est obligatoire.")
            @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères.")
            String libelle,
            @Size(max = 2000, message = "La description ne doit pas dépasser 2000 caractères.")
            String description,
            @NotBlank(message = "Le type du champ est obligatoire.")
            String typeChamp,
            List<@Size(max = 200, message = "Une option ne doit pas dépasser 200 caractères.") String> options,
            List<ValidationRule> validations,
            Boolean estObligatoire,
            Boolean estVisible,
            Boolean estEnLigne,
            @Size(max = 2000, message = "La valeur par défaut est trop longue.")
            String valeurDefaut,
            @Size(max = 2000, message = "L'aide est trop longue.")
            String aideContextuelle,
            Boolean active) {
    }

    // ---------------------------------------------------------------- ordre et déplacement

    /** Nouvel ordre : la liste complète des identifiants, dans l'ordre voulu. */
    public record NouvelOrdre(
            @NotEmpty(message = "La liste des identifiants est obligatoire.")
            List<@NotNull(message = "Identifiant manquant.") UUID> ids) {
    }

    /** Déplace un champ dans une opération (éventuellement une autre) à une position (0 = premier). */
    public record Deplacement(
            @NotNull(message = "L'opération cible est obligatoire.") UUID operationCibleId,
            @Min(value = 0, message = "La position ne peut pas être négative.") int position) {
    }

    // ---------------------------------------------------------------- types disponibles

    public record Type(String code, String libelle) {
    }

    public record Types(List<Type> typesChamp, List<Type> typesOperation) {
    }
}
