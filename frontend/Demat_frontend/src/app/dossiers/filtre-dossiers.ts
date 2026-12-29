import { DossierDto } from '../core/models/dossier.model';
import { ETAT_LABEL } from '../core/etat';
import { correspond } from '../shared/filtre-listes.component';

export const PAR_PAGE = 10;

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

/** Les dossiers dont la démarche ou le numéro contient les mots cherchés. */
export function chercher(dossiers: readonly DossierDto[], mots: string, libelles: Record<string, string>): DossierDto[] {
  return dossiers.filter(d => correspond(`${libelles[d.procedureCode ?? ''] ?? d.procedureCode ?? ''} ${d.reference}`, mots.trim()));
}

/** Une page de la liste. Un numéro hors limites est ramené à la page la plus proche. */
export function paginer<T>(liste: readonly T[], page: number, parPage = PAR_PAGE) {
  const pages = Math.max(1, Math.ceil(liste.length / parPage));
  const numero = Math.min(Math.max(1, Math.trunc(page) || 1), pages);
  const debut = (numero - 1) * parPage;
  const lignes = liste.slice(debut, debut + parPage);
  return { lignes, numero, pages, de: lignes.length ? debut + 1 : 0, a: debut + lignes.length, total: liste.length };
}
