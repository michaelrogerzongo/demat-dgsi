import { Component, inject, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { EtatIconeComponent } from '../shared/etat-icone.component';
import { MaNotification, MesNotificationsService } from '../core/services/mes-notifications.service';

/** Une ligne par notification. L'ouvrir la marque lue et mène au dossier. */
@Component({
  selector: 'app-notifications-liste',
  imports: [DatePipe, EtatIconeComponent],
  template: `
    <ul>
      @for (n of notifications(); track n.id) {
        <li [class.nouvelle]="!n.lue">
          <button type="button" (click)="ouvrir(n)">
            <app-etat-icone [etat]="n.statutDossier ?? n.type" />
            <span class="texte">
              @if (!n.lue) { <span class="cache">Non lue. </span> }
              {{ n.message }}
              <span class="faint date">{{ n.date | date:'dd/MM/yyyy à HH:mm' }}</span>
            </span>
            @if (n.reference) { <span class="lien">{{ n.statutDossier === 'EN_ATTENTE_COMPLEMENT' && !n.lue ? 'Répondre' : 'Voir le dossier' }}</span> }
            <svg class="fleche" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
          </button>
        </li>
      }
    </ul>
  `,
  styles: `
    ul { list-style: none; margin: 0; padding: 0; }
    li + li { border-top: 1px solid var(--line); }
    button { display: flex; align-items: center; gap: 16px; width: 100%; padding: 13px 22px; font: inherit; color: inherit; text-align: left; background: none; border: 0; border-left: 4px solid transparent; cursor: pointer; }
    button:hover { background: var(--sunken); }
    button:focus-visible { outline-offset: -2px; }
    /* Non lue : trait orange et texte gras, jamais la couleur seule. */
    .nouvelle button { border-left-color: var(--accent); }
    .nouvelle .texte { font-weight: 650; }
    .texte { flex: 1; min-width: 0; overflow-wrap: anywhere; }
    .date { display: block; margin-top: 2px; font-size: .87rem; font-weight: 400; }
    .lien { flex: none; color: var(--primary); font-weight: 600; }
    .fleche { flex: none; color: var(--faint); }
    button:hover .fleche { color: var(--primary); }
    .cache { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
    @media (max-width: 600px) { button { align-items: flex-start; gap: 12px; padding: 13px 14px; } .fleche { align-self: center; } .lien { display: none; } }
  `
})
export class NotificationsListeComponent {
  private service = inject(MesNotificationsService);
  private router = inject(Router);
  notifications = input.required<MaNotification[]>();

  ouvrir(n: MaNotification): void {
    const aller = () => { if (n.reference) this.router.navigate(['/dossiers', n.reference]); };
    if (n.lue) { aller(); return; }
    // Le dossier s'ouvre même si la marque « lue » n'a pas pu être enregistrée.
    this.service.marquerLue(n).pipe(finalize(aller)).subscribe({ next: () => { n.lue = true; }, error: () => {} });
  }
}
