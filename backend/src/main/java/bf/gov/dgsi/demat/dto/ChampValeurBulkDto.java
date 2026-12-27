package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;
import java.util.UUID;

public record ChampValeurBulkDto(
        @NotNull UUID dossierId,
        @NotNull UUID operationId,
        @NotNull Map<String, String> valeurs,
        boolean verifierObligatoires) {
}
