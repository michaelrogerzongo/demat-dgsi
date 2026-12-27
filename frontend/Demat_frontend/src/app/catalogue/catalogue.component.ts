import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CatalogueService } from '../core/services/catalogue.service';
import { ProcedureDto } from '../core/models/catalogue.model';

@Component({
  selector: 'app-catalogue',
  imports: [RouterLink],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Démarches</h1>
          <p>Choisissez la démarche que vous souhaitez effectuer.</p>
        </div>
        <div class="field" style="min-width:260px">
          <label for="q" class="sr" style="position:absolute;left:-9999px">Rechercher une démarche</label>
          <input id="q" class="input" type="search" placeholder="Rechercher une démarche"
                 [value]="recherche()" (input)="recherche.set($any($event.target).value)" />
        </div>
      </div>

      @if (chargement()) {
        <div class="card empty">Chargement des démarches…</div>
      } @else if (erreur()) {
        <div class="card empty">
          <h3>Les démarches n'ont pas pu être chargées</h3>
          <p>Le serveur ne répond pas. Réessayez dans un instant.</p>
          <button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button>
        </div>
      } @else {
        <div class="tiles">
          @for (p of filtrees(); track p.id) {
            <article class="card tile">
              <h2>{{ p.libelle }}</h2>
              <p>{{ p.description }}</p>
              <div class="tile-foot">
                <a [routerLink]="['/catalogue', p.code]">Pièces et étapes</a>
                <a class="btn btn-primary btn-sm" routerLink="/dossiers/nouveau" [queryParams]="{ procedure: p.code }">Commencer</a>
              </div>
            </article>
          }
        </div>
        @if (!filtrees().length) {
          <div class="card empty">
            <h3>Aucune démarche trouvée</h3>
            <p>{{ recherche() ? 'Essayez un autre mot-clé.' : 'Aucune démarche n\\'est publiée pour le moment.' }}</p>
          </div>
        }
      }
    </div>
  `
})
export class CatalogueComponent implements OnInit {
  private catalogue = inject(CatalogueService);

  procedures = signal<ProcedureDto[]>([]);
  recherche = signal('');
  chargement = signal(true);
  erreur = signal(false);

  filtrees = computed(() => {
    const q = this.recherche().trim().toLowerCase();
    return this.procedures().filter(p =>
      p.active && (!q || `${p.libelle} ${p.code} ${p.description ?? ''}`.toLowerCase().includes(q)));
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(false);
    this.catalogue.getProcedures().subscribe({
      next: data => { this.procedures.set(data ?? []); this.chargement.set(false); },
      error: () => { this.erreur.set(true); this.chargement.set(false); }
    });
  }
}
