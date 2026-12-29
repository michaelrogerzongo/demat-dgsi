import { anciennete, hautDeLAxe, repartir } from './tableau-de-bord.model';

describe('Tableau de bord', () => {
  it('accorde le nombre de jours', () => {
    expect([-1, 0, 1, 12].map(anciennete)).toEqual(['Aujourd\'hui', 'Aujourd\'hui', '1 jour', '12 jours']);
  });

  it('répartit les dossiers sans compter deux fois les retards', () => {
    const parts = repartir({ enCours: 5, enRetard: 2, acceptes: 4, refuses: 1 });
    expect(parts.map(p => [p.cle, p.nombre, p.pourcent])).toEqual([['ok', 4, 40], ['cours', 3, 30], ['retard', 2, 20], ['refus', 1, 10]]);
    expect(repartir({ enCours: 0, enRetard: 0, acceptes: 0, refuses: 0 }).every(p => p.pourcent === 0)).toBe(true);
  });

  it('choisit un haut d\'axe rond', () => {
    expect([0, 1, 2, 3, 7, 11, 35, 90].map(hautDeLAxe)).toEqual([2, 2, 2, 4, 10, 20, 40, 100]);
  });
});
