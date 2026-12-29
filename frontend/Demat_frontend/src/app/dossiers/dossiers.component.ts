import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { DossierService } from '../core/services/dossier.service';
import { DossierDto } from '../core/models/dossier.model';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossiersListeComponent } from '../shared/dossiers-liste.component';
import { chercher, filtrer, paginer, statutsPresents } from './filtre-dossiers';

@Component({
  selector: 'app-dossiers',
  imports: [RouterLink, DossiersListeComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Mes dossiers</h1><p>Suivez l'avancement de vos demandes.</p></div>
        <a class="btn btn-primary" routerLink="/dossiers/nouveau"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Nouvelle demande</a>
      </div>
      <div class="card cadre">
        @if (dossiers().length && !erreur()) {
        <div class="outils">
        <div class="tabs" role="group" aria-label="Filtrer par statut">
          <button type="button" [attr.aria-pressed]="!statut()" (click)="aller('', 1)">Tous <span class="nombre">{{ dossiers().length }}</span></button>
          @for (s of statuts(); track s.code) {
            <button type="button" [attr.aria-pressed]="statut() === s.code" (click)="aller(s.code, 1)">{{ s.libelle }} <span class="nombre">{{ s.nombre }}</span></button>
          }
        </div>
        <label class="recherche">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" /></svg>
          <input #mots class="input" type="search" placeholder="Démarche ou numéro" aria-label="Rechercher un dossier" [value]="recherche()" (input)="rechercher(mots.value)" />
        </label>
        </div>
        }
        @if (erreur()) {
          <div class="empty">
            <h3>Vos dossiers ne peuvent pas être affichés</h3>
            <p>Une erreur est survenue côté serveur. Réessayez dans un instant.</p>
            <button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button>
          </div>
        } @else if (chargement()) {
          <div class="empty">Chargement de vos dossiers…</div>
        } @else if (dossiers().length && !page().total) {
          <div class="empty" role="status">
            <h3>Aucun dossier trouvé</h3>
            <p>Aucun dossier ne correspond à « {{ recherche() }} »{{ statut() ? ' avec ce statut' : '' }}.</p>
            <button class="btn btn-secondary" type="button" (click)="toutAfficher()">Afficher tous mes dossiers</button>
          </div>
        } @else if (dossiers().length) {
          <app-dossiers-liste [dossiers]="page().lignes" [libelles]="libelles()" />
          @if (page().pages > 1) {
            <nav class="row-wrap card-pad" aria-label="Pages" style="justify-content:space-between;align-items:center;border-top:1px solid var(--line)">
              <span class="muted" role="status">{{ page().de }} à {{ page().a }} sur {{ page().total }} dossiers</span>
              <div class="row" style="align-items:center">
                <button class="btn btn-secondary btn-sm" type="button" [disabled]="page().numero === 1" (click)="aller(statut(), page().numero - 1)">Précédent</button>
                <span>Page {{ page().numero }} sur {{ page().pages }}</span>
                <button class="btn btn-secondary btn-sm" type="button" [disabled]="page().numero === page().pages" (click)="aller(statut(), page().numero + 1)">Suivant</button>
              </div>
            </nav>
          }
        } @else {
          <div class="empty">
            <h3>Aucun dossier pour le moment</h3>
            <p>Choisissez une démarche pour déposer votre première demande.</p>
            <a class="btn btn-primary" routerLink="/catalogue">Voir les démarches</a>
          </div>
        }
      </div>
    </div>
  `,
  styles: `
    .cadre { border-top: 4px solid var(--primary); box-shadow: 0 1px 2px rgba(0,38,0,.05), 0 10px 28px rgba(0,38,0,.07); }
    .outils { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px 20px; padding: 12px 18px; background: var(--primary-soft); border-bottom: 1px solid var(--line); border-radius: 6px 6px 0 0; }
    .recherche { position: relative; flex: 0 1 260px; }
    .recherche svg { position: absolute; left: 11px; top: 50%; margin-top: -8px; color: var(--muted); pointer-events: none; }
    .recherche .input { padding-left: 35px; }
    @media (max-width: 720px) {
      .outils { padding: 12px; }
      .recherche { flex-basis: 100%; }
    }
  `
})
export class DossiersComponent implements OnInit {
  private service = inject(DossierService);
  private auth = inject(AuthService);

  private catalogue = inject(CatalogueService);

  libelles = signal<Record<string, string>>({});
  dossiers = signal<DossierDto[]>([]);
  chargement = signal(true);
  erreur = signal(false);

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  /** Filtre et page sont dans l'adresse : le bouton Retour ramène au même endroit de la liste. */
  private params = toSignal(this.route.queryParamMap);
  statuts = computed(() => statutsPresents(this.dossiers()));
  /** Un statut inconnu ou sans dossier équivaut à « Tous ». */
  statut = computed(() => {
    const s = this.params()?.get('statut') ?? '';
    return this.statuts().some(x => x.code === s) ? s : '';
  });
  recherche = signal(this.route.snapshot.queryParamMap.get('q') ?? '');
  page = computed(() => paginer(filtrer(chercher(this.dossiers(), this.recherche(), this.libelles()), this.statut()), Number(this.params()?.get('page') ?? 1)));

  aller(statut: string, page: number): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { statut: statut || null, page: page > 1 ? page : null }, queryParamsHandling: 'merge' });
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

  ngOnInit(): void {
    this.catalogue.getProcedures().subscribe({
      next: l => this.libelles.set(Object.fromEntries((l ?? []).map(p => [p.code, p.libelle]))),
      error: () => {}
    });
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(false);
    this.service.lister({ usagerId: this.auth.user()?.id }).subscribe({
      next: data => {
        if (data === null) { this.erreur.set(true); }
        else { this.dossiers.set(data); }
        this.chargement.set(false);
      },
      error: () => { this.erreur.set(true); this.chargement.set(false); }
    });
  }
}
