import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink, ActivatedRoute, Router } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminProcedureVersionService } from '../core/services/admin-procedure-version.service';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { AdminEditeurService } from '../core/services/admin-editeur.service';
import { ModeleActeComponent } from './modele-acte.component';
import { TitreBlocComponent } from '../shared/titre-bloc.component';
import { lisible } from '../shared/disposition';
import { ContenuVersion, OperationContenu } from '../core/models/editeur.model';
import { ProcedureDto, ProcedureVersionAdminVue } from '../core/models/catalogue.model';

@Component({
  selector: 'app-versions-admin',
  imports: [RouterLink, DatePipe, ModeleActeComponent, TitreBlocComponent],
  template: `
    <div class="page">
      <a class="back" routerLink="/admin/procedures">← Procédures</a>

      <header class="card cadre entete">
        <span class="embleme" aria-hidden="true"><svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01" /></svg></span>
        <div class="intitule">
          <h1>{{ procedure()?.libelle ?? code }}</h1>
          <p>{{ code }}@if (procedure()?.organisationNom; as o) { · {{ o }} }@if (procedure()?.responsableNom; as r) { · Manager : {{ r }} }</p>
          @if (versions().length) {
            <div class="etats">
              @if (enVigueur(); as v) { <span class="badge badge-success">Version {{ v.versionNumero }} en vigueur</span> }
              @else { <span class="badge badge-warning">Non publiée</span> }
              @if (brouillon(); as b) { <span class="badge badge-info">Version {{ b.versionNumero }} en préparation</span> }
            </div>
          }
        </div>
        @if (procedure()?.configurable) {
          <button class="btn btn-primary" type="button" [disabled]="enCours() !== null" (click)="modifier()">
            {{ brouillon() ? 'Continuer la version ' + brouillon()!.versionNumero : 'Modifier la procédure' }}
          </button>
        }
      </header>

      @if (message()) { <div class="alert alert-info section" role="status">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error section" role="alert">{{ erreurAction() }}</div> }

      <div class="split">
        <div>
          @if (contenu(); as c) {
            <section class="card card-pad section">
              <div class="tete">
                <h2 appTitre="liste">Opérations de la version {{ c.numero }}</h2>
                @if (procedure()?.configurable) {
                  <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() !== null" (click)="modifier(true)">+ Ajouter une opération</button>
                }
              </div>
              @if (sansAgent() > 0) {
                <p class="alert alert-warning avis">{{ sansAgent() === 1 ? 'Une opération n\\'a' : sansAgent() + ' opérations n\\'ont' }} aucun agent : {{ procedure()?.configurable ? 'cliquez dessus pour en associer un, sinon les dossiers y resteront bloqués.' : 'le manager de la procédure doit en associer un.' }}</p>
              }
              @if (c.operations.length > 0) {
                <ol class="parcours">
                  @for (o of c.operations; track o.id; let i = $index) {
                    <li [class.bloquee]="o.typeOperation !== 'SAISIE' && !o.intervenants.length" (click)="voir(c.numero, o.code)">
                      <span class="numero mono">{{ i + 1 }}</span>
                      <div class="objet">
                        <h3>{{ lisible(o.libelle) }}</h3>
                        <div class="faint">
                          @if (o.intervenants.length > 0) { {{ nomsAgents(o) }} }
                          @else if (o.typeOperation === 'SAISIE') { Citoyen }
                          @else { <span class="manque">Aucun agent</span> }
                          · {{ o.champs.length }} champ{{ o.champs.length > 1 ? 's' : '' }}@if (o.delaiJours !== null) { · Délai : {{ o.delaiJours }} jour{{ o.delaiJours > 1 ? 's' : '' }} }
                        </div>
                      </div>
                      <a class="btn btn-secondary btn-sm" (click)="$event.stopPropagation()"
                         [routerLink]="['/admin/procedures', code, 'versions', c.numero, 'editeur']"
                         [queryParams]="{ operation: o.code }" [attr.aria-label]="(procedure()?.configurable ? 'Agents et champs : ' : 'Voir : ') + lisible(o.libelle)">{{ procedure()?.configurable ? 'Agents et champs' : 'Voir' }}</a>
                    </li>
                  }
                </ol>
              } @else {
                <div class="empty">Aucune opération pour le moment. Ajoutez la première pour pouvoir publier la procédure.</div>
              }
            </section>
          }

          @if (procedure(); as p) { <app-modele-acte [code]="code" [organisationId]="p.organisationId ?? null" [modifiable]="!!p.configurable || !!p.administrable" /> }
        </div>

        <aside class="card card-pad">
          <h2 appTitre="horloge">Versions</h2>
          @if (erreur()) {
            <div class="alert alert-error" role="alert">{{ erreur() }}</div>
          } @else {
            <ul class="versions">
              @for (v of versions(); track v.id) {
                <li>
                  <div class="nom">
                    <h3>Version {{ v.versionNumero }}</h3>
                    <span [class]="badgeStatut(v.statut)">{{ labelStatut(v.statut) }}</span>
                  </div>
                  @if (v.datePublication) { <div class="faint">Publiée le {{ v.datePublication | date:'dd/MM/yyyy' }}</div> }
                  @if (v.statut === 'REMPLACEE' && v.dateFinValidite) { <div class="faint">Archivée le {{ v.dateFinValidite | date:'dd/MM/yyyy' }}</div> }
                  <div class="faint">{{ v.nombreOperations }} opération{{ v.nombreOperations > 1 ? 's' : '' }} · {{ v.utilisee ? 'Utilisée par des dossiers' : 'Aucun dossier' }}</div>
                  <div class="gestes">
                    @if (procedure()?.configurable && v.statut === 'BROUILLON') {
                      <button class="btn btn-primary btn-sm" type="button" [disabled]="enCours() !== null" [attr.aria-label]="'Publier la version ' + v.versionNumero" (click)="publier(v)">Publier</button>
                    }
                    <a class="btn btn-secondary btn-sm" [attr.aria-label]="(v.statut === 'BROUILLON' && procedure()?.configurable ? 'Configurer' : 'Voir') + ' la version ' + v.versionNumero"
                       [routerLink]="['/admin/procedures', code, 'versions', v.versionNumero, 'editeur']">{{ v.statut === 'BROUILLON' && procedure()?.configurable ? 'Configurer' : 'Voir' }}</a>
                    @if (procedure()?.configurable) {
                      @if (v.statut === 'EN_VIGUEUR') {
                        <button class="btn btn-danger btn-sm" type="button" [disabled]="enCours() !== null" [attr.aria-label]="'Dépublier la version ' + v.versionNumero" (click)="depublier(v)">Dépublier</button>
                      } @else if (v.statut !== 'BROUILLON' && v.versionNumero === republiable()) {
                        <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() !== null" [attr.aria-label]="'Republier la version ' + v.versionNumero" (click)="republier(v)">Republier</button>
                      }
                    }
                  </div>
                </li>
              } @empty {
                <li class="muted">Aucune version.</li>
              }
            </ul>
            <p class="faint regle">Une version est créée à chaque modification. Publier la nouvelle archive l'ancienne ; les dossiers déjà déposés gardent la leur.</p>
          }
        </aside>
      </div>
    </div>
  `,
  styles: `
    .entete { display: flex; align-items: center; gap: 16px; margin-bottom: 20px; padding: 18px 22px; background: var(--primary-soft); }
    .embleme { display: grid; place-items: center; flex: none; width: 52px; height: 52px; border-radius: var(--r-md); background: var(--primary); color: #fff; }
    .intitule { flex: 1; min-width: 0; overflow-wrap: anywhere; }
    .intitule p { margin-top: 4px; color: var(--muted); }
    .etats { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
    .entete .badge-success, .entete .badge-info { background: var(--surface); }

    .tete { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 0 12px; }
    .avis { margin-bottom: 14px; }
    .parcours, .versions { list-style: none; margin: 0; padding: 0; }
    .parcours li { position: relative; display: flex; align-items: center; gap: 14px; padding: 11px 8px; border-radius: var(--r-sm); cursor: pointer; }
    .parcours li:hover { background: var(--sunken); }
    .parcours li:not(:last-child)::after { content: ''; position: absolute; left: 23px; top: calc(50% + 16px); height: calc(100% - 32px); width: 2px; background: var(--line); }
    .numero { display: grid; place-items: center; flex: none; width: 32px; height: 32px; border-radius: 8px; background: var(--primary); color: #fff; font-weight: 700; }
    .bloquee .numero { background: var(--accent); color: var(--ink); }
    .manque { color: var(--amber); font-weight: 700; }
    .objet { flex: 1; min-width: 0; overflow-wrap: anywhere; }

    .split > aside { position: static; }
    .versions li { padding: 14px 0; border-top: 1px solid var(--line); }
    .versions li:first-child { padding-top: 0; border-top: 0; }
    .nom { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 6px 10px; margin-bottom: 4px; }
    .gestes { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
    .regle { padding-top: 14px; border-top: 1px solid var(--line); }

    @media (max-width: 1200px) { .split { grid-template-columns: minmax(0, 1fr); } }
    @media (max-width: 720px) {
      .entete { flex-wrap: wrap; padding: 14px 16px; }
      .embleme { display: none; }
      .intitule { flex-basis: 100%; }
      .entete .btn { width: 100%; }
      .parcours li { padding: 11px 0; }
      .parcours li:not(:last-child)::after { left: 15px; }
      .parcours li { flex-wrap: wrap; }
      .objet { flex-basis: calc(100% - 46px); }
      .parcours .btn { margin-left: 46px; }
      .parcours li:not(:last-child)::after { top: 47px; height: calc(100% - 40px); }
      .tete .btn { margin-bottom: 12px; }
    }
  `
})
export class VersionsAdminComponent implements OnInit {
  private admin = inject(AdminProcedureVersionService);
  private editeur = inject(AdminEditeurService);
  private procedures = inject(AdminProcedureService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  protected lisible = lisible;
  code = '';
  versions = signal<ProcedureVersionAdminVue[]>([]);
  procedure = signal<ProcedureDto | null>(null);
  /** Contenu de la version utile : le brouillon, sinon celle en vigueur, sinon la dernière. */
  contenu = signal<ContenuVersion | null>(null);
  sansAgent = computed(() => (this.contenu()?.operations ?? [])
    .filter(o => o.typeOperation !== 'SAISIE' && o.intervenants.length === 0).length);
  brouillon = computed(() => this.versions().find(v => v.statut === 'BROUILLON') ?? null);
  enVigueur = computed(() => this.versions().find(v => v.statut === 'EN_VIGUEUR') ?? null);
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
