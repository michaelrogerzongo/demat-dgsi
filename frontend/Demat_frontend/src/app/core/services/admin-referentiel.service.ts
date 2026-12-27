import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  RegleEscaladeCreation,
  RegleEscaladeModification,
  RegleEscaladeVue,
  TypeDocumentCreation,
  TypeDocumentModification,
  TypeDocumentVue,
  TypeOperationCreation,
  TypeOperationModification,
  TypeOperationVue
} from '../models/referentiel.model';

/**
 * Référentiels communs (cas complet 0.2).
 * Backend : /admin/referentiels/{types-operations,types-documents,regles-escalade}
 * Réservé au SUPER_ADMIN (côté backend : @PreAuthorize ROLE_SUPER_ADMIN).
 */
@Injectable({ providedIn: 'root' })
export class AdminReferentielService {
  private api = inject(ApiService);

  private static readonly BASE_TYPES_OP = '/admin/referentiels/types-operations';
  private static readonly BASE_TYPES_DOC = '/admin/referentiels/types-documents';
  private static readonly BASE_REGLES = '/admin/referentiels/regles-escalade';

  // ---- types d'opérations (pas de suppression : le code est PK, on désactive)

  listerTypesOperations(): Observable<TypeOperationVue[]> {
    return this.api.get<TypeOperationVue[]>(AdminReferentielService.BASE_TYPES_OP);
  }

  creerTypeOperation(demande: TypeOperationCreation): Observable<TypeOperationVue> {
    return this.api.post<TypeOperationVue>(AdminReferentielService.BASE_TYPES_OP, demande);
  }

  modifierTypeOperation(code: string, demande: TypeOperationModification): Observable<TypeOperationVue> {
    return this.api.put<TypeOperationVue>(
      `${AdminReferentielService.BASE_TYPES_OP}/${encodeURIComponent(code)}`, demande);
  }

  // ---- types de documents

  listerTypesDocuments(): Observable<TypeDocumentVue[]> {
    return this.api.get<TypeDocumentVue[]>(AdminReferentielService.BASE_TYPES_DOC);
  }

  creerTypeDocument(demande: TypeDocumentCreation): Observable<TypeDocumentVue> {
    return this.api.post<TypeDocumentVue>(AdminReferentielService.BASE_TYPES_DOC, demande);
  }

  modifierTypeDocument(id: string, demande: TypeDocumentModification): Observable<TypeDocumentVue> {
    return this.api.put<TypeDocumentVue>(
      `${AdminReferentielService.BASE_TYPES_DOC}/${encodeURIComponent(id)}`, demande);
  }

  supprimerTypeDocument(id: string): Observable<void> {
    return this.api.delete<void>(
      `${AdminReferentielService.BASE_TYPES_DOC}/${encodeURIComponent(id)}`);
  }

  // ---- règles d'escalade

  listerReglesEscalade(): Observable<RegleEscaladeVue[]> {
    return this.api.get<RegleEscaladeVue[]>(AdminReferentielService.BASE_REGLES);
  }

  creerRegleEscalade(demande: RegleEscaladeCreation): Observable<RegleEscaladeVue> {
    return this.api.post<RegleEscaladeVue>(AdminReferentielService.BASE_REGLES, demande);
  }

  modifierRegleEscalade(id: string, demande: RegleEscaladeModification): Observable<RegleEscaladeVue> {
    return this.api.put<RegleEscaladeVue>(
      `${AdminReferentielService.BASE_REGLES}/${encodeURIComponent(id)}`, demande);
  }

  supprimerRegleEscalade(id: string): Observable<void> {
    return this.api.delete<void>(
      `${AdminReferentielService.BASE_REGLES}/${encodeURIComponent(id)}`);
  }
}
