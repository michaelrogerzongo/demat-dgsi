import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  AffectationCreation,
  AffectationVue,
  TypeUtilisateur,
  UtilisateurModification,
  UtilisateurVue
} from '../models/utilisateur.model';

@Injectable({ providedIn: 'root' })
export class AdminUtilisateurService {
  private api = inject(ApiService);

  private base = '/admin/utilisateurs';

  lister(type?: TypeUtilisateur): Observable<UtilisateurVue[]> {
    if (type) {
      return this.api.get<UtilisateurVue[]>(`${this.base}?type=${encodeURIComponent(type)}`);
    }
    return this.api.get<UtilisateurVue[]>(this.base);
  }

  consulter(id: string): Observable<UtilisateurVue> {
    return this.api.get<UtilisateurVue>(`${this.base}/${encodeURIComponent(id)}`);
  }

  modifier(id: string, demande: UtilisateurModification): Observable<UtilisateurVue> {
    return this.api.put<UtilisateurVue>(`${this.base}/${encodeURIComponent(id)}`, demande);
  }

  activer(id: string): Observable<UtilisateurVue> {
    return this.api.post<UtilisateurVue>(`${this.base}/${encodeURIComponent(id)}/activer`, {});
  }

  desactiver(id: string): Observable<UtilisateurVue> {
    return this.api.post<UtilisateurVue>(`${this.base}/${encodeURIComponent(id)}/desactiver`, {});
  }

  affectations(id: string): Observable<AffectationVue[]> {
    return this.api.get<AffectationVue[]>(`${this.base}/${encodeURIComponent(id)}/affectations`);
  }

  creerAffectation(demande: AffectationCreation): Observable<AffectationVue> {
    return this.api.post<AffectationVue>(`${this.base}/affectations`, demande);
  }

  revoquerAffectation(affectationId: string): Observable<void> {
    return this.api.delete<void>(`${this.base}/affectations/${encodeURIComponent(affectationId)}`);
  }
}
