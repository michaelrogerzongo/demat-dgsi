import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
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
      </div>
      <div class="card cadre">
        <div class="outils">
          <div class="tabs" role="group" aria-label="Filtrer les notifications">
            <button type="button" [attr.aria-pressed]="!seulementNonLues()" (click)="liste.aller(1, { etat: '' })">Toutes</button>
            <button type="button" [attr.aria-pressed]="seulementNonLues()" (click)="liste.aller(1, { etat: 'non-lues' })">Non lues <span class="nombre">{{ service.nonLues() }}</span></button>
          </div>
          @if (service.nonLues() > 0) {
            <button class="btn btn-secondary btn-sm" type="button" [disabled]="envoi()" (click)="toutLire()">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12.5l4.5 4.5L16 7.5M11.5 16l1 1L22 7.5" /></svg>
              Tout marquer comme lu
            </button>
          }
        </div>
        @if (erreur()) {
          <div class="empty"><h3>Vos notifications n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button></div>
        } @else if (page(); as p) {
          @if (p.lignes.length) {
            <app-notifications-liste [notifications]="p.lignes" />
            <app-pagination [position]="p" nom="notifications" (aller)="liste.aller($event)" />
          } @else if (seulementNonLues()) {
            <div class="empty"><h3>Vous avez tout lu</h3><p>Les prochaines nouvelles de vos demandes apparaîtront ici.</p></div>
          } @else {
            <div class="empty"><h3>Aucune notification</h3><p>Vous serez prévenu ici à chaque étape de vos demandes.</p></div>
          }
        } @else {
          <div class="empty">Chargement…</div>
        }
      </div>
    </div>
  `,
  styles: `
    .cadre { border-top: 4px solid var(--primary); box-shadow: 0 1px 2px rgba(0,38,0,.05), 0 10px 28px rgba(0,38,0,.07); }
    .outils { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px 20px; padding: 12px 18px; background: var(--primary-soft); border-bottom: 1px solid var(--line); border-radius: 6px 6px 0 0; }
  `
})
export class MesNotificationsComponent {
  service = inject(MesNotificationsService);
  liste = listeDansAdresse();
  /** Dans l'adresse, comme la page : le bouton Retour y ramène. */
  seulementNonLues = computed(() => this.liste.lire('etat') === 'non-lues');
  page = signal<PageMesNotifications | null>(null);
  erreur = signal(false);
  envoi = signal(false);
  private requete?: Subscription;

  constructor() {
    effect(() => { this.liste.page(); this.seulementNonLues(); untracked(() => this.charger()); });
  }

  charger(): void {
    this.erreur.set(false);
    this.requete?.unsubscribe();
    this.requete = this.service.lister(this.liste.page(), this.seulementNonLues()).subscribe({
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
