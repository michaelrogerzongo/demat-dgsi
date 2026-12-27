/**
 * DTOs de l'éditeur de version (opérations et champs).
 * Miroir exact de ContenuVersionAdminDto côté backend (Phase 1a).
 */

export interface TypeOption {
  code: string;
  libelle: string;
}

export interface EditeurTypes {
  typesChamp: TypeOption[];
  typesOperation: TypeOption[];
}

export type TypeChampCode =
  | 'TEXTE' | 'NOMBRE' | 'DATE' | 'BOOLEAN' | 'LISTE' | 'CASES'
  | 'FICHIER' | 'MONTANT' | 'EMAIL' | 'TELEPHONE';

export type TypeValidation =
  | 'REGEX' | 'LONGUEUR_MIN' | 'LONGUEUR_MAX'
  | 'DATE_MIN' | 'DATE_MAX' | 'VALEUR_MIN' | 'VALEUR_MAX';

export interface ValidationVue {
  id: string;
  type: TypeValidation | string;
  parametre: string | null;
  message: string | null;
  ordre: number;
}

export interface IntervenantVue {
  id: string;
  utilisateurId: string | null;
  utilisateurNom: string | null;
}

export interface DocumentExigeVue {
  id: string;
  typeDocumentId: string | null;
  typeDocumentNom: string | null;
}

export interface ValidationRule {
  type: TypeValidation | string;
  parametre: string | null;
  message: string | null;
}

export interface ChampContenu {
  id: string;
  code: string;
  libelle: string;
  description: string | null;
  typeChamp: TypeChampCode | string;
  optionsJson: string | null;
  validations: ValidationVue[];
  ordre: number;
  estObligatoire: boolean;
  estVisible: boolean;
  estEnLigne: boolean;
  valeurDefaut: string | null;
  aideContextuelle: string | null;
  active: boolean;
}

export interface OperationContenu {
  id: string;
  code: string;
  libelle: string;
  description: string | null;
  ordre: number;
  typeOperation: string;
  estObligatoire: boolean;
  active: boolean;
  delaiJours: number | null;
  regleEscaladeId: string | null;
  regleEscaladeNom: string | null;
  intervenants: IntervenantVue[];
  documentsExiges: DocumentExigeVue[];
  champs: ChampContenu[];
}

export interface ContenuVersion {
  procedure: string;
  numero: number;
  statut: string;
  modifiable: boolean;
  raisonVerrou: string | null;
  operations: OperationContenu[];
}

export interface OperationCreation {
  code: string;
  libelle: string;
  description: string | null;
  typeOperation: string;
  estObligatoire: boolean;
  delaiJours: number | null;
  regleEscaladeId: string | null;
}

export interface OperationModification {
  libelle: string;
  description: string | null;
  typeOperation: string;
  estObligatoire: boolean;
  active: boolean;
  delaiJours: number | null;
  regleEscaladeId: string | null;
}

export interface ChampCreation {
  code: string;
  libelle: string;
  description: string | null;
  typeChamp: string;
  options: string[] | null;
  validations: ValidationRule[];
  estObligatoire: boolean;
  estVisible: boolean;
  estEnLigne: boolean;
  valeurDefaut: string | null;
  aideContextuelle: string | null;
}

export interface ChampModification {
  libelle: string;
  description: string | null;
  typeChamp: string;
  options: string[] | null;
  validations: ValidationRule[];
  estObligatoire: boolean;
  estVisible: boolean;
  estEnLigne: boolean;
  valeurDefaut: string | null;
  aideContextuelle: string | null;
  active: boolean;
}

export interface DeplacementChamp {
  operationCibleId: string;
  position: number;
}

export type Selection =
  | { kind: 'operation'; id: string }
  | { kind: 'champ'; id: string }
  | { kind: 'creation-operation' }
  | { kind: 'creation-champ'; operationId: string };

export type PanneauMode =
  | { kind: 'vide' }
  | { kind: 'operation'; operation: OperationContenu }
  | { kind: 'nouvelle-operation' }
  | { kind: 'champ'; champ: ChampContenu; operationId: string }
  | { kind: 'nouveau-champ'; operationId: string };

export type DragDonnees =
  | { kind: 'operation'; id: string }
  | { kind: 'champ'; id: string; operationId: string };

export interface DropChampEvent {
  donnees: DragDonnees;
  operationCibleId: string;
  precedentIndex: number;
  courantIndex: number;
}

export type SauvegardeOperation =
  | { id: null; payload: OperationCreation }
  | { id: string; payload: OperationModification };

export type SauvegardeChamp =
  | { id: null; operationId: string; payload: ChampCreation }
  | { id: string; operationId: string; payload: ChampModification };
