import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { MesNotificationsService, PageMesNotifications } from '../core/services/mes-notifications.service';
import { listeDansAdresse } from '../shared/pagination';
import { PaginationComponent } from '../shared/pagination.component';
import { NotificationsListeComponent } from './notifications-liste.component';

@Component({
  selector: 'app-mes-notifications',
  imports: [NotificationsListeComponent, PaginationComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Notifications</h1><p>Les nouvelles de vos demandes, les plus récentes en premier.</p></div>
        @if (service.nonLues() > 0) {
          <button class="btn btn-secondary" type="button" [disabled]="envoi()" (click)="toutLire()">Tout marquer comme lu</button>
        }
      </div>
      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Vos notifications n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button></div>
        } @else if (page(); as p) {
          @if (p.lignes.length) {
            <app-notifications-liste [notifications]="p.lignes" />
            <app-pagination [position]="p" nom="notifications" (aller)="liste.aller($event)" />
          } @else {
            <div class="empty"><h3>Aucune notification</h3><p>Vous serez prévenu ici à chaque étape de vos demandes.</p></div>
          }
        } @else {
          <div class="empty">Chargement…</div>
        }
      </div>
    </div>
  `
})
export class MesNotificationsComponent {
  service = inject(MesNotificationsService);
  liste = listeDansAdresse();
  page = signal<PageMesNotifications | null>(null);
  erreur = signal(false);
  envoi = signal(false);
  private requete?: Subscription;

  constructor() {
    effect(() => { this.liste.page(); untracked(() => this.charger()); });
  }

  charger(): void {
    this.erreur.set(false);
    this.requete?.unsubscribe();
    this.requete = this.service.lister(this.liste.page()).subscribe({
      next: p => this.page.set(p),
      error: () => this.erreur.set(true)
    });
  }

  toutLire(): void {
    this.envoi.set(true);
    this.service.toutMarquerLu().subscribe({
      next: () => { this.envoi.set(false); this.charger(); },
      error: () => { this.envoi.set(false); this.erreur.set(true); }
    });
  }
}
