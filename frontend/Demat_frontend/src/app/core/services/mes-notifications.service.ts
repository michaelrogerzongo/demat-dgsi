import { inject, Injectable, signal } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { ApiService } from './api.service';
import { PAR_PAGE, Position } from '../../shared/pagination';

export interface MaNotification {
  id: string;
  type: string;
  message: string;
  reference: string | null;
  statutDossier: string | null;
  date: string;
  lue: boolean;
}
export type PageMesNotifications = Position & { lignes: MaNotification[] };

@Injectable({ providedIn: 'root' })
export class MesNotificationsService {
  private api = inject(ApiService);
  private _nonLues = signal(0);
  /** Affiché dans l'en-tête, tenu à jour par les actions ci-dessous. */
  nonLues = this._nonLues.asReadonly();

  compter(): void {
    this.api.get<{ nombre: number }>('/mes-notifications/non-lues').subscribe({
      next: r => this._nonLues.set(r?.nombre ?? 0),
      error: () => {}
    });
  }

  lister(page: number, nonLues = false, taille = PAR_PAGE): Observable<PageMesNotifications> {
    return this.api.get<PageMesNotifications>('/mes-notifications',
      new HttpParams().set('page', page).set('taille', taille).set('nonLues', nonLues));
  }

  marquerLue(n: MaNotification): Observable<unknown> {
    return this.api.put(`/mes-notifications/${encodeURIComponent(n.id)}/lue`, null).pipe(tap(() => this.compter()));
  }

  toutMarquerLu(): Observable<unknown> {
    return this.api.put('/mes-notifications/lues', null).pipe(tap(() => this._nonLues.set(0)));
  }
}
