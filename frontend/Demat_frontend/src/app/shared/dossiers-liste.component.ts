import { Component, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DossierDto } from '../core/models/dossier.model';
import { ACTION_USAGER, etapeDossier, parcoursDossier } from '../core/etat';
import { EtatBadgeComponent } from './etat-badge.component';
import { EtatIconeComponent } from './etat-icone.component';

/** Liste de dossiers, avec leur avancement. */
@Component({
  selector: 'app-dossiers-liste',
  imports: [RouterLink, DatePipe, EtatBadgeComponent, EtatIconeComponent],
  template: `
    <div class="list">
      @for (d of dossiers(); track d.id) {
        @let action = base() === '/dossiers' ? actions[d.statut] : '';
        <a class="list-row dossier" [class.agir]="action" [routerLink]="[base(), d.reference]">
          <app-etat-icone [etat]="d.statut" />
          <div class="objet">
            <strong>{{ libelles()[d.procedureCode ?? ''] ?? d.procedureCode ?? 'Demande' }}</strong>
            <div class="faint mono">{{ d.reference }}{{ d.dateDepot ? ' · déposé le ' + (d.dateDepot | date:'dd/MM/yyyy') : ' · pas encore déposé' }}</div>
            @if (action) { <div class="action">{{ action }}</div> }
          </div>
          <span class="avancement">
            <span class="track-mini" aria-hidden="true">
              @for (e of parcours(d.statut); track e.code) { <i [class.done]="e.fait" [class.current]="e.courant"></i> }
            </span>
            <span class="faint">{{ etape(d.statut) }}</span>
          </span>
          <app-etat [statut]="d.statut" />
          <svg class="fleche" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
        </a>
      }
    </div>
  `,
  styles: `
    .dossier { display: grid; grid-template-columns: 42px minmax(0, 1fr) auto 200px 18px; gap: 8px 20px; border-left: 4px solid transparent; }
    .dossier.agir { border-left-color: var(--accent); }
    .action { margin-top: 2px; font-size: .92rem; font-weight: 650; color: var(--amber); }
    .avancement { display: grid; gap: 5px; white-space: nowrap; }
    .objet strong { font-size: 1.05rem; font-weight: 700; overflow-wrap: anywhere; }
    .fleche { color: var(--faint); }
    .dossier:hover .fleche { color: var(--primary); }
    @media (max-width: 720px) {
      .dossier { grid-template-columns: 42px minmax(0, 1fr) auto; gap: 10px 8px; }
      .objet { grid-column: 2 / -1; }
      .avancement { grid-column: 2; }
      .track-mini i { width: 17px; }
      app-etat-icone { align-self: start; }
      app-etat { align-self: center; }
      .fleche { display: none; }
    }
  `
})
export class DossiersListeComponent {
  dossiers = input.required<DossierDto[]>();
  base = input('/dossiers');
  libelles = input<Record<string, string>>({});
  parcours = parcoursDossier;
  protected etape = etapeDossier;
  protected actions = ACTION_USAGER;
}
