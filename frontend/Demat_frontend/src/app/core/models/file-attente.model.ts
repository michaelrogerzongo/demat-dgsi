/**
 * Ligne de la file d'attente d'un agent (cas complet 2.1).
 * Retournée par GET /agent/file-attente.
 */
export interface LigneFileAttente {
  historiqueId: string;
  dossierId: string;
  dossierReference: string;
  usagerNom: string | null;
  procedureVersionId: string | null;
  procedureCode: string | null;
  operationId: string | null;
  operationCode: string | null;
  operationLibelle: string | null;
  operationOrdre: number | null;
  arrivee: string;
  echeance: string | null;
  delaiRestantJours: number | null;
  prisEnChargeParId: string | null;
  prisEnChargeParNom: string | null;
}

/** Échéance la plus proche d'abord ; les étapes sans échéance à la fin. */
export function parUrgence(a: LigneFileAttente, b: LigneFileAttente): number {
  return (a.delaiRestantJours ?? Infinity) === (b.delaiRestantJours ?? Infinity)
    ? a.arrivee.localeCompare(b.arrivee)
    : (a.delaiRestantJours ?? Infinity) - (b.delaiRestantJours ?? Infinity);
}
