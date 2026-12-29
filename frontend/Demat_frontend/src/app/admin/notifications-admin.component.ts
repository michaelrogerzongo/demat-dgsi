import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { ApiService } from '../core/services/api.service';
import { listeDansAdresse, PAR_PAGE, Position } from '../shared/pagination';
import { PaginationComponent } from '../shared/pagination.component';

interface NotificationDto {
  id: string;
  destinataireId: string;
  destinataireEmail: string | null;
  typeNotification: string;
  canal: string;
  sujet: string;
  corps: string;
  priorite: number;
  statut: string;
  tentatives: number;
  maxTentatives: number;
  dateCreation: string;
}

/** Le journal grandit à chaque étape de chaque dossier : le serveur n'envoie qu'une page. */
type PageNotifications = Position & { lignes: NotificationDto[] };
const VIDE: PageNotifications = { lignes: [], numero: 1, pages: 1, de: 0, a: 0, total: 0 };

@Component({
  selector: 'app-notifications-admin',
  imports: [DatePipe, FormsModule, RouterLink, PaginationComponent],
  template: `
    <div class="page">
      <p style="margin-bottom:14px"><a routerLink="/dashboard">← Tableau de bord</a></p>
      <div class="page-head">
        <div>
          <h1>Notifications</h1>
          <p class="muted" style="margin:0">Journal des messages envoyés au citoyen (SMTP en attente).</p>
        </div>
        <div class="row-wrap">
          <select class="input" [ngModel]="statut()" (ngModelChange)="liste.aller(1, { statut: $event })" name="filtreStatut"
                  style="min-width:180px">
            <option value="">Tous les statuts</option>
            <option value="EN_ATTENTE">En attente</option>
            <option value="ENVOYEE">Envoyées</option>
            <option value="ECHEC">Échecs</option>
          </select>
          <select class="input" [ngModel]="type()" (ngModelChange)="liste.aller(1, { type: $event })" name="filtreType"
                  style="min-width:200px">
            <option value="">Tous les types</option>
            <option value="STATUT_DOSSIER">Statut dossier</option>
            <option value="ESCALADE_OPERATION">Escalade opération</option>
          </select>
          <button type="button" class="btn btn-secondary" (click)="rafraichir()" [disabled]="chargement()">
            Rafraîchir
          </button>
        </div>
      </div>

      @if (erreur()) { <div class="alert alert-error">{{ erreur() }}</div> }

      @if (chargement() && !page().total) {
        <div class="empty">Chargement…</div>
      } @else if (page().lignes.length === 0) {
        <div class="empty">Aucune notification.</div>
      } @else {
        <div class="card">
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>Type</th>
                  <th>Sujet</th>
                  <th>Destinataire</th>
                  <th>Priorité</th>
                  <th>Statut</th>
                  <th>Créée le</th>
                </tr>
              </thead>
              <tbody>
                @for (n of page().lignes; track n.id) {
                  <tr>
                    <td><span class="badge" [class]="badgeType(n.typeNotification)">{{ labelType(n.typeNotification) }}</span></td>
                    <td>
                      <strong>{{ n.sujet }}</strong>
                      <div class="faint" style="font-size: .87rem;margin-top:2px">{{ n.corps }}</div>
                    </td>
                    <td>{{ n.destinataireEmail ?? n.destinataireId }}</td>
                    <td>{{ n.priorite }}</td>
                    <td><span class="badge" [class]="badgeStatut(n.statut)">{{ n.statut }}</span></td>
                    <td>{{ n.dateCreation | date:'dd/MM/yyyy HH:mm' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <app-pagination [position]="page()" nom="notifications" (aller)="liste.aller($event)" />
        </div>
      }
    </div>
  `
})
export class NotificationsAdminComponent {
  private api = inject(ApiService);

  liste = listeDansAdresse();
  statut = computed(() => this.liste.lire('statut'));
  type = computed(() => this.liste.lire('type'));
  page = signal<PageNotifications>(VIDE);
  private requete?: Subscription;
  chargement = signal(false);
  erreur = signal('');

  constructor() {
    effect(() => {
      this.statut(); this.type(); this.liste.page();
      untracked(() => this.rafraichir());
    });
  }

  rafraichir(): void {
    this.chargement.set(true);
    this.erreur.set('');
    let params = new HttpParams().set('page', this.liste.page()).set('taille', PAR_PAGE);
    if (this.statut()) params = params.set('statut', this.statut());
    if (this.type()) params = params.set('type', this.type());
    // Une réponse en retard ne remplace pas la page demandée ensuite.
    this.requete?.unsubscribe();
    this.requete = this.api.get<PageNotifications | null>('/admin/notifications', params).subscribe({
      next: page => { this.chargement.set(false); this.page.set(page ?? VIDE); },
      error: e => { this.chargement.set(false); this.erreur.set(e?.error?.message ?? 'Erreur lors du chargement.'); }
    });
  }

  labelType(t: string): string {
    switch (t) {
      case 'STATUT_DOSSIER': return 'Statut dossier';
      case 'ESCALADE_OPERATION': return 'Escalade';
      default: return t;
    }
  }

  badgeType(t: string): string {
    switch (t) {
      case 'ESCALADE_OPERATION': return 'badge badge-warning';
      case 'STATUT_DOSSIER': return 'badge badge-info';
      default: return 'badge badge-neutral';
    }
  }

  badgeStatut(s: string): string {
    switch (s) {
      case 'ENVOYEE': return 'badge badge-success';
      case 'EN_ATTENTE': return 'badge badge-info';
      case 'ECHEC': return 'badge badge-danger';
      default: return 'badge badge-neutral';
    }
  }
}
