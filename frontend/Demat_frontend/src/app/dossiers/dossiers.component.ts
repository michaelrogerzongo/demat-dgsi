import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { DossierService } from '../core/services/dossier.service';
import { DossierDto } from '../core/models/dossier.model';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossiersListeComponent } from '../shared/dossiers-liste.component';
import { filtrer, paginer, statutsPresents } from './filtre-dossiers';

@Component({
  selector: 'app-dossiers',
  imports: [RouterLink, DossiersListeComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div><h1>Mes dossiers</h1><p>Suivez l'avancement de vos demandes.</p></div>
        <a class="btn btn-primary" routerLink="/dossiers/nouveau">Nouvelle demande</a>
      </div>
      @if (dossiers().length && !erreur()) {
        <div class="tabs" role="group" aria-label="Filtrer par statut" style="margin-bottom:12px">
          <button type="button" [attr.aria-pressed]="!statut()" (click)="aller('', 1)">Tous <span class="nombre">{{ dossiers().length }}</span></button>
          @for (s of statuts(); track s.code) {
            <button type="button" [attr.aria-pressed]="statut() === s.code" (click)="aller(s.code, 1)">{{ s.libelle }} <span class="nombre">{{ s.nombre }}</span></button>
          }
        </div>
      }
      <div class="card">
        @if (erreur()) {
          <div class="empty">
            <h3>Vos dossiers ne peuvent pas être affichés</h3>
            <p>Une erreur est survenue côté serveur. Réessayez dans un instant.</p>
            <button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button>
          </div>
        } @else if (chargement()) {
          <div class="empty">Chargement de vos dossiers…</div>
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
  page = computed(() => paginer(filtrer(this.dossiers(), this.statut()), Number(this.params()?.get('page') ?? 1)));

  aller(statut: string, page: number): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { statut: statut || null, page: page > 1 ? page : null } });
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
