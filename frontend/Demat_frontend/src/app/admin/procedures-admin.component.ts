import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { ProfilService } from '../core/services/profil.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { listeDansAdresse, paginer } from '../shared/pagination';
import { correspond } from '../shared/filtre-listes.component';
import { PaginationComponent } from '../shared/pagination.component';

type Statut = 'BROUILLON' | 'PUBLIEE' | 'ARCHIVEE';
const ONGLETS: { statut: Statut; libelle: string; etat: string; badge: string }[] = [
  { statut: 'BROUILLON', libelle: 'Brouillons', etat: 'Brouillon', badge: 'badge badge-info' },
  { statut: 'PUBLIEE', libelle: 'Publiées', etat: 'Publiée', badge: 'badge badge-success' },
  { statut: 'ARCHIVEE', libelle: 'Archivées', etat: 'Archivée', badge: 'badge badge-neutral' }
];

/** Administrateur d'organisation : ses procédures par statut. Manager : celles qu'il configure. */
@Component({
  selector: 'app-procedures-admin',
  imports: [RouterLink, PaginationComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Procédures</h1>
          <p>{{ profil.adminOrganisation() ? 'Créez les procédures de votre organisation et confiez-les à un manager.' : 'Configurez les opérations, affectez les agents et publiez.' }}</p>
        </div>
        @if (profil.adminOrganisation()) { <a class="btn btn-primary" routerLink="/admin/procedures/nouvelle"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Nouvelle procédure</a> }
      </div>

      @if (erreurAction()) { <div class="alert alert-error section" role="alert">{{ erreurAction() }}</div> }

      <div class="card cadre">
        @if (procedures().length) {
          <div class="outils">
            <div class="tabs" role="group" aria-label="Filtrer par statut">
              <button type="button" [attr.aria-pressed]="!onglet()" (click)="liste.aller(1, { statut: '' })">Toutes <span class="nombre">{{ procedures().length }}</span></button>
              @for (o of onglets; track o.statut) {
                <button type="button" [attr.aria-pressed]="onglet() === o.statut" (click)="liste.aller(1, { statut: o.statut })">{{ o.libelle }} <span class="nombre">{{ compter(o.statut) }}</span></button>
              }
            </div>
            <label class="champ-recherche">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" /></svg>
              <input #mots class="input" type="search" placeholder="Nom, code ou manager" aria-label="Rechercher une procédure" [value]="recherche()" (input)="rechercher(mots.value)" />
            </label>
          </div>
        }
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else if (chargement()) {
          <div class="empty">Chargement des procédures…</div>
        } @else if (!procedures().length) {
          <div class="empty">
            <h3>Aucune procédure pour le moment</h3>
            <p>{{ profil.adminOrganisation() ? 'Créez la première, puis confiez-la à un manager.' : 'Les procédures qui vous sont confiées apparaîtront ici.' }}</p>
          </div>
        } @else if (!page().total) {
          <div class="empty" role="status">
            <h3>Aucune procédure trouvée</h3>
            <p>{{ recherche().trim() ? 'Aucune procédure ne correspond à « ' + recherche().trim() + ' »' + (onglet() ? ' avec ce statut.' : '.') : 'Aucune procédure avec ce statut.' }}</p>
            <button class="btn btn-secondary" type="button" (click)="toutAfficher()">Afficher toutes les procédures</button>
          </div>
        } @else {
          <ul class="procedures">
            @for (p of page().lignes; track p.id) {
              <li [class.attente]="!p.responsableNom">
                <span class="icone" [class]="p.statut" aria-hidden="true"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h5" /></svg></span>
                <div class="objet">
                  <h3><a [routerLink]="['/admin/procedures', p.code, 'versions']">{{ p.libelle }}</a></h3>
                  <div class="faint"><span class="mono">{{ p.code }}</span> · {{ p.organisationNom ?? 'Aucune organisation' }}</div>
                  <div class="faint">@if (p.responsableNom) { Manager : {{ p.responsableNom }} } @else { <span class="manque">Manager à nommer</span> }</div>
                </div>
                <div class="etats">
                  @if (etat(p); as e) { <span [class]="e.badge">{{ e.etat }}</span> }
                  @if (!p.active) { <span class="badge badge-warning">Retirée du catalogue</span> }
                </div>
                <div class="gestes">
                  @if (p.administrable) {
                    @if (!p.active) { <button class="btn btn-secondary btn-sm" type="button" [attr.aria-label]="'Remettre au catalogue : ' + p.libelle" (click)="remettre(p)">Remettre au catalogue</button> }
                    <a class="btn btn-secondary btn-sm" [attr.aria-label]="'Modifier : ' + p.libelle" [routerLink]="['/admin/procedures', p.code, 'modifier']">Modifier</a>
                  }
                  <a [class]="p.configurable ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm'" [attr.aria-label]="(p.configurable ? 'Configurer : ' : 'Versions : ') + p.libelle"
                     [routerLink]="['/admin/procedures', p.code, 'versions']">{{ p.configurable ? 'Configurer' : 'Versions' }}</a>
                </div>
              </li>
            }
          </ul>
          <app-pagination [position]="page()" nom="procédures" (aller)="liste.aller($event)" />
        }
      </div>
    </div>
  `,
  styles: `
    .procedures { list-style: none; margin: 0; padding: 0; }
    .procedures li { display: grid; grid-template-columns: 42px minmax(0, 1fr) auto auto; align-items: center; gap: 10px 16px; padding: 14px 22px 14px 18px; border-left: 4px solid transparent; }
    .procedures li + li { border-top: 1px solid var(--line); }
    .procedures li:hover { background: var(--sunken); }
    .procedures .attente { border-left-color: var(--accent); }
    .icone { display: grid; place-items: center; width: 42px; height: 42px; border-radius: var(--r-md); background: #e9efe9; color: var(--muted); }
    .icone.PUBLIEE { background: var(--primary-soft); color: var(--primary); }
    .icone.BROUILLON { background: var(--info-soft); color: var(--info); }
    .objet { min-width: 0; overflow-wrap: anywhere; }
    h3 a { color: inherit; }
    .manque { color: var(--amber); font-weight: 700; }
    .etats, .gestes { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 8px; }
    .etats { max-width: 190px; }
    @media (max-width: 1100px) {
      .procedures li { grid-template-columns: 42px minmax(0, 1fr) auto; }
      .gestes { grid-column: 2 / -1; justify-content: flex-start; }
    }
    @media (max-width: 720px) {
      .procedures li { grid-template-columns: 42px minmax(0, 1fr); padding: 14px 16px 14px 12px; }
      .etats { grid-column: 2; justify-content: flex-start; max-width: none; }
    }
  `
})
export class ProceduresAdminComponent implements OnInit {
  private admin = inject(AdminProcedureService);
  profil = inject(ProfilService);
  onglets = ONGLETS;
  liste = listeDansAdresse();
  procedures = signal<ProcedureDto[]>([]);
  chargement = signal(true);
  /** Le statut de l'adresse ; sans statut connu, toutes les procédures. */
  onglet = computed<Statut | ''>(() => ONGLETS.find(o => o.statut === this.liste.lire('statut'))?.statut ?? '');
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  recherche = signal(this.route.snapshot.queryParamMap.get('q') ?? '');
  page = computed(() => paginer(this.procedures().filter(p => (!this.onglet() || p.statut === this.onglet())
    && correspond(`${p.libelle} ${p.code} ${p.responsableNom ?? ''} ${p.organisationNom ?? ''}`, this.recherche().trim())), this.liste.page()));
  erreur = signal('');
  erreurAction = signal('');

  ngOnInit(): void {
    this.admin.lister().subscribe({
      next: data => { this.procedures.set(data ?? []); this.chargement.set(false); },
      error: e => { this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.')); this.chargement.set(false); }
    });
  }

  compter(statut: Statut): number {
    return this.procedures().filter(p => p.statut === statut).length;
  }

  etat(p: ProcedureDto) {
    return ONGLETS.find(o => o.statut === p.statut);
  }

  /** La recherche est gardée dans l'adresse, sans ajouter une étape au bouton Retour à chaque lettre. */
  rechercher(mots: string): void {
    this.recherche.set(mots);
    this.router.navigate([], { relativeTo: this.route, queryParams: { q: mots.trim() || null, page: null }, queryParamsHandling: 'merge', replaceUrl: true });
  }

  toutAfficher(): void {
    this.recherche.set('');
    this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
  }

  remettre(p: ProcedureDto): void {
    this.erreurAction.set('');
    this.admin.activer(p.code).subscribe({
      next: maj => this.procedures.update(l => l.map(x => x.code === maj.code ? maj : x)),
      error: e => this.erreurAction.set(messageErreur(e, 'Le changement n\'a pas pu être enregistré.'))
    });
  }
}
