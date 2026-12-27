import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { environment } from '../../../environments/environment';
import {
  ActeADelivrer,
  ActeCreationDto,
  ActeDelivreDto,
  ChampValeurDto,
  DecisionOperation,
  DossierCreate,
  DossierDto,
  DroitsDossier,
  HistoriqueOperationDto,
  ObservationDto,
  TransitionRequest
} from '../models/dossier.model';

@Injectable({ providedIn: 'root' })
export class DossierService {
  private api = inject(ApiService);

  lister(filtres: { usagerId?: string; statut?: string } = {}): Observable<DossierDto[] | null> {
    let params = new HttpParams();
    if (filtres.usagerId) params = params.set('usagerId', filtres.usagerId);
    if (filtres.statut) params = params.set('statut', filtres.statut);
    return this.api.get<DossierDto[] | null>('/dossiers', params);
  }

  get(reference: string): Observable<DossierDto | null> {
    return this.api.get<DossierDto | null>(`/dossiers/${encodeURIComponent(reference)}`);
  }

  droits(reference: string): Observable<DroitsDossier> {
    return this.api.get<DroitsDossier>(`/dossiers/${encodeURIComponent(reference)}/habilitations`);
  }

  creer(dossier: DossierCreate): Observable<DossierDto | null> {
    return this.api.post<DossierDto | null>('/dossiers', dossier);
  }

  transitionner(body: TransitionRequest): Observable<DossierDto | null> {
    return this.api.post<DossierDto | null>('/dossiers/transition', body);
  }

  prendreEnCharge(reference: string, revision: number): Observable<DossierDto | null> {
    return this.api.post<DossierDto | null>(
      `/dossiers/${encodeURIComponent(reference)}/prendre-en-charge`,
      { revision }
    );
  }

  decider(reference: string, revision: number, decision: DecisionOperation,
          commentaire?: string): Observable<DossierDto | null> {
    return this.api.post<DossierDto | null>(
      `/dossiers/${encodeURIComponent(reference)}/decider`,
      { revision, decision, commentaire }
    );
  }

  listerHistoriqueOperations(reference: string): Observable<HistoriqueOperationDto[]> {
    return this.api.get<HistoriqueOperationDto[]>(
      `/dossiers/${encodeURIComponent(reference)}/historique-operations`
    );
  }

  listerObservations(reference: string): Observable<ObservationDto[]> {
    return this.api.get<ObservationDto[]>(
      `/dossiers/${encodeURIComponent(reference)}/observations`
    );
  }

  ajouterObservation(reference: string, contenu: string): Observable<ObservationDto> {
    return this.api.post<ObservationDto>(
      `/dossiers/${encodeURIComponent(reference)}/observations`,
      { contenu }
    );
  }

  listerActes(dossierId: string): Observable<ActeDelivreDto[]> {
    return this.api.get<ActeDelivreDto[]>(`/actes/dossier/${encodeURIComponent(dossierId)}`);
  }

  delivrerActe(body: ActeCreationDto): Observable<ActeDelivreDto> {
    return this.api.post<ActeDelivreDto>('/actes', body);
  }

  /** Dossiers acceptés en attente de leur acte, pour le manager connecté. */
  actesADelivrer(): Observable<ActeADelivrer[]> {
    return this.api.get<ActeADelivrer[]>('/actes/a-delivrer');
  }

  annulerActe(id: string, motif: string): Observable<ActeDelivreDto> {
    return this.api.put<ActeDelivreDto>(`/actes/${encodeURIComponent(id)}/annuler`, { motif });
  }

  getPdfUrl(reference: string): string {
    return `${environment.apiUrl}/actes/${encodeURIComponent(reference)}/pdf`;
  }

  getPdfBlob(reference: string): Observable<Blob> {
    return this.api.getBlob(`/actes/${encodeURIComponent(reference)}/pdf`);
  }

  uploaderFichier(dossierId: string, champId: string, fichier: File): Observable<ChampValeurDto> {
    const form = new FormData();
    form.append('dossierId', dossierId);
    form.append('champId', champId);
    form.append('file', fichier);
    return this.api.postMultipart<ChampValeurDto>('/champ-valeurs/fichier', form);
  }

  telechargerFichier(valeurId: string): Observable<Blob> {
    return this.api.getBlob(`/champ-valeurs/${encodeURIComponent(valeurId)}/fichier`);
  }

  sauvegarderChamps(dossierId: string, operationId: string,
                     valeurs: Record<string, string>,
                     verifierObligatoires: boolean): Observable<unknown> {
    return this.api.post<unknown>('/champ-valeurs/operation', {
      dossierId,
      operationId,
      valeurs,
      verifierObligatoires
    });
  }
}
