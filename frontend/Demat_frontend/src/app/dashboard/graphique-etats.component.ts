import { Component, computed, input } from '@angular/core';
import { Compteurs, repartir } from '../core/models/tableau-de-bord.model';

/** Répartition des dossiers par état. `mince` : une simple barre, pour une ligne de tableau. */
@Component({
  selector: 'app-graphique-etats',
  template: `
    @if (mince()) {
      @if (total()) {
        <div class="barre fine" role="img" [attr.aria-label]="resume()" [title]="resume()">
          @for (p of presentes(); track p.cle) { <i [class]="p.cle" [style.flex-grow]="p.nombre"></i> }
        </div>
      } @else { <span class="faint">Aucun dossier</span> }
    } @else {
      <div class="card section">
        <div class="card-head"><h2>Dossiers par état</h2><span class="faint">Depuis le début</span></div>
        <div class="corps">
          <div class="total"><strong>{{ total() }}</strong> {{ total() > 1 ? 'dossiers' : 'dossier' }}</div>
          <div class="barre" role="img" [attr.aria-label]="resume()">
            @for (p of presentes(); track p.cle) { <i [class]="p.cle" [style.flex-grow]="p.nombre" [title]="p.libelle + ' : ' + p.nombre + ' (' + p.pourcent + ' %)'"></i> }
            @empty { <i class="vide"></i> }
          </div>
          <ul>
            @for (p of parts(); track p.cle) {
              <li><span class="puce" [class]="'puce ' + p.cle"></span><span>{{ p.libelle }}</span><strong class="mono">{{ p.nombre }}</strong><span class="faint mono">{{ p.pourcent }} %</span></li>
            }
          </ul>
        </div>
      </div>
    }
  `,
  styles: `
    .corps { padding: 18px 22px; }
    .total { color: var(--muted); margin-bottom: 14px; }
    .total strong { font-size: 1.5rem; color: var(--ink); margin-right: 4px; }
    .barre { display: flex; gap: 2px; height: 28px; }
    .barre i { flex: 0 1 0; min-width: 6px; border-radius: 4px; }
    .barre i:hover { opacity: 0.85; }
    .barre.fine { height: 8px; min-width: 120px; }
    .vide { flex-grow: 1 !important; background: var(--line); }
    .ok { background: #1b7a4b; } .cours { background: #2a78d6; } .retard { background: #f28c1e; } .refus { background: #b3261e; }
    ul { list-style: none; margin: 18px 0 0; padding: 0; }
    li { display: grid; grid-template-columns: 12px minmax(0, 1fr) auto 48px; gap: 10px; align-items: center; padding: 8px 0; border-top: 1px solid var(--line); }
    li:first-child { border-top: 0; }
    li .faint { text-align: right; }
    .puce { width: 12px; height: 12px; border-radius: 3px; }
  `
})
export class GraphiqueEtatsComponent {
  dossiers = input.required<Compteurs>();
  mince = input(false);

  parts = computed(() => repartir(this.dossiers()));
  presentes = computed(() => this.parts().filter(p => p.nombre > 0));
  total = computed(() => this.parts().reduce((s, p) => s + p.nombre, 0));
  resume = computed(() => this.presentes().map(p => `${p.libelle} : ${p.nombre}`).join(', ') || 'Aucun dossier');
}
