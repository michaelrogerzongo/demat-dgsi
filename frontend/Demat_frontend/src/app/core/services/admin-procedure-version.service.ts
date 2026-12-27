import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  ProcedurePublicationVue,
  ProcedureVersionAdminVue
} from '../models/catalogue.model';

/**
 * Administration des versions d'une procédure :
 * /api/admin/procedures/{code}/versions
 * Lecture : administrateur de l'organisation. Écriture : manager de la procédure.
 *
 * Note : le backend ne supporte pas DELETE — une version utilisée par un dossier
 * n'est jamais supprimée (cf. ProcedureVersionAdminService).
 */
@Injectable({ providedIn: 'root' })
export class AdminProcedureVersionService {
  private api = inject(ApiService);

  private base(code: string): string {
    return `/admin/procedures/${encodeURIComponent(code)}/versions`;
  }

  lister(code: string): Observable<ProcedureVersionAdminVue[]> {
    return this.api.get<ProcedureVersionAdminVue[]>(this.base(code));
  }

  consulter(code: string, numero: number): Observable<ProcedureVersionAdminVue> {
    return this.api.get<ProcedureVersionAdminVue>(`${this.base(code)}/${numero}`);
  }

  /** Rend le brouillon en cours, ou en ouvre un : le serveur choisit le numéro et copie la dernière version. */
  ouvrirBrouillon(code: string): Observable<ProcedureVersionAdminVue> {
    return this.api.post<ProcedureVersionAdminVue>(`${this.base(code)}/brouillon`, {});
  }

  activer(code: string, numero: number): Observable<ProcedureVersionAdminVue> {
    return this.api.post<ProcedureVersionAdminVue>(`${this.base(code)}/${numero}/activer`, {});
  }

  desactiver(code: string, numero: number): Observable<ProcedureVersionAdminVue> {
    return this.api.post<ProcedureVersionAdminVue>(`${this.base(code)}/${numero}/desactiver`, {});
  }

  publier(code: string, numero: number): Observable<ProcedurePublicationVue> {
    return this.api.post<ProcedurePublicationVue>(`${this.base(code)}/${numero}/publier`, {});
  }
}
