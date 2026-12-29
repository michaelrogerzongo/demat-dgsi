import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossierService } from '../core/services/dossier.service';
import { FileAttenteService } from '../core/services/file-attente.service';
import { TableauDeBordService } from '../core/services/tableau-de-bord.service';
import { MaNotification, MesNotificationsService } from '../core/services/mes-notifications.service';
import { ProfilService } from '../core/services/profil.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { DossierDto } from '../core/models/dossier.model';
import { TableauDeBord } from '../core/models/tableau-de-bord.model';
import { LigneFileAttente, parUrgence } from '../core/models/file-attente.model';
import { DelaiBadgeComponent } from '../shared/delai-badge.component';
import { DossiersListeComponent } from '../shared/dossiers-liste.component';
import { NotificationsListeComponent } from '../notifications/notifications-liste.component';
import { DemarcheCarteComponent } from '../shared/demarche-carte.component';
import { PilotageComponent } from './pilotage.component';
import { ChiffreComponent } from './chiffre.component';
import { GraphiqueEtatsComponent } from './graphique-etats.component';
import { GraphiqueJoursComponent } from './graphique-jours.component';

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DelaiBadgeComponent, DossiersListeComponent, DemarcheCarteComponent, NotificationsListeComponent, PilotageComponent, ChiffreComponent, GraphiqueEtatsComponent, GraphiqueJoursComponent],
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
        @if (erreurChiffres()) {
          <div class="alert alert-error section" role="alert">Les chiffres n'ont pas pu être chargés. <button class="btn btn-secondary btn-sm" type="button" (click)="chargerChiffres()">Réessayer</button></div>
        }
        @if (chiffres()?.plateforme; as pl) {
          <div class="figures section">
            <a class="card lien" routerLink="/admin/organisations"><app-chiffre icone="organisation" ton="vert" [valeur]="pl.organisations" libelle="Organisations actives" /></a>
            <a class="card lien" routerLink="/admin/utilisateurs"><app-chiffre icone="personnes" ton="bleu" [valeur]="pl.utilisateurs" libelle="Utilisateurs actifs" /></a>
            <a class="card lien" routerLink="/catalogue"><app-chiffre icone="procedure" ton="vert" [valeur]="pl.proceduresPubliees" libelle="Procédures publiées" /></a>
            <app-chiffre class="card" icone="dossier" ton="orange" [valeur]="pl.dossiers" libelle="Dossiers déposés" />
          </div>
          <div class="deux">
            <app-graphique-jours titre="Dossiers déposés" [jours]="pl.depots" singulier="dossier déposé" pluriel="dossiers déposés" />
            <app-graphique-etats [dossiers]="pl.etats" />
          </div>
          <div class="card section">
            <div class="card-head"><h2>À régler</h2></div>
            <div class="list">
              @if (pl.agentsSansRole; as n) {
                <div class="list-row"><span>{{ n === 1 ? 'Une personne n\\'a' : n + ' personnes n\\'ont' }} aucun rôle dans une organisation.</span><a routerLink="/admin/utilisateurs">Donner un rôle</a></div>
              }
              @for (p of pl.sansOrganisation; track p.code) {
                <div class="list-row"><span>« {{ p.libelle }} » <span class="faint">{{ p.code }}</span> n'a pas d'organisation.</span><a [routerLink]="['/admin/procedures', p.code, 'modifier']">La rattacher</a></div>
              }
              @for (p of pl.sansManager; track p.code) {
                <div class="list-row"><span>« {{ p.libelle }} » <span class="faint">{{ p.code }}</span> n'a pas de manager.</span><span class="faint">À nommer par l'administrateur de l'organisation</span></div>
              }
              @if (!pl.agentsSansRole && !pl.sansOrganisation.length && !pl.sansManager.length) {
                <div class="muted">Rien à régler : chaque agent a un rôle, chaque procédure a une organisation et un manager.</div>
              }
            </div>
          </div>
        }
        @if (actesADelivrer(); as n) {
          <div class="alert alert-warning section">
            {{ n === 1 ? 'Un dossier accepté attend' : n + ' dossiers acceptés attendent' }} la délivrance de l'acte.
            <a routerLink="/agent/queue" [queryParams]="{ vue: 'actes' }">Voir les actes à délivrer</a>
          </div>
        }
        @if (chiffres()?.pilotage; as pi) { <app-pilotage [p]="pi" [manager]="profil.manager()" /> }
        @if (!traite()) {
          @if (!auth.isSuperAdmin() && !profil.adminOrganisation() && !profil.manager()) {
            <div class="card empty section"><h3>Aucun rôle ne vous est encore confié</h3><p>L'administrateur de votre organisation doit vous nommer manager, ou un manager vous affecter à une opération.</p></div>
          }
        } @else if (erreurFile()) {
          <div class="alert alert-error section" role="alert">Vos dossiers à traiter n'ont pas pu être chargés. Rechargez la page.</div>
        } @else {
          <div class="figures section">
            <app-chiffre class="card" icone="retard" [ton]="enRetard() ? 'orange' : 'gris'" [valeur]="enRetard()" libelle="En retard" />
            <app-chiffre class="card" icone="arrivee" ton="bleu" [valeur]="disponibles()" libelle="À prendre en charge" />
            <app-chiffre class="card" icone="dossier" ton="bleu" [valeur]="file().length - disponibles()" libelle="Déjà entre vos mains" />
            @if (chiffres(); as c) { <app-chiffre class="card" icone="accepte" ton="vert" [valeur]="c.traitesCeMois" [libelle]="(c.traitesCeMois > 1 ? 'Dossiers traités' : 'Dossier traité') + ' ce mois-ci'" /> }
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
          @if (chiffres(); as c) { <app-graphique-jours titre="Dossiers traités" [jours]="c.traitesParJour" singulier="dossier traité" pluriel="dossiers traités" /> }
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
        @if (nouvelles().length) {
          <div class="card section">
            <div class="card-head"><h2>{{ notifications.nonLues() > 1 ? notifications.nonLues() + ' nouvelles notifications' : 'Une nouvelle notification' }}</h2><a routerLink="/notifications">Toutes mes notifications</a></div>
            <app-notifications-liste [notifications]="nouvelles()" />
          </div>
        }
        @if (dossiers().length) {
          <div class="figures figures-ligne section">
            <app-chiffre class="card" icone="dossier" ton="bleu" [valeur]="enTraitement()" libelle="En cours de traitement" />
            <app-chiffre class="card" icone="retard" [ton]="aCompleter() ? 'orange' : 'gris'" [valeur]="aCompleter()" libelle="À compléter par vous" />
            <app-chiffre class="card" icone="accepte" ton="vert" [valeur]="dossiers().length - enTraitement() - aCompleter()" libelle="Terminées" />
          </div>
        }
        <div class="card section">
          <div class="card-head"><h2>Mes demandes</h2><a routerLink="/dossiers">Toutes mes demandes</a></div>
          @if (erreurDossiers()) {
            <div class="empty"><h3>Vos demandes n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="chargerDossiers()">Réessayer</button></div>
          } @else if (chargementDossiers()) {
            <div class="empty">Chargement de vos demandes…</div>
          } @else if (dossiers().length) {
            <app-dossiers-liste [dossiers]="dossiers().slice(0, 4)" [libelles]="libelles()" />
          } @else {
            <div class="empty"><h3>Aucune demande en cours</h3><p>Choisissez une démarche ci-dessous pour commencer.</p></div>
          }
        </div>

        <div class="spread" style="margin:32px 0 12px"><h2>Démarches disponibles</h2><a routerLink="/catalogue">Toutes les démarches</a></div>
        @if (erreurCatalogue()) {
          <div class="card empty"><h3>Les démarches n'ont pas pu être chargées</h3><button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button></div>
        } @else {
          <div class="tiles tiles-large">
            @for (p of procedures().slice(0, 6); track p.id) {
              <app-demarche-carte [p]="p" />
            } @empty { <p class="muted">Aucune démarche n'est publiée pour le moment.</p> }
          </div>
        }
      }
    </div>
  `,
  styles: `
    a.lien { color: inherit; }
    a.lien:hover { text-decoration: none; border-color: var(--primary); }
  `
})
export class DashboardComponent implements OnInit {
  auth = inject(AuthService);
  profil = inject(ProfilService);
  private tableau = inject(TableauDeBordService);
  private catalogue = inject(CatalogueService);
  private service = inject(DossierService);
  private fileAttente = inject(FileAttenteService);

  notifications = inject(MesNotificationsService);
  /** Les dernières non lues, montrées dès la connexion. */
  nouvelles = signal<MaNotification[]>([]);

  procedures = signal<ProcedureDto[]>([]);
  dossiers = signal<DossierDto[]>([]);
  file = signal<LigneFileAttente[]>([]);
  erreurCatalogue = signal(false);
  erreurDossiers = signal(false);
  erreurFile = signal(false);
  chargementDossiers = signal(true);

  actesADelivrer = signal(0);
  chiffres = signal<TableauDeBord | null>(null);
  erreurChiffres = signal(false);
  traite = computed(() => this.file().length > 0 || this.erreurFile() || this.profil.aProfil('INTERVENANT'));
  enRetard = computed(() => this.file().filter(l => (l.delaiRestantJours ?? 0) < 0).length);
  disponibles = computed(() => this.file().filter(l => !l.prisEnChargeParId).length);
  enTraitement = computed(() => this.dossiers().filter(d => d.statut === 'SOUMIS' || d.statut === 'EN_COURS').length);
  /** Ce qui attend le citoyen : un brouillon à déposer ou un complément à fournir. */
  aCompleter = computed(() => this.dossiers().filter(d => d.statut === 'BROUILLON' || d.statut === 'EN_ATTENTE_COMPLEMENT').length);
  complements = computed(() => this.dossiers().filter(d => d.statut === 'EN_ATTENTE_COMPLEMENT'));
  libelles = computed(() => Object.fromEntries(this.procedures().map(p => [p.code, p.libelle])));

  ngOnInit(): void {
    if (this.auth.isAgent()) {
      this.chargerChiffres();
      this.service.actesADelivrer().subscribe({ next: l => this.actesADelivrer.set(l?.length ?? 0), error: () => {} });
      this.fileAttente.lister().subscribe({
        next: l => this.file.set([...(l ?? [])].sort(parUrgence)),
        error: () => this.erreurFile.set(true)
      });
    } else {
      this.charger();
      this.chargerDossiers();
      this.notifications.lister(1, true, 3).subscribe({ next: p => this.nouvelles.set(p?.lignes ?? []), error: () => {} });
    }
  }

  chargerChiffres(): void {
    this.erreurChiffres.set(false);
    this.tableau.lire().subscribe({ next: t => this.chiffres.set(t), error: () => this.erreurChiffres.set(true) });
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
    this.chargementDossiers.set(true);
    this.service.lister({ usagerId: this.auth.user()?.id }).subscribe({
      next: data => { this.dossiers.set(data ?? []); this.chargementDossiers.set(false); },
      error: () => { this.erreurDossiers.set(true); this.chargementDossiers.set(false); }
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
