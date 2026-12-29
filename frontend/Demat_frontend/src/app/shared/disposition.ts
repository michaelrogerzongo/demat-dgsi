import { ChampDto } from '../core/models/catalogue.model';

/**
 * Mise en page automatique d'un formulaire configuré par un manager.
 * Tout vient du type et du libellé des champs : aucune procédure n'est connue ici.
 */
export interface ChampDispose {
  champ: ChampDto;
  /** Occupe toute la ligne ; sinon une demi-ligne. */
  large: boolean;
  /** Texte libre sur plusieurs lignes. */
  long: boolean;
}

const TEXTE_LIBRE = /\b(motif|commentaire|description|observation|detail|justification|raison(?!s? sociale)|message|remarque|precision)/;
const TEXTE_LARGE = /\b(adresse|objet|intitule)/;
/** Une saisie courte garde une demi-ligne même quand elle est seule : une date étirée se lit mal. */
const COURTS = ['DATE', 'NOMBRE', 'MONTANT', 'TELEPHONE'];

const simple = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/_/g, ' ').trim();

/** Garde l'ordre choisi par le manager et évite les trous à droite. */
export function disposer(champs: readonly ChampDto[], options: (c: ChampDto) => string[]): ChampDispose[] {
  const lignes = champs.map(champ => {
    const nom = simple(champ.libelle);
    const texte = champ.typeChamp === 'TEXTE';
    // Une règle de format est écrite pour une seule ligne
    const long = texte && !champ.validationRegex && TEXTE_LIBRE.test(nom);
    const large = long || champ.typeChamp === 'BOOLEAN' || champ.typeChamp === 'CASES' || champ.typeChamp === 'FICHIER'
      || champ.libelle.length > 45
      || (texte && (TEXTE_LIBRE.test(nom) || TEXTE_LARGE.test(nom)))
      || (champ.typeChamp === 'LISTE' && options(champ).some(o => o.length > 40));
    return { champ, large, long };
  });
  for (let i = 0; i < lignes.length; i++) {
    if (lignes[i].large) continue;
    if (lignes[i + 1] && !lignes[i + 1].large) i++;
    else if (!COURTS.includes(lignes[i].champ.typeChamp)) lignes[i].large = true;
  }
  return lignes;
}

/** « AVEC_MENTIONS » devient « Avec mentions ». Les sigles courts (B3, MME, CNIB) et les textes déjà rédigés ne changent pas. */
export function lisible(texte: string): string {
  if (texte.length <= 4 || !/^[A-ZÀ-Ý][A-ZÀ-Ý0-9_ ]*$/.test(texte) || !/[A-ZÀ-Ý]{3}/.test(texte)) return texte;
  const t = texte.replace(/_/g, ' ').toLowerCase();
  return t.charAt(0).toUpperCase() + t.slice(1);
}

/** L'aide du champ, sauf si elle ne fait que répéter le libellé (« Prénoms du demandeur »). */
export function aideUtile(c: Pick<ChampDto, 'libelle' | 'aideContextuelle'>): string {
  const aide = c.aideContextuelle?.trim() ?? '';
  const reste = simple(aide).replace(simple(c.libelle), '').trim();
  return reste === '' || /^(du demandeur|de l'usager|du citoyen)\.?$/.test(reste) ? '' : aide;
}
