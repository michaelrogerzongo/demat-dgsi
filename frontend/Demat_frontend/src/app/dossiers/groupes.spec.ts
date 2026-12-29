import { ChampValeurDto, HistoriqueOperationDto } from '../core/models/dossier.model';
import { grouperValeurs } from './groupes';

const valeur = (champCode: string, operationId: string, champOrdre: number | null) => ({ champCode, operationId, champOrdre }) as ChampValeurDto;
const op = (operationId: string, operationLibelle: string, operationOrdre: number) => ({ operationId, operationLibelle, operationOrdre }) as HistoriqueOperationDto;

describe('réponses rangées par opération', () => {
  it('suit l\'ordre du circuit puis celui des champs, sans mélanger citoyen et agents', () => {
    const g = grouperValeurs(
      [valeur('AVIS', 'b', 1), valeur('PRENOM', 'a', 2), valeur('NOM', 'a', 1)],
      [op('b', 'Vérification des pièces', 2), op('a', 'SOUMISSION', 1)]);
    expect(g.map(x => [x.titre, x.valeurs.map(v => v.champCode)])).toEqual([
      ['Soumission', ['NOM', 'PRENOM']], ['Vérification des pièces', ['AVIS']]]);
  });

  it('n\'oublie pas une réponse dont l\'opération est inconnue', () => {
    const g = grouperValeurs([valeur('X', 'z', null), valeur('NOM', 'a', 1)], [op('a', 'Dépôt', 1)]);
    expect(g.map(x => x.titre)).toEqual(['Dépôt', 'Autres informations']);
  });

  it('garde une seule fois l\'opération repassée après un complément', () => {
    const g = grouperValeurs([valeur('NOM', 'a', 1)], [op('a', 'Dépôt', 1), op('a', 'Dépôt', 1)]);
    expect(g.length).toBe(1);
  });
});
