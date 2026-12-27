import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  ChampContenu,
  ChampCreation,
  ChampModification,
  ContenuVersion,
  DeplacementChamp,
  DocumentExigeVue,
  EditeurTypes,
  IntervenantVue,
  OperationContenu,
  OperationCreation,
  OperationModification
} from '../models/editeur.model';

/**
 * Éditeur de version : opérations et champs.
 * Backend : /api/admin/editeur/types et
 *           /api/admin/procedures/{code}/versions/{numero}/...
 * Réservé aux rôles ADMIN / SUPER_ADMIN (côté backend : @PreAuthorize).
 */
@Injectable({ providedIn: 'root' })
export class AdminEditeurService {
  private api = inject(ApiService);

  private base(code: string, numero: number): string {
    return `/admin/procedures/${encodeURIComponent(code)}/versions/${numero}`;
  }

  types(): Observable<EditeurTypes> {
    return this.api.get<EditeurTypes>('/admin/editeur/types');
  }

  contenu(code: string, numero: number): Observable<ContenuVersion> {
    return this.api.get<ContenuVersion>(`${this.base(code, numero)}/contenu`);
  }

  creerOperation(code: string, numero: number, demande: OperationCreation): Observable<OperationContenu> {
    return this.api.post<OperationContenu>(`${this.base(code, numero)}/operations`, demande);
  }

  modifierOperation(code: string, numero: number, operationId: string,
                    demande: OperationModification): Observable<OperationContenu> {
    return this.api.put<OperationContenu>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}`, demande);
  }

  reordonnerOperations(code: string, numero: number, ids: string[]): Observable<OperationContenu[]> {
    return this.api.put<OperationContenu[]>(`${this.base(code, numero)}/operations/ordre`, { ids });
  }

  supprimerOperation(code: string, numero: number, operationId: string): Observable<void> {
    return this.api.delete<void>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}`);
  }

  creerChamp(code: string, numero: number, operationId: string,
             demande: ChampCreation): Observable<ChampContenu> {
    return this.api.post<ChampContenu>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}/champs`, demande);
  }

  modifierChamp(code: string, numero: number, champId: string,
                demande: ChampModification): Observable<ChampContenu> {
    return this.api.put<ChampContenu>(
      `${this.base(code, numero)}/champs/${encodeURIComponent(champId)}`, demande);
  }

  reordonnerChamps(code: string, numero: number, operationId: string,
                   ids: string[]): Observable<ChampContenu[]> {
    return this.api.put<ChampContenu[]>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}/champs/ordre`, { ids });
  }

  deplacerChamp(code: string, numero: number, champId: string,
                demande: DeplacementChamp): Observable<ContenuVersion> {
    return this.api.put<ContenuVersion>(
      `${this.base(code, numero)}/champs/${encodeURIComponent(champId)}/deplacement`, demande);
  }

  supprimerChamp(code: string, numero: number, champId: string): Observable<void> {
    return this.api.delete<void>(
      `${this.base(code, numero)}/champs/${encodeURIComponent(champId)}`);
  }

  remplacerIntervenants(code: string, numero: number, operationId: string,
                        utilisateurIds: string[]): Observable<IntervenantVue[]> {
    return this.api.put<IntervenantVue[]>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}/intervenants`,
      { utilisateurIds });
  }

  remplacerDocumentsExiges(code: string, numero: number, operationId: string,
                           typeDocumentIds: string[]): Observable<DocumentExigeVue[]> {
    return this.api.put<DocumentExigeVue[]>(
      `${this.base(code, numero)}/operations/${encodeURIComponent(operationId)}/documents-exiges`,
      { typeDocumentIds });
  }
}
