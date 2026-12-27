import { Injectable, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { ModeleDocument } from './admin-modele-document.service';
import { ProcedureDto } from '../models/catalogue.model';

export interface ProcedureCreation {
  code: string;
  libelle: string;
  description: string | null;
  active: boolean;
  organisationId: string;
}

export interface ProcedureModification {
  libelle: string;
  description: string | null;
}

/** Le document délivré : titre et texte vides = modèle standard. */
export interface ModeleActe {
  titre: string | null;
  texte: string | null;
  titreDefaut: string;
  texteDefaut: string;
  variables: { code: string; libelle: string }[];
  /** Faux : la procédure se termine sans document. */
  delivre: boolean;
  /** Le modèle Word choisi, parmi « modeles ». */
  modeleId: string | null;
  modeles: ModeleDocument[];
}

export interface ProcedureOrganisationResponsableVue {
  organisationId: string | null;
  organisationNom: string | null;
  responsableId: string | null;
  responsableNom: string | null;
}

export interface ProcedureOrganisationResponsableRemplacement {
  organisationId: string | null;
  responsableId: string | null;
}

/** Administration des procédures : /api/admin/procedures (réservé aux administrateurs). */
@Injectable({ providedIn: 'root' })
export class AdminProcedureService {
  private api = inject(ApiService);

  lister(): Observable<ProcedureDto[]> {
    return this.api.get<ProcedureDto[]>('/admin/procedures');
  }

  consulter(code: string): Observable<ProcedureDto> {
    return this.api.get<ProcedureDto>(`/admin/procedures/${encodeURIComponent(code)}`);
  }

  creer(demande: ProcedureCreation): Observable<ProcedureDto> {
    return this.api.post<ProcedureDto>('/admin/procedures', demande);
  }

  modifier(code: string, demande: ProcedureModification): Observable<ProcedureDto> {
    return this.api.put<ProcedureDto>(`/admin/procedures/${encodeURIComponent(code)}`, demande);
  }

  activer(code: string): Observable<ProcedureDto> {
    return this.api.post<ProcedureDto>(`/admin/procedures/${encodeURIComponent(code)}/activer`, {});
  }

  desactiver(code: string): Observable<ProcedureDto> {
    return this.api.post<ProcedureDto>(`/admin/procedures/${encodeURIComponent(code)}/desactiver`, {});
  }

  modeleActe(code: string): Observable<ModeleActe> {
    return this.api.get<ModeleActe>(`/admin/procedures/${encodeURIComponent(code)}/modele-acte`);
  }

  /**
   * « Créer le modèle » depuis la procédure : page vide, copie d'un modèle de la bibliothèque ou fichier importé.
   * Le fichier créé est propre à la procédure et lui est lié aussitôt.
   */
  creerModeleActe(code: string, demande: { source: 'VIDE' | 'COPIE' | 'IMPORT'; nom?: string; modeleSourceId?: string | null; fichier?: File | null }): Observable<ModeleActe> {
    const form = new FormData();
    form.append('source', demande.source);
    if (demande.nom?.trim()) form.append('nom', demande.nom.trim());
    if (demande.source === 'COPIE' && demande.modeleSourceId) form.append('modeleSourceId', demande.modeleSourceId);
    if (demande.source === 'IMPORT' && demande.fichier) form.append('file', demande.fichier);
    return this.api.postMultipart<ModeleActe>(`/admin/procedures/${encodeURIComponent(code)}/modele-acte/creer`, form);
  }

  enregistrerModeleActe(code: string, demande: { titre: string; texte: string; delivre: boolean; modeleId: string | null }): Observable<ModeleActe> {
    return this.api.put<ModeleActe>(`/admin/procedures/${encodeURIComponent(code)}/modele-acte`, demande);
  }

  consulterOrganisationResponsable(code: string): Observable<ProcedureOrganisationResponsableVue> {
    return this.api.get<ProcedureOrganisationResponsableVue>(
      `/admin/procedures/${encodeURIComponent(code)}/organisation-responsable`);
  }

  remplacerOrganisationResponsable(code: string,
                                   demande: ProcedureOrganisationResponsableRemplacement): Observable<ProcedureOrganisationResponsableVue> {
    return this.api.put<ProcedureOrganisationResponsableVue>(
      `/admin/procedures/${encodeURIComponent(code)}/organisation-responsable`, demande);
  }
}

/** Message lisible à partir d'une erreur du serveur ({ message, details }). */
export function messageErreur(e: unknown, parDefaut: string): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return 'Le serveur ne répond pas. Vérifiez qu\'il est démarré.';
    if (e.status === 401) return 'Votre session a expiré. Reconnectez-vous.';
    if (e.status === 403) return 'Vous n\'avez pas les droits pour cette action.';
    const corps = e.error as { message?: string; details?: Record<string, string> | null } | null;
    const details = corps?.details ? Object.values(corps.details).join(' ') : '';
    if (details) return details;
    if (corps?.message) return corps.message;
  }
  return parDefaut;
}
