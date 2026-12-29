import { DossierDto } from '../core/models/dossier.model';
import { etapeDossier } from '../core/etat';
import { paginer } from '../shared/pagination';
import { chercher, filtrer, statutsPresents } from './filtre-dossiers';

const dossier = (reference: string, statut: string, dateDerniereModification: string) =>
  ({ reference, statut, dateDerniereModification } as DossierDto);

describe('Mes dossiers : filtre et pages', () => {
  const liste = [
    dossier('D-0001', 'ACCEPTE', '2026-12-01T08:00:00'),
    dossier('D-0002', 'BROUILLON', '2026-12-03T08:00:00'),
    dossier('D-0003', 'ACCEPTE', '2026-12-02T08:00:00')
  ];

  it('compte seulement les statuts présents, dans l\'ordre du parcours', () => {
    expect(statutsPresents(liste).map(s => [s.code, s.nombre])).toEqual([['BROUILLON', 1], ['ACCEPTE', 2]]);
  });

  it('filtre par statut, le plus récent en premier', () => {
    expect(filtrer(liste, '').map(d => d.reference)).toEqual(['D-0002', 'D-0003', 'D-0001']);
    expect(filtrer(liste, 'ACCEPTE').map(d => d.reference)).toEqual(['D-0003', 'D-0001']);
  });

  it('découpe en pages et corrige un numéro hors limites', () => {
    const nombres = Array.from({ length: 23 }, (_, i) => i + 1);
    expect(paginer(nombres, 3)).toEqual({ lignes: [21, 22, 23], numero: 3, pages: 3, de: 21, a: 23, total: 23 });
    expect(paginer(nombres, 99).numero).toBe(3);
    expect(paginer(nombres, NaN).numero).toBe(1);
    expect(paginer([], 1)).toEqual({ lignes: [], numero: 1, pages: 1, de: 0, a: 0, total: 0 });
  });

  it('cherche dans le nom de la démarche et le numéro, sans tenir compte des accents', () => {
    const l = [{ ...liste[0], procedureCode: 'ABS' }, { ...liste[1], procedureCode: 'CAS' }];
    const noms = { ABS: 'Congé exceptionnel', CAS: 'Casier judiciaire' };
    const trouver = (mots: string) => chercher(l, mots, noms).map(d => d.reference);
    expect(trouver('conge')).toEqual(['D-0001']);
    expect(trouver('0002 casier')).toEqual(['D-0002']);
    expect(trouver('  ')).toEqual(['D-0001', 'D-0002']);
    expect(trouver('passeport')).toEqual([]);
  });

  it('dit l\'avancement en toutes lettres', () => {
    expect(['BROUILLON', 'EN_COURS', 'EN_ATTENTE_COMPLEMENT', 'ACCEPTE', 'REFUSE', 'ANNULE'].map(etapeDossier))
      .toEqual(['Étape 1 sur 4', 'Étape 3 sur 4', 'Étape 3 sur 4', 'Terminé', 'Clos', 'Clos']);
  });
});
