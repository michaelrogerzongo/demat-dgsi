import {
  codeDepuisLibelle,
  deplacerChamp,
  deplacerElement,
  lireOptions,
  reordonnerChamps,
  reordonnerOperations
} from './editeur-logique';
import { ChampContenu, OperationContenu } from '../../core/models/editeur.model';

function champ(id: string): ChampContenu {
  return {
    id, code: id, libelle: id, description: null, typeChamp: 'TEXTE', optionsJson: null,
    validations: [], ordre: 1, estObligatoire: false,
    estVisible: true, estEnLigne: true, valeurDefaut: null, aideContextuelle: null, active: true
  };
}

function operation(id: string, champs: ChampContenu[]): OperationContenu {
  return {
    id, code: id, libelle: id, description: null, ordre: 1, typeOperation: 'SAISIE',
    estObligatoire: true, active: true, delaiJours: null,
    regleEscaladeId: null, regleEscaladeNom: null,
    intervenants: [], documentsExiges: [],
    champs
  };
}

describe('editeur-logique', () => {
  describe('lireOptions', () => {
    it('retourne un tableau vide pour null', () => {
      expect(lireOptions(null)).toEqual([]);
    });

    it('lit un tableau JSON', () => {
      expect(lireOptions('["Oui","Non"]')).toEqual(['Oui', 'Non']);
    });

    it('tolère un JSON mal formé', () => {
      expect(lireOptions('pas du json')).toEqual([]);
    });

    it('ignore un objet JSON (options d un champ MONTANT)', () => {
      expect(lireOptions('{"devise":"XOF"}')).toEqual([]);
    });
  });

  describe('codeDepuisLibelle', () => {
    it('retire accents et espaces', () => {
      expect(codeDepuisLibelle('Langue(s) parlée(s) ', [])).toBe('LANGUE_S_PARLEE_S');
    });

    it('commence toujours par une lettre', () => {
      expect(codeDepuisLibelle('2e prénom', [])).toBe('CHAMP_2E_PRENOM');
      expect(codeDepuisLibelle('???', [])).toBe('CHAMP');
    });

    it('évite les codes déjà pris', () => {
      expect(codeDepuisLibelle('Nom', ['nom', 'NOM_2'])).toBe('NOM_3');
    });
  });

  describe('deplacerElement', () => {
    it('déplace vers le bas', () => {
      expect(deplacerElement([1, 2, 3], 0, 2)).toEqual([2, 3, 1]);
    });

    it('déplace vers le haut', () => {
      expect(deplacerElement([1, 2, 3], 2, 0)).toEqual([3, 1, 2]);
    });

    it('ne fait rien si la position est inchangée', () => {
      expect(deplacerElement([1, 2, 3], 1, 1)).toEqual([1, 2, 3]);
    });

    it('ne fait rien hors limites', () => {
      expect(deplacerElement([1, 2], 5, 0)).toEqual([1, 2]);
    });
  });

  describe('reordonnerOperations', () => {
    it('réordonne les opérations', () => {
      const ops = [operation('a', []), operation('b', []), operation('c', [])];
      expect(reordonnerOperations(ops, 0, 2).map(o => o.id)).toEqual(['b', 'c', 'a']);
    });
  });

  describe('reordonnerChamps', () => {
    it('réordonne uniquement les champs de l opération ciblée', () => {
      const ops = [
        operation('a', [champ('a1'), champ('a2')]),
        operation('b', [champ('b1')])
      ];
      const r = reordonnerChamps(ops, 'a', 0, 1);
      expect(r[0].champs.map(c => c.id)).toEqual(['a2', 'a1']);
      expect(r[1].champs.map(c => c.id)).toEqual(['b1']);
    });
  });

  describe('deplacerChamp', () => {
    it('déplace un champ vers une autre opération à la position demandée', () => {
      const ops = [
        operation('a', [champ('a1'), champ('a2')]),
        operation('b', [champ('b1')])
      ];
      const r = deplacerChamp(ops, 'a1', 'a', 'b', 0);
      expect(r[0].champs.map(c => c.id)).toEqual(['a2']);
      expect(r[1].champs.map(c => c.id)).toEqual(['a1', 'b1']);
    });

    it('borne la position à la fin de la liste de destination', () => {
      const ops = [operation('a', [champ('a1')]), operation('b', [])];
      const r = deplacerChamp(ops, 'a1', 'a', 'b', 99);
      expect(r[1].champs.map(c => c.id)).toEqual(['a1']);
    });

    it('retourne une copie si le champ est inconnu', () => {
      const ops = [operation('a', [champ('a1')])];
      expect(deplacerChamp(ops, 'zz', 'a', 'a', 0)).toEqual(ops);
    });
  });
});
