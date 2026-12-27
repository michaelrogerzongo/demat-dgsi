import { Component, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DossierDto } from '../core/models/dossier.model';
import { parcoursDossier } from '../core/etat';
import { EtatBadgeComponent } from './etat-badge.component';

/** Liste de dossiers, avec leur avancement. */
@Component({
  selector: 'app-dossiers-liste',
  imports: [RouterLink, DatePipe, EtatBadgeComponent],
  template: `
    <div class="list">
      @for (d of dossiers(); track d.id) {
        <a class="list-row" [routerLink]="[base(), d.reference]" style="flex-wrap:wrap">
          <div style="flex:1 1 260px">
            <strong>{{ libelles()[d.procedureCode ?? ''] ?? d.procedureCode ?? 'Demande' }}</strong>
            <div class="faint mono">{{ d.reference }}{{ d.dateDepot ? ' · déposé le ' + (d.dateDepot | date:'dd/MM/yyyy') : ' · pas encore déposé' }}</div>
          </div>
          <span class="track-mini" aria-hidden="true">
            @for (e of parcours(d.statut); track e.code) { <i [class.done]="e.fait" [class.current]="e.courant"></i> }
          </span>
          <app-etat [statut]="d.statut" />
        </a>
      }
    </div>
  `
})
export class DossiersListeComponent {
  dossiers = input.required<DossierDto[]>();
  base = input('/dossiers');
  libelles = input<Record<string, string>>({});
  parcours = parcoursDossier;
}
