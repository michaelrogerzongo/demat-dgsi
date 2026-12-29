/** Les sept statuts d'un dossier (cas de référence « Casier judiciaire »). */
export type Tone = 'neutral' | 'info' | 'warning' | 'success' | 'danger';

export const ETAT_LABEL: Record<string, string> = {
  BROUILLON: 'Brouillon',
  SOUMIS: 'Déposé',
  EN_COURS: 'En cours de traitement',
  EN_ATTENTE_COMPLEMENT: 'Complément demandé',
  ACCEPTE: 'Accepté',
  REFUSE: 'Refusé',
  ANNULE: 'Retiré'
};

export const ETAT_TONE: Record<string, Tone> = {
  BROUILLON: 'neutral',
  SOUMIS: 'info',
  EN_COURS: 'info',
  EN_ATTENTE_COMPLEMENT: 'warning',
  ACCEPTE: 'success',
  REFUSE: 'danger',
  ANNULE: 'neutral'
};

/** Parcours principal affiché sous forme de frise. */
export const ETAT_PARCOURS = ['BROUILLON', 'SOUMIS', 'EN_COURS', 'ACCEPTE'];

export const ETATS_A_TRAITER = ['SOUMIS', 'EN_COURS', 'EN_ATTENTE_COMPLEMENT'];

/** Ce que le demandeur doit faire lui-même ; absent si le dossier avance sans lui. */
export const ACTION_USAGER: Record<string, string> = {
  BROUILLON: 'À terminer et à déposer',
  EN_ATTENTE_COMPLEMENT: 'À compléter pour poursuivre'
};

/** L'avancement en toutes lettres, à côté de la mini-frise. */
export function etapeDossier(statut: string): string {
  if (statut === 'ACCEPTE') return 'Terminé';
  const i = parcoursDossier(statut).findIndex(e => e.courant);
  return i < 0 ? 'Clos' : `Étape ${i + 1} sur ${ETAT_PARCOURS.length}`;
}

/** Avancement d'un dossier, pour les frises et les mini-frises. */
export function parcoursDossier(statut: string): { code: string; libelle: string; fait: boolean; courant: boolean }[] {
  const idx = ETAT_PARCOURS.indexOf(statut);
  const position = statut === 'EN_ATTENTE_COMPLEMENT' ? 2 : idx >= 0 ? idx : 1;
  const arrete = statut === 'REFUSE' || statut === 'ANNULE';
  return ETAT_PARCOURS.map((code, i) => ({
    code,
    libelle: ETAT_LABEL[code],
    fait: i < position || (statut === 'ACCEPTE' && i === position),
    courant: i === position && !arrete && statut !== 'ACCEPTE'
  }));
}
