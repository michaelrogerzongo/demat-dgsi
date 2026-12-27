import {
  ACTIONS_ESCALADE,
  DESTINATAIRES_ESCALADE,
  LIBELLES_ACTION,
  LIBELLES_DESTINATAIRE
} from './referentiel.model';

describe('référentiel — constantes', () => {
  it('expose les 3 actions d\'escalade alignées sur le backend', () => {
    expect(ACTIONS_ESCALADE.length).toBe(3);
    expect(ACTIONS_ESCALADE).toEqual(['ALERTE', 'ESCALADE', 'NOTIFICATION']);
  });

  it('expose les 3 destinataires d\'escalade alignés sur le backend', () => {
    expect(DESTINATAIRES_ESCALADE.length).toBe(3);
    expect(DESTINATAIRES_ESCALADE).toEqual([
      'RESPONSABLE_PROCEDURE', 'ADMIN_ORGANISATION', 'SUPER_ADMIN'
    ]);
  });

  it('chaque action a un libellé français', () => {
    for (const a of ACTIONS_ESCALADE) {
      expect(LIBELLES_ACTION[a]).toBeTruthy();
    }
  });

  it('chaque destinataire a un libellé français', () => {
    for (const d of DESTINATAIRES_ESCALADE) {
      expect(LIBELLES_DESTINATAIRE[d]).toBeTruthy();
    }
  });
});
