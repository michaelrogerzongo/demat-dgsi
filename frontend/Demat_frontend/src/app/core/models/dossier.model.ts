export interface DossierDto {
  id: string;
  reference: string;
  revision: number | null;
  procedureVersionId: string | null;
  procedureCode: string | null;
  usagerId: string;
  usagerNom: string | null;
  usagerEmail: string | null;
  usagerTelephone: string | null;
  statut: string;
  operationCouranteId: string | null;
  dateDepot: string | null;
  dateDerniereModification: string | null;
  dateCloture: string | null;
  motifRejet: string | null;
  agentInstructeurId: string | null;
  agentInstructeurNom: string | null;
  champValeurs: ChampValeurDto[] | null;
}

/** Ce que l'utilisateur connecté peut faire sur le dossier (GET /dossiers/{ref}/habilitations). */
export interface DroitsDossier {
  traiter: boolean;
  delivrer: boolean;
  /** Faux si la procédure se termine sans document. */
  documentPrevu: boolean;
  /** Le modèle est choisi : l'acte se crée seul à la dernière validation. */
  modelePret: boolean;
}

export interface DossierCreate {
  procedureVersionId: string;
  usagerId: string;
  usagerNom: string;
  usagerEmail: string;
  usagerTelephone?: string;
}

export interface TransitionRequest {
  dossierId: string;
  nouveauStatut: string;
  commentaire?: string;
}

export type DecisionOperation = 'VALIDE' | 'COMPLEMENT_DEMANDE' | 'REFUSE';

export interface HistoriqueOperationDto {
  id: string;
  dossierId: string;
  operationId: string | null;
  operationCode: string | null;
  operationLibelle: string | null;
  operationOrdre: number | null;
  operationType: string | null;
  numeroOrdre: number;
  arrivee: string;
  echeance: string | null;
  prisEnChargeParId: string | null;
  prisEnChargeParNom: string | null;
  prisEnChargeLe: string | null;
  decision: DecisionOperation | null;
  commentaire: string | null;
  dateDecision: string | null;
  courante: boolean;
}

export interface ObservationDto {
  id: string;
  dossierId: string;
  auteurId: string;
  auteurNom: string | null;
  auteurType: string;
  contenu: string;
  dateCreation: string;
}

export type StatutActe = 'VALIDE' | 'REVOQUE' | 'ANNULE';

export interface ActeDelivreDto {
  id: string;
  dossierId: string | null;
  typeActe: string;
  reference: string;
  libelle: string;
  contenuJson: string | null;
  fichierNom: string | null;
  fichierType: string | null;
  fichierTaille: number | null;
  dateDelivrance: string;
  dateExpiration: string | null;
  agentDelivreurId: string | null;
  agentDelivreurNom: string | null;
  statut: StatutActe;
  motifRevocation: string | null;
}

export interface ChampValeurDto {
  id: string;
  dossierId: string;
  champId: string;
  operationId: string;
  champCode: string | null;
  champLibelle: string | null;
  champType: 'TEXTE' | 'NOMBRE' | 'DATE' | 'BOOLEAN' | 'LISTE' | 'CASES' | 'FICHIER' | 'MONTANT' | 'EMAIL' | 'TELEPHONE' | null;
  champOrdre: number | null;
  valeurText: string | null;
  valeurNombre: number | null;
  valeurDate: string | null;
  valeurBoolean: boolean | null;
  valeurJson: string | null;
  fichierNom: string | null;
  fichierType: string | null;
  fichierTaille: number | null;
  dateCreation: string;
  dateModification: string;
  modifiePar: string | null;
}

// ---------------------------------------------------------------------------
// Creation d'un acte (POST /actes) -- reference generee cote serveur
// ---------------------------------------------------------------------------

export interface ActeCreationDto {
  dossierId: string;
  dateExpiration?: string | null;
}

/** Dossier accepté dont l'acte n'est pas encore délivré. */
export interface ActeADelivrer {
  dossierReference: string;
  usagerNom: string | null;
  procedureLibelle: string;
  accepteLe: string | null;
}
