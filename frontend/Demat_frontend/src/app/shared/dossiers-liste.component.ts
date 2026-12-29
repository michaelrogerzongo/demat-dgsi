import { Component, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DossierDto } from '../core/models/dossier.model';
import { ACTION_USAGER, ETAT_TONE, etapeDossier, parcoursDossier } from '../core/etat';
import { EtatBadgeComponent } from './etat-badge.component';

const ICONES: Record<string, string> = {
  BROUILLON: 'M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z',
  SOUMIS: 'M22 2L11 13M22 2l-7 20-4-9-9-4z',
  EN_COURS: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2',
  EN_ATTENTE_COMPLEMENT: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7.5v5M12 16h.01',
  ACCEPTE: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM8 12.5l2.7 2.7L16 9.5',
  REFUSE: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM15 9l-6 6M9 9l6 6',
  ANNULE: 'M9 14L4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3'
};

/** Liste de dossiers, avec leur avancement. */
@Component({
  selector: 'app-dossiers-liste',
  imports: [RouterLink, DatePipe, EtatBadgeComponent],
  template: `
    <div class="list">
      @for (d of dossiers(); track d.id) {
        @let action = base() === '/dossiers' ? actions[d.statut] : '';
        <a class="list-row dossier" [class.agir]="action" [routerLink]="[base(), d.reference]">
          <span [class]="'icone ' + (tons[d.statut] ?? 'neutral')" aria-hidden="true"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="icones[d.statut] ?? icones['EN_COURS']" /></svg></span>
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
    .icone { display: grid; place-items: center; width: 42px; height: 42px; border-radius: var(--r-md); background: #e9efe9; color: #46564a; }
    .icone.info { background: var(--info-soft); color: var(--info); }
    .icone.warning { background: var(--amber-soft); color: var(--amber); }
    .icone.success { background: var(--success-soft); color: var(--success); }
    .icone.danger { background: var(--danger-soft); color: var(--danger); }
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
      .icone { align-self: start; }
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
  protected icones = ICONES;
  protected tons = ETAT_TONE;
  protected actions = ACTION_USAGER;
}
