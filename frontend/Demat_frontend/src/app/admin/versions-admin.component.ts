import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink, ActivatedRoute, Router } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminProcedureVersionService } from '../core/services/admin-procedure-version.service';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { AdminEditeurService } from '../core/services/admin-editeur.service';
import { ModeleActeComponent } from './modele-acte.component';
import { ContenuVersion, OperationContenu } from '../core/models/editeur.model';
import { ProcedureDto, ProcedureVersionAdminVue } from '../core/models/catalogue.model';

@Component({
  selector: 'app-versions-admin',
  imports: [RouterLink, DatePipe, ModeleActeComponent],
  template: `
    <div class="page">
      <p style="margin-bottom:14px"><a routerLink="/admin/procedures">← Procédures</a></p>

      <div class="page-head">
        <div>
          <h1>{{ procedure()?.libelle ?? code }}</h1>
          <p>Les versions sont créées automatiquement à chaque modification. Publier la nouvelle archive l'ancienne ; les dossiers déjà déposés gardent la leur.</p>
        </div>
        @if (procedure()?.configurable) {
          <button class="btn btn-primary" type="button" [disabled]="enCours() !== null" (click)="modifier()">
            {{ brouillon() ? 'Continuer la version ' + brouillon()!.versionNumero : 'Modifier la procédure' }}
          </button>
        }
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      @if (contenu(); as c) {
        <section class="card" style="margin-bottom:22px">
          <div class="card-head row-wrap" style="justify-content:space-between">
            <h2>Opérations de la version {{ c.numero }}</h2>
            @if (procedure()?.configurable) {
              <button class="btn btn-primary" type="button" [disabled]="enCours() !== null" (click)="modifier(true)">+ Ajouter une opération</button>
            }
          </div>
          @if (sansAgent() > 0) {
            <p class="alert alert-warning" style="margin:16px 22px">{{ sansAgent() === 1 ? 'Une opération n\\'a' : sansAgent() + ' opérations n\\'ont' }} aucun agent : {{ procedure()?.configurable ? 'cliquez dessus pour en associer un, sinon les dossiers y resteront bloqués.' : 'le manager de la procédure doit en associer un.' }}</p>
          }
          @if (c.operations.length > 0) {
            <div class="table-wrap">
              <table class="table">
                <thead><tr><th>N°</th><th>Opération</th><th>Champs</th><th>Agents intervenants</th><th>Délai</th><th class="right">Action</th></tr></thead>
                <tbody>
                  @for (o of c.operations; track o.id; let i = $index) {
                    <tr class="operation" (click)="voir(c.numero, o.code)">
                      <td class="mono">{{ i + 1 }}</td>
                      <td><strong>{{ o.libelle }}</strong></td>
                      <td class="mono">{{ o.champs.length }}</td>
                      <td>
                        @if (o.intervenants.length > 0) { {{ nomsAgents(o) }} }
                        @else if (o.typeOperation === 'SAISIE') { <span class="faint">Citoyen</span> }
                        @else { <span class="badge badge-warning">Aucun agent</span> }
                      </td>
                      <td>{{ o.delaiJours === null ? '—' : o.delaiJours + ' j' }}</td>
                      <td class="right"><a class="btn btn-secondary btn-sm" (click)="$event.stopPropagation()"
                          [routerLink]="['/admin/procedures', code, 'versions', c.numero, 'editeur']"
                          [queryParams]="{ operation: o.code }" [attr.aria-label]="'Agents et champs de ' + o.libelle">{{ procedure()?.configurable ? 'Agents et champs' : 'Voir' }}</a></td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <div class="empty">Aucune opération pour le moment. Ajoutez la première pour pouvoir publier la procédure.</div>
          }
        </section>
      }

      @if (procedure(); as p) { <app-modele-acte [code]="code" [organisationId]="p.organisationId ?? null" [modifiable]="!!p.configurable || !!p.administrable" /> }

      <h2 style="margin-bottom:10px">Versions</h2>
      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>Version</th>
                  <th>État</th>
                  <th>Publiée le</th>
                  <th>Archivée le</th>
                  <th>Opérations</th>
                  <th>Dossiers</th>
                  <th class="right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (v of versions(); track v.id) {
                  <tr>
                    <td><strong>Version {{ v.versionNumero }}</strong></td>
                    <td><span class="badge" [class]="badgeStatut(v.statut)">{{ labelStatut(v.statut) }}</span></td>
                    <td>{{ v.datePublication ? (v.datePublication | date:'dd/MM/yyyy') : '—' }}</td>
                    <td>{{ v.statut === 'REMPLACEE' && v.dateFinValidite ? (v.dateFinValidite | date:'dd/MM/yyyy') : '—' }}</td>
                    <td class="mono">{{ v.nombreOperations }}</td>
                    <td>{{ v.utilisee ? 'Oui' : 'Aucun' }}</td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        <a class="btn btn-secondary btn-sm"
                           [routerLink]="['/admin/procedures', code, 'versions', v.versionNumero, 'editeur']">
                          {{ v.statut === 'BROUILLON' && procedure()?.configurable ? 'Configurer' : 'Voir' }}
                        </a>
                        @if (procedure()?.configurable) {
                          @if (v.statut === 'BROUILLON') {
                            <button class="btn btn-primary btn-sm" type="button" [disabled]="enCours() !== null" (click)="publier(v)">Publier</button>
                          } @else if (v.statut === 'EN_VIGUEUR') {
                            <button class="btn btn-danger btn-sm" type="button" [disabled]="enCours() !== null" (click)="depublier(v)">Dépublier</button>
                          } @else if (v.versionNumero === republiable()) {
                            <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() !== null" (click)="republier(v)">Republier</button>
                          }
                        }
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="7">
                    <div class="empty">Aucune version.</div>
                  </td></tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .operation { cursor: pointer; }
  `]
})
export class VersionsAdminComponent implements OnInit {
  private admin = inject(AdminProcedureVersionService);
  private editeur = inject(AdminEditeurService);
  private procedures = inject(AdminProcedureService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  code = '';
  versions = signal<ProcedureVersionAdminVue[]>([]);
  procedure = signal<ProcedureDto | null>(null);
  /** Contenu de la version utile : le brouillon, sinon celle en vigueur, sinon la dernière. */
  contenu = signal<ContenuVersion | null>(null);
  sansAgent = computed(() => (this.contenu()?.operations ?? [])
    .filter(o => o.typeOperation !== 'SAISIE' && o.intervenants.length === 0).length);
  brouillon = computed(() => this.versions().find(v => v.statut === 'BROUILLON') ?? null);
  /** Après une dépublication, seule la dernière version archivée peut être remise en vigueur. */
  republiable = computed(() => this.versions().some(v => v.statut === 'EN_VIGUEUR') ? null
    : Math.max(-1, ...this.versions().filter(v => v.statut === 'REMPLACEE').map(v => v.versionNumero)));
  erreur = signal('');
  erreurAction = signal('');
  message = signal('');
  enCours = signal<number | null>(null);

  ngOnInit(): void {
    this.code = this.route.snapshot.paramMap.get('code') ?? '';
    this.charger();
  }

  charger(): void {
    this.procedures.consulter(this.code).subscribe({ next: p => this.procedure.set(p), error: () => {} });
    this.admin.lister(this.code).subscribe({
      next: data => { 
        this.versions.set([...(data ?? [])].reverse());
        this.erreur.set('');
        const utile = this.brouillon() ?? this.versions().find(v => v.statut === 'EN_VIGUEUR') ?? this.versions()[0];
        if (utile) {
          this.editeur.contenu(this.code, utile.versionNumero).subscribe({
            next: c => this.contenu.set(c),
            error: e => this.erreurAction.set(messageErreur(e, 'Les opérations n\'ont pas pu être chargées.'))
          });
        }
      },
      error: e => this.erreur.set(messageErreur(e, 'La liste des versions n\'a pas pu être chargée.'))
    });
  }

  nomsAgents(o: OperationContenu): string {
    return o.intervenants.map(i => i.utilisateurNom).join(', ');
  }

  labelStatut(statut: string): string {
    switch (statut) {
      case 'BROUILLON':  return 'Brouillon';
      case 'EN_VIGUEUR': return 'En vigueur';
      case 'REMPLACEE':  return 'Archivée';
      default:           return statut;
    }
  }

  badgeStatut(statut: string): string {
    switch (statut) {
      case 'EN_VIGUEUR': return 'badge badge-success';
      case 'BROUILLON':  return 'badge badge-info';
      case 'REMPLACEE':  return 'badge badge-neutral';
      default:           return 'badge badge-neutral';
    }
  }

  voir(numero: number, operation: string): void {
    void this.router.navigate(['/admin/procedures', this.code, 'versions', numero, 'editeur'], { queryParams: { operation } });
  }

  modifier(ajouterOperation = false): void {
    this.enCours.set(-1);
    this.erreurAction.set('');
    this.admin.ouvrirBrouillon(this.code).subscribe({
      next: v => this.router.navigate(['/admin/procedures', this.code, 'versions', v.versionNumero, 'editeur'],
        ajouterOperation ? { queryParams: { ajouter: 'operation' } } : {}),
      error: e => { this.erreurAction.set(messageErreur(e, 'La nouvelle version n\'a pas pu être ouverte.')); this.enCours.set(null); }
    });
  }

  publier(v: ProcedureVersionAdminVue): void {
    const ancienne = this.versions().find(x => x.statut === 'EN_VIGUEUR');
    this.executer(v, this.admin.publier(this.code, v.versionNumero), `La version ${v.versionNumero} est publiée.`
      + (ancienne ? ` La version ${ancienne.versionNumero} est archivée.` : ''));
  }

  depublier(v: ProcedureVersionAdminVue): void {
    this.executer(v, this.admin.desactiver(this.code, v.versionNumero),
      'La procédure est dépubliée : les citoyens ne la voient plus.');
  }

  republier(v: ProcedureVersionAdminVue): void {
    this.executer(v, this.admin.activer(this.code, v.versionNumero), `La version ${v.versionNumero} est de nouveau en vigueur.`);
  }

  private executer(v: ProcedureVersionAdminVue, appel: Observable<unknown>, succes: string): void {
    this.enCours.set(v.versionNumero);
    this.erreurAction.set('');
    this.message.set('');
    appel.subscribe({
      next: () => { this.charger(); this.message.set(succes); this.enCours.set(null); },
      error: e => { this.erreurAction.set(messageErreur(e, 'Le changement n\'a pas pu être enregistré.')); this.enCours.set(null); }
    });
  }
}
