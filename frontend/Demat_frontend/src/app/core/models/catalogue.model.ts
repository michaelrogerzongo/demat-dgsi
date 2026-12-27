export interface ProcedureDto {
  id: string;
  code: string;
  libelle: string;
  description: string | null;
  active: boolean;
  organisationNom?: string | null;
  // Renseignés par l'administration seulement
  statut?: 'BROUILLON' | 'PUBLIEE' | 'ARCHIVEE' | null;
  organisationId?: string | null;
  responsableId?: string | null;
  responsableNom?: string | null;
  /** L'utilisateur connecté administre l'organisation de cette procédure. */
  administrable?: boolean | null;
  /** L'utilisateur connecté est le manager de cette procédure. */
  configurable?: boolean | null;
}

export interface ProcedureVersionDto {
  id: string;
  versionNumero: number;
  libelle: string | null;
  description: string | null;
  dateDebutValidite: string | null;
  dateFinValidite: string | null;
  active: boolean;
}

export interface OperationDto {
  id: string;
  code: string;
  libelle: string;
  description: string | null;
  ordre: number;
  typeOperation: string;
  estObligatoire: boolean;
  active: boolean;
}

export interface ChampDto {
  id: string;
  code: string;
  libelle: string;
  description: string | null;
  typeChamp: 'TEXTE' | 'NOMBRE' | 'DATE' | 'BOOLEAN' | 'LISTE' | 'CASES' | 'FICHIER' | 'MONTANT' | 'EMAIL' | 'TELEPHONE';
  optionsJson: string | null;
  validationRegex: string | null;
  validationMessage: string | null;
  ordre: number;
  estObligatoire: boolean;
  estVisible: boolean;
  estEnLigne: boolean;
  valeurDefaut: string | null;
  aideContextuelle: string | null;
  active: boolean;
  operationId: string | null;
  operationCode: string | null;
}

// ---------------------------------------------------------------------------
// Version d'une procédure — vue admin (/admin/procedures/{code}/versions)
// ---------------------------------------------------------------------------

export type StatutVersion = 'BROUILLON' | 'EN_VIGUEUR' | 'REMPLACEE';

export interface ProcedureVersionAdminVue {
  id: string;
  procedureCode: string;
  versionNumero: number;
  libelle: string;
  description: string | null;
  dateDebutValidite: string;         // ISO date : '2026-12-10'
  dateFinValidite: string | null;    // null = pas encore finie
  statut: 'BROUILLON' | 'EN_VIGUEUR' | 'REMPLACEE';   // une seule EN_VIGUEUR par procédure
  utilisee: boolean;                 // au moins un dossier la référence
  nombreOperations: number;
  datePublication: string | null;    // null pour BROUILLON ou pour les versions publiées avant V20
  modeleDocumentFinal: string | null;
}

export interface ProcedurePublicationVue {
  procedureCode: string;
  versionNumero: number;
  statut: 'BROUILLON' | 'EN_VIGUEUR' | 'REMPLACEE';
  datePublication: string;
}
