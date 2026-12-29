import { DossierDto } from '../core/models/dossier.model';
import { ETAT_LABEL } from '../core/etat';

/** Les statuts présents dans la liste, dans l'ordre du parcours, avec leur nombre de dossiers. */
export function statutsPresents(dossiers: readonly DossierDto[]): { code: string; libelle: string; nombre: number }[] {
  return Object.entries(ETAT_LABEL)
    .map(([code, libelle]) => ({ code, libelle, nombre: dossiers.filter(d => d.statut === code).length }))
    .filter(s => s.nombre > 0);
}

/** Les dossiers du statut choisi (tous si vide), le dernier modifié en premier. */
export function filtrer(dossiers: readonly DossierDto[], statut: string): DossierDto[] {
  const date = (d: DossierDto) => d.dateDerniereModification ?? d.dateDepot ?? '';
  return dossiers.filter(d => !statut || d.statut === statut)
    .sort((a, b) => date(b).localeCompare(date(a)) || b.reference.localeCompare(a.reference));
}
