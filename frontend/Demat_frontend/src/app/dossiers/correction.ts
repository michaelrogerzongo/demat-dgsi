import { ChampDto } from '../core/models/catalogue.model';
import { ChampValeurDto } from '../core/models/dossier.model';

export type ValeurSaisie = string | boolean | string[];

export function lireOptions(json: string | null): string[] {
  if (!json) return [];
  try {
    const lues = JSON.parse(json);
    return Array.isArray(lues) ? lues.map(String) : [];
  } catch { return []; }
}

/** Valeur déjà enregistrée, dans la forme attendue par le formulaire. */
export function valeurInitiale(champ: ChampDto, v: ChampValeurDto | undefined): ValeurSaisie {
  switch (champ.typeChamp) {
    case 'BOOLEAN': return v?.valeurBoolean === true;
    case 'CASES': return lireOptions(v?.valeurJson ?? null);
    case 'DATE': return v?.valeurDate ?? '';
    case 'NOMBRE':
    case 'MONTANT': return v?.valeurNombre != null ? String(v.valeurNombre) : '';
    default: return v?.valeurText ?? '';
  }
}

function enTexte(valeur: unknown): string {
  if (valeur === null || valeur === undefined) return '';
  if (Array.isArray(valeur)) return valeur.length ? JSON.stringify([...valeur].sort()) : '';
  return String(valeur).trim();
}

/** Seulement ce que le citoyen a changé. Une valeur vide efface l'ancienne. */
export function valeursModifiees(initiales: Record<string, unknown>, actuelles: Record<string, unknown>): Record<string, string> {
  const resultat: Record<string, string> = {};
  for (const [code, valeur] of Object.entries(actuelles)) {
    const texte = enTexte(valeur);
    if (texte !== enTexte(initiales[code])) resultat[code] = texte;
  }
  return resultat;
}
