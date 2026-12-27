import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FileAttenteService } from '../core/services/file-attente.service';
import { messageErreur } from '../core/services/admin-procedure.service';
import { LigneFileAttente, parUrgence } from '../core/models/file-attente.model';
import { DossierService } from '../core/services/dossier.service';
import { ProfilService } from '../core/services/profil.service';
import { ActeADelivrer, DossierDto } from '../core/models/dossier.model';
import { DossiersListeComponent } from '../shared/dossiers-liste.component';
import { DelaiBadgeComponent } from '../shared/delai-badge.component';

@Component({
  selector: 'app-queue',
  imports: [RouterLink, DatePipe, DelaiBadgeComponent, DossiersListeComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Mes dossiers</h1>
          <p>Les étapes qui vous sont confiées, les plus urgentes en premier.</p>
        </div>
        <button class="btn btn-secondary" type="button" (click)="charger()" [disabled]="chargement()">Rafraîchir</button>
      </div>

      @if (message()) { <div class="alert alert-info section" role="status">{{ message() }}</div> }
      @if (erreur()) { <div class="alert alert-error section" role="alert">{{ erreur() }}</div> }

      <div class="tabs" role="group" aria-label="Filtrer les dossiers" style="margin-bottom:12px">
        <button type="button" [attr.aria-pressed]="vue() === 'tous'" (click)="vue.set('tous')">À traiter ({{ lignes().length }})</button>
        <button type="button" [attr.aria-pressed]="vue() === 'libres'" (click)="vue.set('libres')">À prendre ({{ libres().length }})</button>
        <button type="button" [attr.aria-pressed]="vue() === 'miens'" (click)="vue.set('miens')">Entre mes mains ({{ lignes().length - libres().length }})</button>
        <button type="button" [attr.aria-pressed]="vue() === 'suivis'" (click)="vue.set('suivis')">Tous les dossiers ({{ suivis().length }})</button>
        @if (profil.manager() || actes().length) {
          <button type="button" [attr.aria-pressed]="vue() === 'actes'" (click)="vue.set('actes')">Actes à délivrer ({{ actes().length }})</button>
        }
      </div>

      <div class="card">
        @if (chargement()) {
          <div class="empty">Chargement…</div>
        } @else if (vue() === 'actes') {
          @for (a of actes(); track a.dossierReference) {
            <div class="work">
              <div><strong>{{ a.procedureLibelle }}</strong><div class="meta mono">{{ a.dossierReference }}</div></div>
              <div>{{ a.usagerNom ?? '—' }}<div class="meta">Accepté le {{ a.accepteLe | date:'dd/MM/yyyy' }}</div></div>
              <span></span>
              <a class="btn btn-primary btn-sm" [routerLink]="['/agent/dossier', a.dossierReference]">Ouvrir</a>
            </div>
          } @empty {
            <div class="empty"><h3>Aucun acte à délivrer</h3><p>Les dossiers acceptés qui attendent leur document apparaîtront ici.</p></div>
          }
        } @else if (vue() === 'suivis') {
          <app-dossiers-liste [dossiers]="suivis()" base="/agent/dossier" />
          @if (!suivis().length) { <div class="empty"><h3>Aucun dossier</h3><p>Les dossiers déposés sur vos procédures ou vos opérations apparaîtront ici.</p></div> }
        } @else {
          @for (l of visibles(); track l.historiqueId) {
            <div class="work" [class.late]="(l.delaiRestantJours ?? 1) < 0" [class.today]="l.delaiRestantJours === 0">
              <div>
                <strong>{{ l.operationLibelle ?? l.operationCode ?? '—' }}</strong>
                <div class="meta mono">{{ l.dossierReference }} · {{ l.procedureCode }}</div>
              </div>
              <div>
                {{ l.usagerNom ?? '—' }}
                <div class="meta">Arrivé le {{ l.arrivee | date:'dd/MM/yyyy à HH:mm' }}</div>
              </div>
              <app-delai [jours]="l.delaiRestantJours" />
              @if (!l.prisEnChargeParId) {
                <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === l.dossierReference" (click)="prendreEnCharge(l)">
                  {{ enCours() === l.dossierReference ? 'Prise en cours…' : 'Prendre en charge' }}
                </button>
              } @else {
                <a class="btn btn-primary btn-sm" [routerLink]="['/agent/dossier', l.dossierReference]">Traiter</a>
              }
            </div>
          } @empty {
            <div class="empty">
              <h3>{{ lignes().length ? 'Aucun dossier dans cette vue' : 'Aucun dossier à traiter' }}</h3>
              <p>Les nouvelles étapes qui vous reviennent apparaîtront ici.</p>
            </div>
          }
        }
      </div>
    </div>
  `
})
export class QueueComponent implements OnInit {
  private fileAttente = inject(FileAttenteService);
  private dossiers = inject(DossierService);
  profil = inject(ProfilService);

  actes = signal<ActeADelivrer[]>([]);

  lignes = signal<LigneFileAttente[]>([]);
  vue = signal<'tous' | 'libres' | 'miens' | 'suivis' | 'actes'>(
    inject(ActivatedRoute).snapshot.queryParamMap.get('vue') === 'actes' ? 'actes' : 'tous');
  suivis = signal<DossierDto[]>([]);
  libres = computed(() => this.lignes().filter(l => !l.prisEnChargeParId));
  visibles = computed(() => this.vue() === 'tous' ? this.lignes()
    : this.lignes().filter(l => !l.prisEnChargeParId === (this.vue() === 'libres')));
  chargement = signal(true);
  erreur = signal('');
  message = signal('');
  enCours = signal<string | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set('');
    // Le serveur ne renvoie que les dossiers des procédures et opérations confiées.
    this.dossiers.lister().subscribe({ next: l => this.suivis.set(l ?? []), error: () => {} });
    this.dossiers.actesADelivrer().subscribe({
      next: l => this.actes.set(l ?? []),
      error: e => this.erreur.set(messageErreur(e, 'Les actes à délivrer n\'ont pas pu être chargés.'))
    });
    this.fileAttente.lister().subscribe({
      next: data => {
        this.lignes.set([...(data ?? [])].sort(parUrgence));
        this.chargement.set(false);
      },
      error: e => {
        this.erreur.set(messageErreur(e, 'La file d\'attente n\'a pas pu être chargée.'));
        this.chargement.set(false);
      }
    });
  }

  prendreEnCharge(l: LigneFileAttente): void {
    this.enCours.set(l.dossierReference);
    this.erreur.set('');
    this.message.set('');
    this.fileAttente.prendreEnCharge(l.dossierReference).subscribe({
      next: () => {
        this.message.set(`Vous avez pris en charge le dossier ${l.dossierReference}.`);
        this.enCours.set(null);
        this.charger();
      },
      error: e => {
        this.erreur.set(messageErreur(e, 'La prise en charge a échoué.'));
        this.enCours.set(null);
      }
    });
  }
}
