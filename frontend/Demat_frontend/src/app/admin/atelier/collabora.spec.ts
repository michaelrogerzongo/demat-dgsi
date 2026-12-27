import { balise, filtrerGroupes, lireMessage, messageEnregistrement, messageInsertion } from './collabora';
import { GroupeVariables } from '../../core/services/admin-modele-document.service';

describe('dialogue avec Collabora', () => {
  it('lit les messages en texte JSON ou en objet, et ignore le reste', () => {
    expect(lireMessage('{"MessageId":"App_LoadingStatus","Values":{"Status":"Document_Loaded"}}'))
      .toEqual({ MessageId: 'App_LoadingStatus', Values: { Status: 'Document_Loaded' } });
    expect(lireMessage({ MessageId: 'Doc_ModifiedStatus', Values: { Modified: true } })?.MessageId).toBe('Doc_ModifiedStatus');
    expect(lireMessage('pas du json')).toBeNull();
    expect(lireMessage('{"autre":1}')).toBeNull();
    expect(lireMessage(null)).toBeNull();
    expect(lireMessage(42)).toBeNull();
  });

  it('insère la variable à la position du curseur, comme un collage de texte', () => {
    expect(JSON.parse(messageInsertion('{demandeur}', 7))).toEqual({
      MessageId: 'Action_Paste', SendTime: 7, Values: { Mimetype: 'text/plain;charset=utf-8', Data: '{demandeur}' }
    });
  });

  it('demande un enregistrement avec réponse', () => {
    const m = JSON.parse(messageEnregistrement(7));
    expect(m.MessageId).toBe('Action_Save');
    expect(m.Values).toEqual({ DontTerminateEdit: true, DontSaveIfUnmodified: false, Notify: true });
  });

  it('écrit les variables avec des accolades simples, comme les modèles existants', () => {
    expect(balise('demandeur')).toBe('{demandeur}');
  });
});

describe('filtrerGroupes', () => {
  const groupes: GroupeVariables[] = [
    { categorie: 'Demandeur', variables: [{ code: 'demandeur', libelle: 'Nom du demandeur' }, { code: 'telephone', libelle: 'Téléphone du demandeur' }] },
    { categorie: 'Dossier et document', variables: [{ code: 'date', libelle: 'Date de délivrance' }] },
    { categorie: 'Vide', variables: [] }
  ];

  it('sans filtre, garde tous les groupes non vides', () => {
    expect(filtrerGroupes(groupes, '  ').map(g => g.categorie)).toEqual(['Demandeur', 'Dossier et document']);
  });

  it('cherche dans le libellé et le code, sans tenir compte des accents ni des majuscules', () => {
    expect(filtrerGroupes(groupes, 'TELEPH')).toEqual([{ categorie: 'Demandeur', variables: [groupes[0].variables[1]] }]);
    expect(filtrerGroupes(groupes, 'délivrance')[0].variables[0].code).toBe('date');
    expect(filtrerGroupes(groupes, 'introuvable')).toEqual([]);
  });
});
