import { ChampDto } from '../core/models/catalogue.model';
import { aideUtile, disposer, lisible } from './disposition';

const champ = (libelle: string, typeChamp: ChampDto['typeChamp'] = 'TEXTE', plus: Partial<ChampDto> = {}) =>
  ({ code: libelle, libelle, typeChamp, validationRegex: null, ...plus }) as ChampDto;
const largeurs = (...c: ChampDto[]) => disposer(c, () => []).map(l => (l.large ? 'L' : 'd')).join('');

describe('disposition automatique des champs', () => {
  it('met les champs courts par deux et garde l\'ordre du manager', () => {
    const l = disposer([champ('Nom'), champ('Prénom'), champ('Naissance', 'DATE'), champ('Ville')], () => []);
    expect(l.map(x => x.champ.libelle)).toEqual(['Nom', 'Prénom', 'Naissance', 'Ville']);
    expect(l.some(x => x.large)).toBe(false);
  });

  it('ne laisse pas de trou : un champ seul prend toute la ligne, sauf une saisie courte', () => {
    expect(largeurs(champ('Nom'))).toBe('L');
    expect(largeurs(champ('Nom'), champ('Pièces', 'CASES'), champ('Ville'), champ('Pays'))).toBe('LLdd');
    expect(largeurs(champ('Nom'), champ('Prénom'), champ('Naissance', 'DATE'))).toBe('ddd');
  });

  it('donne plusieurs lignes au texte libre, sauf s\'il a une règle de format', () => {
    const [motif, regle, societe] = disposer(
      [champ('Motif de l\'absence'), champ('Motif', 'TEXTE', { validationRegex: '^.{3}$' }), champ('Raison sociale')], () => []);
    expect([motif.long, regle.long, societe.long]).toEqual([true, false, false]);
  });

  it('élargit une liste aux choix longs', () => {
    expect(disposer([champ('A', 'LISTE'), champ('B')], () => ['x'.repeat(41)])[0].large).toBe(true);
  });

  it('rend lisibles les codes, sans toucher aux sigles ni aux textes', () => {
    expect(['AVEC_MENTIONS', 'PHYSIQUE', 'B3', 'MME', 'Autre cas', 'BP 12345'].map(lisible))
      .toEqual(['Avec mentions', 'Physique', 'B3', 'MME', 'Autre cas', 'BP 12345']);
  });

  it('masque une aide qui répète le libellé, garde les autres', () => {
    const aide = (libelle: string, aideContextuelle: string | null) => aideUtile({ libelle, aideContextuelle });
    expect(aide('Prénoms', 'Prénoms du demandeur')).toBe('');
    expect(aide('Ville', null)).toBe('');
    expect(aide('Montant', 'Montant en FCFA')).toBe('Montant en FCFA');
  });
});
