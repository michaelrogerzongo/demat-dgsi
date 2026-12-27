export type TypeUtilisateur = 'AGENT' | 'CITOYEN';

export interface AffectationVue {
  id: string;
  organisationId: string;
  organisationNom: string;
  profilId: string;
  profilCode: string;
  profilNom: string;
  active: boolean;
}

export interface UtilisateurVue {
  id: string;
  nom: string;
  email: string | null;
  telephone: string | null;
  typeUtilisateur: TypeUtilisateur;
  numeroCnib: string | null;
  dateNaissance: string | null;
  actif: boolean;
  dateCreation: string;
  affectations: AffectationVue[];
}

export interface UtilisateurModification {
  nom: string;
  email: string | null;
  telephone: string | null;
  dateNaissance: string | null;
}

export interface AffectationCreation {
  utilisateurId: string;
  organisationId: string;
  profilId: string;
}

export interface ProfilVue {
  id: string;
  code: string;
  nom: string;
  description: string | null;
}
