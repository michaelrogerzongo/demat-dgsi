import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import {
  OrganisationCreation,
  OrganisationModification,
  OrganisationVue
} from '../models/organisation.model';

@Injectable({ providedIn: 'root' })
export class AdminOrganisationService {
  private api = inject(ApiService);

  private base = '/admin/organisations';

  arborescence(): Observable<OrganisationVue[]> {
    return this.api.get<OrganisationVue[]>(this.base);
  }

  consulter(id: string): Observable<OrganisationVue> {
    return this.api.get<OrganisationVue>(`${this.base}/${encodeURIComponent(id)}`);
  }

  creer(demande: OrganisationCreation): Observable<OrganisationVue> {
    return this.api.post<OrganisationVue>(this.base, demande);
  }

  modifier(id: string, demande: OrganisationModification): Observable<OrganisationVue> {
    return this.api.put<OrganisationVue>(`${this.base}/${encodeURIComponent(id)}`, demande);
  }

  activer(id: string): Observable<OrganisationVue> {
    return this.api.post<OrganisationVue>(`${this.base}/${encodeURIComponent(id)}/activer`, {});
  }

  desactiver(id: string): Observable<OrganisationVue> {
    return this.api.post<OrganisationVue>(`${this.base}/${encodeURIComponent(id)}/desactiver`, {});
  }
}
