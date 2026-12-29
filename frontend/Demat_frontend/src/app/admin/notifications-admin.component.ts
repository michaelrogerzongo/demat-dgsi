import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/services/api.service';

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

@Component({
  selector: 'app-notifications-admin',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
    <div class="page">
      <p style="margin-bottom:14px"><a routerLink="/dashboard">← Tableau de bord</a></p>
      <div class="page-head">
        <div>
          <h1>Notifications</h1>
          <p class="muted" style="margin:0">Journal des messages envoyés au citoyen (SMTP en attente).</p>
        </div>
        <div class="row-wrap">
          <select class="input" [(ngModel)]="filtreStatut" (ngModelChange)="rafraichir()" name="filtreStatut"
                  style="min-width:180px">
            <option value="">Tous les statuts</option>
            <option value="EN_ATTENTE">En attente</option>
            <option value="ENVOYEE">Envoyées</option>
            <option value="ECHEC">Échecs</option>
          </select>
          <select class="input" [(ngModel)]="filtreType" (ngModelChange)="rafraichir()" name="filtreType"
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

      @if (chargement()) {
        <div class="empty">Chargement…</div>
      } @else if (notifications().length === 0) {
        <div class="empty">Aucune notification.</div>
      } @else {
        <div class="card card-pad">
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
                @for (n of notifications(); track n.id) {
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
        </div>
      }
    </div>
  `
})
export class NotificationsAdminComponent implements OnInit {
  private api = inject(ApiService);

  notifications = signal<NotificationDto[]>([]);
  chargement = signal(false);
  erreur = signal('');
  filtreStatut = '';
  filtreType = '';

  ngOnInit(): void { this.rafraichir(); }

  rafraichir(): void {
    this.chargement.set(true);
    this.erreur.set('');
    const params: string[] = [];
    if (this.filtreStatut) params.push('statut=' + encodeURIComponent(this.filtreStatut));
    if (this.filtreType) params.push('type=' + encodeURIComponent(this.filtreType));
    const url = '/admin/notifications' + (params.length ? '?' + params.join('&') : '');
    this.api.get<NotificationDto[]>(url).subscribe({
      next: list => { this.chargement.set(false); this.notifications.set(list ?? []); },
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
