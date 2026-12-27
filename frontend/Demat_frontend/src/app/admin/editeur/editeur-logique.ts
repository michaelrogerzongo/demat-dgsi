import { ChampContenu, OperationContenu } from '../../core/models/editeur.model';

/**
 * Lit les options d'un champ LISTE telles que le backend les a sérialisées.
 * Pour un champ MONTANT, optionsJson est un objet : on retourne un tableau vide.
 */
export function lireOptions(optionsJson: string | null): string[] {
  if (!optionsJson) {
    return [];
  }
  try {
    const v: unknown = JSON.parse(optionsJson);
    return Array.isArray(v) ? v.filter((x): x is string => typeof x === 'string') : [];
  } catch {
    return [];
  }
}

/** Déplace un élément d'un tableau (copie), sans muter la source. */
export function deplacerElement<T>(elements: readonly T[], precedent: number, courant: number): T[] {
  const copie = [...elements];
  if (precedent < 0 || precedent >= copie.length
      || courant < 0 || courant >= copie.length
      || precedent === courant) {
    return copie;
  }
  const [element] = copie.splice(precedent, 1);
  copie.splice(courant, 0, element);
  return copie;
}

/** Réordonne les opérations (optimiste, avant l'appel serveur). */
export function reordonnerOperations(operations: readonly OperationContenu[],
                                     precedent: number, courant: number): OperationContenu[] {
  return deplacerElement(operations, precedent, courant);
}

/** Réordonne les champs d'une opération donnée. */
export function reordonnerChamps(operations: readonly OperationContenu[],
                                 operationId: string, precedent: number, courant: number): OperationContenu[] {
  return operations.map(op => op.id !== operationId
    ? op
    : { ...op, champs: deplacerElement(op.champs, precedent, courant) });
}

/**
 * Déplace un champ d'une opération vers une autre à une position donnée.
 * Utilisé quand source et cible diffèrent : la position est l'index dans la liste
 * de destination (qui ne contient pas encore le champ).
 */
export function deplacerChamp(operations: readonly OperationContenu[],
                              champId: string, operationSourceId: string, operationCibleId: string,
                              position: number): OperationContenu[] {
  const source = operations.find(op => op.id === operationSourceId);
  const champ: ChampContenu | undefined = source?.champs.find(c => c.id === champId);
  if (!source || !champ) {
    return [...operations];
  }
  const sansChamp = operations.map(op => op.id !== operationSourceId
    ? op
    : { ...op, champs: op.champs.filter(c => c.id !== champId) });

  return sansChamp.map(op => {
    if (op.id !== operationCibleId) {
      return op;
    }
    const champs = [...op.champs];
    const p = Math.max(0, Math.min(position, champs.length));
    champs.splice(p, 0, champ);
    return { ...op, champs };
  });
}

/** Types dont le manager définit les valeurs proposées. */
export function aDesOptions(typeChamp: string): boolean {
  return typeChamp === 'LISTE' || typeChamp === 'CASES';
}

/** Code technique tiré du libellé (« Langue parlée » -> LANGUE_PARLEE), unique parmi les codes pris. */
export function codeDepuisLibelle(libelle: string, pris: readonly string[]): string {
  let base = libelle.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toUpperCase()
    .replace(/[^A-Z0-9]+/g, '_').replace(/^_+|_+$/g, '').slice(0, 45);
  if (!/^[A-Z]/.test(base)) { base = base ? `CHAMP_${base}`.slice(0, 45) : 'CHAMP'; }
  const occupes = new Set(pris.map(c => c.toUpperCase()));
  let code = base;
  for (let n = 2; occupes.has(code); n++) { code = `${base}_${n}`; }
  return code;
}
