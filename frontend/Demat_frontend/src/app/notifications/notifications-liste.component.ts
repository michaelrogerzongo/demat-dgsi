import { Component, inject, input } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { MaNotification, MesNotificationsService } from '../core/services/mes-notifications.service';

/** Une ligne par notification. L'ouvrir la marque lue et mène au dossier. */
@Component({
  selector: 'app-notifications-liste',
  imports: [DatePipe],
  template: `
    <ul>
      @for (n of notifications(); track n.id) {
        <li [class.nouvelle]="!n.lue">
          <button type="button" (click)="ouvrir(n)">
            <span class="point" aria-hidden="true"></span>
            <span class="texte">
              @if (!n.lue) { <span class="cache">Non lue. </span> }
              {{ n.message }}
              <span class="faint date">{{ n.date | date:'dd/MM/yyyy HH:mm' }}</span>
            </span>
            @if (n.reference) { <span class="lien">{{ n.statutDossier === 'EN_ATTENTE_COMPLEMENT' && !n.lue ? 'Répondre' : 'Voir le dossier' }}</span> }
          </button>
        </li>
      }
    </ul>
  `,
  styles: `
    ul { list-style: none; margin: 0; padding: 0; }
    li + li { border-top: 1px solid var(--line); }
    button { display: flex; align-items: baseline; gap: 12px; width: 100%; padding: 14px 22px; font: inherit; color: inherit; text-align: left; background: none; border: 0; cursor: pointer; }
    button:hover { background: var(--primary-soft); }
    .point { flex: none; width: 8px; height: 8px; border-radius: 50%; }
    .nouvelle .point { background: var(--accent); }
    .nouvelle .texte { font-weight: 600; }
    .texte { flex: 1; min-width: 0; overflow-wrap: anywhere; }
    .date { display: block; margin-top: 2px; font-size: .82rem; font-weight: 400; }
    .lien { flex: none; color: var(--primary); font-weight: 500; }
    .cache { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
    @media (max-width: 600px) { button { padding: 14px 16px; } .lien { display: none; } }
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
