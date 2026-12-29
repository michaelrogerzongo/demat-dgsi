import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { CatalogueService } from '../core/services/catalogue.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { DemarcheCarteComponent } from '../shared/demarche-carte.component';

@Component({
  selector: 'app-catalogue',
  imports: [DemarcheCarteComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Démarches</h1>
          <p>Choisissez la démarche que vous souhaitez effectuer.</p>
        </div>
        <div class="field" style="flex:0 1 320px">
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
        <div class="spread" style="margin-bottom:12px">
          <h2>Démarches disponibles</h2>
          <span class="faint" role="status">{{ compte() }}</span>
        </div>
        <div class="tiles tiles-large">
          @for (p of filtrees(); track p.id) { <app-demarche-carte [p]="p" /> }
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

  compte = computed(() => {
    const n = this.filtrees().length;
    return n === 0 ? '' : n === 1 ? '1 démarche' : `${n} démarches`;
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
