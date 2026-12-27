import { ProcedureDto } from '../core/models/catalogue.model';

const simplifier = (s: string) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

/** Tous les mots saisis doivent être présents, sans tenir compte des accents ni des majuscules. */
export function rechercher(procedures: readonly ProcedureDto[], saisie: string): ProcedureDto[] {
  const mots = simplifier(saisie).split(/\s+/).filter(Boolean);
  return procedures.filter(p => {
    const texte = simplifier(`${p.libelle} ${p.description ?? ''} ${p.organisationNom ?? ''}`);
    return p.active && mots.every(m => texte.includes(m));
  });
}
