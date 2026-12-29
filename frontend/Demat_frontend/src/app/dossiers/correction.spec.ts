import { describe, expect, it } from 'vitest';
import { ChampDto } from '../core/models/catalogue.model';
import { ChampValeurDto } from '../core/models/dossier.model';
import { valeurInitiale, valeursModifiees } from './correction';

const champ = (typeChamp: ChampDto['typeChamp']) => ({ typeChamp }) as ChampDto;
const valeur = (v: Partial<ChampValeurDto>) => v as ChampValeurDto;

describe('correction après une demande de complément', () => {
  it('reprend les valeurs déjà saisies', () => {
    expect(valeurInitiale(champ('TEXTE'), valeur({ valeurText: 'Ouedraogo' }))).toBe('Ouedraogo');
    expect(valeurInitiale(champ('NOMBRE'), valeur({ valeurNombre: 0 }))).toBe('0');
    expect(valeurInitiale(champ('DATE'), valeur({ valeurDate: '1990-05-02' }))).toBe('1990-05-02');
    expect(valeurInitiale(champ('BOOLEAN'), valeur({ valeurBoolean: true }))).toBe(true);
    expect(valeurInitiale(champ('CASES'), valeur({ valeurJson: '["A","B"]' }))).toEqual(['A', 'B']);
    expect(valeurInitiale(champ('TEXTE'), undefined)).toBe('');
  });

  it('n\'envoie que les champs changés', () => {
    expect(valeursModifiees(
      { NOM: 'Ouedraogo', AGE: '30', CHOIX: ['A', 'B'], OK: false },
      { NOM: 'Ouédraogo ', AGE: 30, CHOIX: ['B', 'A'], OK: true }
    )).toEqual({ NOM: 'Ouédraogo', OK: 'true' });
  });

  it('envoie une valeur vide quand un champ est effacé', () => {
    expect(valeursModifiees({ PRENOM: 'Awa', AGE: '30', CHOIX: ['A'] }, { PRENOM: '', AGE: null, CHOIX: [] }))
      .toEqual({ PRENOM: '', AGE: '', CHOIX: '' });
  });
});
