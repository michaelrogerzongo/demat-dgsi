/**
 * DTOs des référentiels communs (cas complet 0.2) :
 * types d'opérations, types de documents, règles d'escalade.
 * Miroir exact de ReferentielAdminDto côté backend.
 */

// ---------------------------------------------------------------- types d'opérations

export interface TypeOperationVue {
  code: string;
  nom: string;
  active: boolean;
}

export interface TypeOperationCreation {
  code: string;
  nom: string;
}

export interface TypeOperationModification {
  nom: string;
  active: boolean;
}

// ---------------------------------------------------------------- types de documents

export interface TypeDocumentVue {
  id: string;
  nom: string;
  formats: string[];
  tailleMaxMo: number;
}

export interface TypeDocumentCreation {
  nom: string;
  formats: string[];
  tailleMaxMo: number;
}

export interface TypeDocumentModification {
  nom: string;
  formats: string[];
  tailleMaxMo: number;
}

// ---------------------------------------------------------------- règles d'escalade

export const ACTIONS_ESCALADE = ['ALERTE', 'ESCALADE', 'NOTIFICATION'] as const;
export type ActionEscalade = typeof ACTIONS_ESCALADE[number];

export const DESTINATAIRES_ESCALADE = [
  'RESPONSABLE_PROCEDURE',
  'ADMIN_ORGANISATION',
  'SUPER_ADMIN'
] as const;
export type DestinataireEscalade = typeof DESTINATAIRES_ESCALADE[number];

export const LIBELLES_ACTION: Record<ActionEscalade, string> = {
  ALERTE: 'Alerte',
  ESCALADE: 'Escalade',
  NOTIFICATION: 'Notification'
};

export const LIBELLES_DESTINATAIRE: Record<DestinataireEscalade, string> = {
  RESPONSABLE_PROCEDURE: 'Manager de procédure',
  ADMIN_ORGANISATION: "Administrateur d'organisation",
  SUPER_ADMIN: 'Super administrateur'
};

export interface RegleEscaladeVue {
  id: string;
  nom: string;
  delaiDeclenchementJours: number;
  action: ActionEscalade;
  destinataire: DestinataireEscalade;
  active: boolean;
}

export interface RegleEscaladeCreation {
  nom: string;
  delaiDeclenchementJours: number;
  action: ActionEscalade;
  destinataire: DestinataireEscalade;
}

export interface RegleEscaladeModification {
  nom: string;
  delaiDeclenchementJours: number;
  action: ActionEscalade;
  destinataire: DestinataireEscalade;
  active: boolean;
}
