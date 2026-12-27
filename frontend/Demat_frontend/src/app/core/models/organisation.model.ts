export interface OrganisationVue {
  id: string;
  nom: string;
  parentId: string | null;
  parentNom: string | null;
  active: boolean;
  dateCreation: string;
  enfants: OrganisationVue[];
}

export interface OrganisationCreation {
  nom: string;
  parentId: string | null;
}

export interface OrganisationModification {
  nom: string;
  parentId: string | null;
}
