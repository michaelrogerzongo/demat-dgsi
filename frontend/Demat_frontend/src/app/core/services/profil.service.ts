import { Injectable, computed, inject, signal } from '@angular/core';
import { ApiService } from './api.service';
import { Observable, catchError, of, shareReplay, tap } from 'rxjs';
import { UtilisateurVue } from '../models/utilisateur.model';

/**
 * Compte et profils métier de l'utilisateur connecté.
 * GET /moi crée aussi le compte en base au premier accès : sans cet appel,
 * un nouvel agent n'apparaît pas dans l'administration.
 */
@Injectable({ providedIn: 'root' })
export class ProfilService {
  private api = inject(ApiService);

  moi = signal<UtilisateurVue | null>(null);
  compteDesactive = signal(false);

  affectations = computed(() => (this.moi()?.affectations ?? []).filter(a => a.active));

  /** Une ligne par profil, ex. « Agent · DGSI ». */
  libelles = computed(() => this.affectations().map(a => `${a.profilNom} · ${a.organisationNom}`));

  /** Un seul appel, partagé par le menu et les gardes de routes. */
  private chargement?: Observable<unknown>;

  charger(): Observable<unknown> {
    return this.chargement ??= this.api.get<UtilisateurVue>('/moi').pipe(
      tap(u => this.moi.set(u)),
      catchError(e => {
        this.compteDesactive.set(e?.status === 403);
        this.chargement = undefined;
        return of(null);
      }),
      shareReplay(1)
    );
  }

  /** Nomme les managers et crée les procédures de son organisation. */
  adminOrganisation = computed(() => this.aProfil('ADMIN_ORGANISATION'));
  /** Configure et publie ses procédures, affecte les agents. */
  manager = computed(() => this.aProfil('RESPONSABLE_PROCEDURE'));

  aProfil(...codes: string[]): boolean {
    return this.affectations().some(a => codes.includes(a.profilCode));
  }
}
