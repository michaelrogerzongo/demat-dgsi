package bf.gov.dgsi.demat.procedure;

/**
 * Statut de la procédure (cas complet 0.3 + 0.4).
 *  - BROUILLON : aucune version n'a encore été publiée.
 *  - PUBLIEE   : au moins une version a été publiée via ProcedurePublicationService.
 *  - ARCHIVEE  : retirée volontairement (aucun flux à ce jour, prévu pour plus tard).
 *
 * Cohabite avec {@code Procedure.active} : {@code active} reste le mécanisme de retrait
 * du catalogue (admin), {@code statut} porte l'état sémantique piloté par la publication.
 */
public enum StatutProcedure {
    BROUILLON, PUBLIEE, ARCHIVEE
}
