import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossierService } from '../core/services/dossier.service';
import { FileAttenteService } from '../core/services/file-attente.service';
import { AdminProcedureService } from '../core/services/admin-procedure.service';
import { ProfilService } from '../core/services/profil.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { DossierDto } from '../core/models/dossier.model';
import { LigneFileAttente, parUrgence } from '../core/models/file-attente.model';
import { DelaiBadgeComponent } from '../shared/delai-badge.component';
import { DossiersListeComponent } from '../shared/dossiers-liste.component';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DelaiBadgeComponent, DossiersListeComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Bonjour {{ prenom() }}</h1>
          <p>{{ auth.isAgent() ? dateDuJour() : 'Suivez vos demandes ou commencez une démarche.' }}</p>
        </div>
        @if (!auth.isAgent()) { <a class="btn btn-primary" routerLink="/dossiers/nouveau">Nouvelle demande</a> }
      </div>

      @if (auth.isAgent()) {
        @if (orphelines().length) {
          <div class="alert alert-warning section">
            @for (p of orphelines(); track p.id) {
              <div>La procédure « {{ p.libelle }} » n'a pas d'organisation. <a [routerLink]="['/admin/procedures', p.code, 'modifier']">La rattacher</a></div>
            }
          </div>
        }
        @if (actesADelivrer(); as n) {
          <div class="alert alert-warning section">
            {{ n === 1 ? 'Un dossier accepté attend' : n + ' dossiers acceptés attendent' }} la délivrance de l'acte.
            <a routerLink="/agent/queue" [queryParams]="{ vue: 'actes' }">Voir les actes à délivrer</a>
          </div>
        }
        @if (!traite()) {
          @if (!auth.isSuperAdmin() && !profil.adminOrganisation()) {
            <div class="card empty section"><h3>Aucun rôle ne vous est encore confié</h3><p>L'administrateur de votre organisation doit vous nommer manager, ou un manager vous affecter à une opération.</p></div>
          }
        } @else if (erreurFile()) {
          <div class="alert alert-error section" role="alert">Vos dossiers à traiter n'ont pas pu être chargés. Rechargez la page.</div>
        } @else {
          <div class="figures section">
            <div class="card figure"><div class="value mono">{{ enRetard() }}</div><div class="label">En retard</div></div>
            <div class="card figure"><div class="value mono">{{ disponibles() }}</div><div class="label">À prendre en charge</div></div>
            <div class="card figure"><div class="value mono">{{ file().length - disponibles() }}</div><div class="label">Déjà entre vos mains</div></div>
          </div>
          <div class="card section">
            <div class="card-head"><h2>À traiter en premier</h2><a routerLink="/agent/queue">Toute la file</a></div>
            @for (l of file().slice(0, 5); track l.historiqueId) {
              <div class="work" [class.late]="(l.delaiRestantJours ?? 1) < 0" [class.today]="l.delaiRestantJours === 0">
                <div><strong>{{ l.operationLibelle ?? l.operationCode }}</strong><div class="meta mono">{{ l.dossierReference }}</div></div>
                <div>{{ l.usagerNom ?? '—' }}</div>
                <app-delai [jours]="l.delaiRestantJours" />
                <a [routerLink]="l.prisEnChargeParId ? ['/agent/dossier', l.dossierReference] : ['/agent/queue']">{{ l.prisEnChargeParId ? 'Traiter' : 'Voir' }}</a>
              </div>
            } @empty {
              <div class="empty">
                <h3>Rien à traiter pour le moment</h3>
                <p>Les étapes qui vous sont confiées apparaîtront ici.</p>
              </div>
            }
          </div>
        }
        <div class="tiles">
          @if (auth.isSuperAdmin()) {
            <a class="card tile" routerLink="/admin/organisations"><h3>Organisations</h3><p>Créer et tenir à jour les organisations.</p></a>
            <a class="card tile" routerLink="/admin/utilisateurs"><h3>Utilisateurs</h3><p>Nommer les administrateurs d'organisation.</p></a>
          }
          @if (profil.adminOrganisation() || profil.manager()) {
            <a class="card tile" routerLink="/admin/procedures"><h3>Procédures</h3><p>{{ profil.adminOrganisation() ? 'Créer les procédures de votre organisation.' : 'Configurer les opérations, affecter les agents et publier.' }}</p></a>
          }
          @if (profil.adminOrganisation() && !auth.isSuperAdmin()) {
            <a class="card tile" routerLink="/admin/utilisateurs"><h3>Utilisateurs</h3><p>Nommer les managers de procédure.</p></a>
          }
        </div>
      } @else {
        @if (complements().length) {
          <div class="alert alert-warning section">
            @for (d of complements(); track d.id) {
              <div>Un complément est demandé pour le dossier {{ d.reference }}. <a [routerLink]="['/dossiers', d.reference]">Répondre</a></div>
            }
          </div>
        }
        <div class="card section">
          <div class="card-head"><h2>Mes demandes</h2><a routerLink="/dossiers">Toutes mes demandes</a></div>
          @if (erreurDossiers()) {
            <div class="empty"><h3>Vos demandes n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="chargerDossiers()">Réessayer</button></div>
          } @else if (dossiers().length) {
            <app-dossiers-liste [dossiers]="dossiers().slice(0, 4)" [libelles]="libelles()" />
          } @else {
            <div class="empty"><h3>Aucune demande en cours</h3><p>Choisissez une démarche ci-dessous pour commencer.</p></div>
          }
        </div>

        <div class="spread" style="margin-bottom:12px"><h2>Démarches disponibles</h2><a routerLink="/catalogue">Toutes les démarches</a></div>
        @if (erreurCatalogue()) {
          <div class="card empty"><h3>Les démarches n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button></div>
        } @else {
          <div class="tiles">
            @for (p of procedures().slice(0, 6); track p.id) {
              <a class="card tile" [routerLink]="['/catalogue', p.code]"><h3>{{ p.libelle }}</h3><p>{{ p.description }}</p></a>
            } @empty { <p class="muted">Aucune démarche n'est publiée pour le moment.</p> }
          </div>
        }
      }
    </div>
  `
})
export class DashboardComponent implements OnInit {
  auth = inject(AuthService);
  profil = inject(ProfilService);
  private adminProcedures = inject(AdminProcedureService);
  private catalogue = inject(CatalogueService);
  private service = inject(DossierService);
  private fileAttente = inject(FileAttenteService);

  procedures = signal<ProcedureDto[]>([]);
  dossiers = signal<DossierDto[]>([]);
  file = signal<LigneFileAttente[]>([]);
  erreurCatalogue = signal(false);
  erreurDossiers = signal(false);
  erreurFile = signal(false);

  actesADelivrer = signal(0);
  orphelines = signal<ProcedureDto[]>([]);
  traite = computed(() => this.file().length > 0 || this.erreurFile() || this.profil.aProfil('INTERVENANT', 'RESPONSABLE_PROCEDURE'));
  enRetard = computed(() => this.file().filter(l => (l.delaiRestantJours ?? 0) < 0).length);
  disponibles = computed(() => this.file().filter(l => !l.prisEnChargeParId).length);
  complements = computed(() => this.dossiers().filter(d => d.statut === 'EN_ATTENTE_COMPLEMENT'));
  libelles = computed(() => Object.fromEntries(this.procedures().map(p => [p.code, p.libelle])));

  ngOnInit(): void {
    if (this.auth.isAgent()) {
      if (this.auth.isSuperAdmin()) {
        this.adminProcedures.lister().subscribe({
          next: l => this.orphelines.set((l ?? []).filter(p => !p.organisationId)),
          error: () => {}
        });
      }
      this.service.actesADelivrer().subscribe({ next: l => this.actesADelivrer.set(l?.length ?? 0), error: () => {} });
      this.fileAttente.lister().subscribe({
        next: l => this.file.set([...(l ?? [])].sort(parUrgence)),
        error: () => this.erreurFile.set(true)
      });
    } else {
      this.charger();
      this.chargerDossiers();
    }
  }

  charger(): void {
    this.erreurCatalogue.set(false);
    this.catalogue.getProcedures().subscribe({
      next: data => this.procedures.set((data ?? []).filter(p => p.active)),
      error: () => this.erreurCatalogue.set(true)
    });
  }

  chargerDossiers(): void {
    this.erreurDossiers.set(false);
    this.service.lister({ usagerId: this.auth.user()?.id }).subscribe({
      next: data => this.dossiers.set(data ?? []),
      error: () => this.erreurDossiers.set(true)
    });
  }

  prenom(): string {
    const u = this.auth.user();
    return u?.firstName || this.profil.moi()?.nom || u?.username || '';
  }

  dateDuJour(): string {
    const d = new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
    return d.charAt(0).toUpperCase() + d.slice(1);
  }
}
