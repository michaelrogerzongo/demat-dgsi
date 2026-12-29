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
        <a class="list-row dossier" [routerLink]="[base(), d.reference]">
          <div class="objet">
            <strong>{{ libelles()[d.procedureCode ?? ''] ?? d.procedureCode ?? 'Demande' }}</strong>
            <div class="faint mono">{{ d.reference }}{{ d.dateDepot ? ' · déposé le ' + (d.dateDepot | date:'dd/MM/yyyy') : ' · pas encore déposé' }}</div>
          </div>
          <span class="track-mini" aria-hidden="true">
            @for (e of parcours(d.statut); track e.code) { <i [class.done]="e.fait" [class.current]="e.courant"></i> }
          </span>
          <app-etat [statut]="d.statut" />
          <svg class="fleche" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
        </a>
      }
    </div>
  `,
  styles: `
    .dossier { display: grid; grid-template-columns: minmax(0, 1fr) auto 230px 18px; gap: 8px 24px; }
    .objet strong { font-size: 1.05rem; font-weight: 700; overflow-wrap: anywhere; }
    .fleche { color: var(--faint); }
    .dossier:hover .fleche { color: var(--primary); }
    @media (max-width: 720px) {
      .dossier { grid-template-columns: minmax(0, 1fr) auto; }
      .objet { grid-column: 1 / -1; }
      .fleche { display: none; }
    }
  `
})
export class DossiersListeComponent {
  dossiers = input.required<DossierDto[]>();
  base = input('/dossiers');
  libelles = input<Record<string, string>>({});
  parcours = parcoursDossier;
}
