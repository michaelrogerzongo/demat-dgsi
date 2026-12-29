import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { TableauDeBord } from '../models/tableau-de-bord.model';

/** Chiffres du tableau de bord : le serveur ne renvoie que ceux du périmètre de la personne. */
@Injectable({ providedIn: 'root' })
export class TableauDeBordService {
  private api = inject(ApiService);

  lire(): Observable<TableauDeBord> {
    return this.api.get<TableauDeBord>('/tableau-de-bord');
  }
}
