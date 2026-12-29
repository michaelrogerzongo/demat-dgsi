/** Réponse de GET /tableau-de-bord. Un bloc est null quand la personne n'a pas le rôle correspondant. */
export interface TableauDeBord {
  plateforme: Plateforme | null;
  pilotage: Pilotage | null;
  traitesCeMois: number;
  traitesParJour: Jour[];
}

export interface Plateforme {
  organisations: number;
  utilisateurs: number;
  proceduresPubliees: number;
  dossiers: number;
  agentsSansRole: number;
  sansOrganisation: ProcedureRef[];
  sansManager: ProcedureRef[];
  etats: Compteurs;
  depots: Jour[];
}

export interface Pilotage {
  total: Compteurs;
  procedures: { code: string; libelle: string; dossiers: Compteurs }[];
  etapes: { procedureLibelle: string; operationLibelle: string; enAttente: number; enRetard: number; joursPlusAncien: number }[];
  agents: { nom: string | null; enCharge: number; enRetard: number }[];
  depots: Jour[];
}

export interface Compteurs { enCours: number; enRetard: number; acceptes: number; refuses: number; }
/** date : AAAA-MM-JJ. */
export interface Jour { date: string; nombre: number; }
export interface ProcedureRef { code: string; libelle: string; }

/** « Aujourd'hui », « 1 jour », « 12 jours ». */
export function anciennete(jours: number): string {
  return jours <= 0 ? 'Aujourd\'hui' : jours === 1 ? '1 jour' : `${jours} jours`;
}

export interface Part { cle: string; libelle: string; nombre: number; pourcent: number; }

/** Les dossiers répartis en quatre états qui ne se recouvrent pas. Les couleurs suivent toujours la clé. */
export function repartir(c: Compteurs): Part[] {
  const total = c.enCours + c.acceptes + c.refuses;
  return [
    { cle: 'ok', libelle: 'Acceptés', nombre: c.acceptes },
    { cle: 'cours', libelle: 'En cours, sans retard', nombre: Math.max(0, c.enCours - c.enRetard) },
    { cle: 'retard', libelle: 'En retard', nombre: c.enRetard },
    { cle: 'refus', libelle: 'Refusés', nombre: c.refuses }
  ].map(p => ({ ...p, pourcent: total ? Math.round(p.nombre * 100 / total) : 0 }));
}

/** Haut de l'axe : un nombre pair et rond, pour que la graduation du milieu soit entière. */
export function hautDeLAxe(max: number): number {
  for (let p = 1; ; p *= 10) for (const n of [2, 4, 10]) if (max <= n * p) return n * p;
}
