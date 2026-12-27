package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Ligne de la file d'attente d'un agent (cas complet 2.1).
 * Porte l'opération en cours, l'échéance et le délai restant, en plus
 * des informations minimales du dossier.
 */
public record LigneFileAttenteDto(
        UUID historiqueId,
        UUID dossierId,
        String dossierReference,
        String usagerNom,
        UUID procedureVersionId,
        String procedureCode,
        UUID operationId,
        String operationCode,
        String operationLibelle,
        Integer operationOrdre,
        Instant arrivee,
        Instant echeance,
        Long delaiRestantJours,
        String prisEnChargeParId,
        String prisEnChargeParNom) {
}
