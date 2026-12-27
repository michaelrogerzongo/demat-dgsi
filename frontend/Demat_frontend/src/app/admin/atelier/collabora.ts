import { GroupeVariables } from '../../core/services/admin-modele-document.service';

/** Un message de l'API postMessage de Collabora Online. */
export interface MessageCollabora {
  MessageId: string;
  SendTime?: number;
  Values?: Record<string, unknown>;
}

/** Le message reçu, ou null s'il ne vient visiblement pas de Collabora. */
export function lireMessage(donnees: unknown): MessageCollabora | null {
  let msg: unknown = donnees;
  if (typeof donnees === 'string') {
    try { msg = JSON.parse(donnees); } catch { return null; }
  }
  if (!msg || typeof msg !== 'object') return null;
  const m = msg as MessageCollabora;
  return typeof m.MessageId === 'string' ? m : null;
}

export function message(id: string, valeurs: Record<string, unknown> = {}, maintenant = Date.now()): string {
  return JSON.stringify({ MessageId: id, SendTime: maintenant, Values: valeurs });
}

/** Insère du texte à la position du curseur, comme un collage. */
export function messageInsertion(texte: string, maintenant = Date.now()): string {
  return message('Action_Paste', { Mimetype: 'text/plain;charset=utf-8', Data: texte }, maintenant);
}

/** Demande à Collabora d'enregistrer : il envoie alors le fichier au backend par WOPI, puis répond Action_Save_Resp. */
export function messageEnregistrement(maintenant = Date.now()): string {
  return message('Action_Save', { DontTerminateEdit: true, DontSaveIfUnmodified: false, Notify: true }, maintenant);
}

/** L'écriture d'une variable dans un modèle du projet. */
export function balise(code: string): string {
  return `{${code}}`;
}

/** Sans accents ni majuscules, pour la recherche. */
function simplifier(texte: string): string {
  return texte.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

/** Les groupes dont au moins une variable correspond au filtre (libellé ou code). Les groupes vides disparaissent. */
export function filtrerGroupes(groupes: GroupeVariables[], filtre: string): GroupeVariables[] {
  const f = simplifier(filtre.trim());
  if (!f) return groupes.filter(g => g.variables.length);
  return groupes
    .map(g => ({ ...g, variables: g.variables.filter(v => simplifier(v.libelle).includes(f) || simplifier(v.code).includes(f)) }))
    .filter(g => g.variables.length);
}
