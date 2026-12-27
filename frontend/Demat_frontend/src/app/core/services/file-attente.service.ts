import { Injectable, inject } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import { ApiService } from './api.service';
import { DossierService } from './dossier.service';
import { LigneFileAttente } from '../models/file-attente.model';

/**
 * File d'attente d'un agent (cas complet 2.1).
 * Backend : GET /agent/file-attente
 * Réservé aux rôles AGENT, ADMIN, SUPER_ADMIN.
 */
@Injectable({ providedIn: 'root' })
export class FileAttenteService {
  private api = inject(ApiService);
  private dossiers = inject(DossierService);

  lister(): Observable<LigneFileAttente[]> {
    return this.api.get<LigneFileAttente[]>('/agent/file-attente');
  }

  /** Prend en charge un dossier (le retire de la file des autres intervenants). */
  prendreEnCharge(reference: string): Observable<unknown> {
    // Le serveur exige la révision lue, pour refuser une prise en charge concurrente.
    return this.dossiers.get(reference).pipe(
      switchMap(d => this.dossiers.prendreEnCharge(reference, d?.revision ?? 0))
    );
  }
}
