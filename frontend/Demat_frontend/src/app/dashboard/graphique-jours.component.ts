import { Component, computed, input, signal } from '@angular/core';
import { Jour, hautDeLAxe } from '../core/models/tableau-de-bord.model';

/** Colonnes, une par jour. Souris ou flèches du clavier pour lire un jour ; les chiffres sont aussi en tableau. */
@Component({
  selector: 'app-graphique-jours',
  template: `
    <div class="card section">
      <div class="card-head"><h2>{{ titre() }}</h2><span class="faint">30 derniers jours</span></div>
      <div class="corps">
        <div class="total"><strong>{{ total() }}</strong> {{ total() > 1 ? pluriel() : singulier() }}</div>
        <div class="zone" tabindex="0" role="img" [attr.aria-label]="resume()"
             (mouseleave)="actif.set(null)" (blur)="actif.set(null)" (focus)="actif.set(jours().length - 1)"
             (keydown.arrowleft)="bouger(-1, $event)" (keydown.arrowright)="bouger(1, $event)">
          @for (g of [haut(), haut() / 2, 0]; track g) { <div class="grille" [style.bottom.%]="g * 100 / haut()"><span>{{ g }}</span></div> }
          <div class="colonnes">
            @for (j of jours(); track j.date; let i = $index) {
              <div class="case" [class.vise]="actif() === i" (mouseenter)="actif.set(i)"><i [style.height.%]="j.nombre * 100 / haut()"></i></div>
            }
          </div>
          @if (vise(); as v) {
            <div class="bulle" [style.left.%]="v.gauche"><strong>{{ v.nombre }}</strong> {{ v.nombre > 1 ? pluriel() : singulier() }}<br>{{ v.date }}</div>
          }
        </div>
        <div class="dates faint">
          @for (j of reperes(); track j) { <span>{{ court(j) }}</span> }
        </div>
        <details>
          <summary>Voir les chiffres</summary>
          @if (total()) {
            <table class="table"><thead><tr><th>Jour</th><th class="right">Nombre</th></tr></thead><tbody>
              @for (j of nonVides(); track j.date) { <tr><td>{{ long(j.date) }}</td><td class="right mono">{{ j.nombre }}</td></tr> }
            </tbody></table>
          } @else { <p class="muted">Aucun sur cette période.</p> }
        </details>
      </div>
    </div>
  `,
  styles: `
    .corps { padding: 18px 22px; }
    .total { color: var(--muted); margin-bottom: 18px; }
    .total strong { font-size: 1.5rem; color: var(--ink); margin-right: 4px; }
    .zone { position: relative; height: 150px; margin-left: 30px; }
    .grille { position: absolute; left: 0; right: 0; height: 1px; background: var(--line); }
    .grille span { position: absolute; right: 100%; margin-right: 8px; transform: translateY(-50%); font-size: 0.75rem; color: var(--faint); font-variant-numeric: tabular-nums; }
    .colonnes { position: absolute; inset: 0; display: flex; }
    .case { flex: 1; display: flex; align-items: flex-end; justify-content: center; padding: 0 1px; }
    .case i { width: 100%; max-width: 24px; background: var(--primary); border-radius: 4px 4px 0 0; }
    .case.vise { background: var(--primary-soft); }
    .bulle { position: absolute; bottom: calc(100% + 4px); transform: translateX(-50%); background: var(--surface); border: 1px solid var(--line-strong); border-radius: var(--r-sm); padding: 6px 10px; font-size: 0.8rem; line-height: 1.4; color: var(--muted); white-space: nowrap; pointer-events: none; z-index: 2; }
    .bulle strong { color: var(--ink); }
    .dates { display: flex; justify-content: space-between; margin: 8px 0 0 30px; }
    details { margin-top: 14px; font-size: 0.88rem; }
    summary { cursor: pointer; color: var(--primary); }
    details .table { margin-top: 10px; }
  `
})
export class GraphiqueJoursComponent {
  titre = input.required<string>();
  jours = input.required<Jour[]>();
  singulier = input.required<string>();
  pluriel = input.required<string>();

  actif = signal<number | null>(null);
  total = computed(() => this.jours().reduce((s, j) => s + j.nombre, 0));
  haut = computed(() => hautDeLAxe(Math.max(0, ...this.jours().map(j => j.nombre))));
  nonVides = computed(() => this.jours().filter(j => j.nombre > 0).reverse());
  reperes = computed(() => {
    const j = this.jours();
    return j.length ? [j[0].date, j[Math.floor(j.length / 2)].date, j[j.length - 1].date] : [];
  });
  resume = computed(() => `${this.titre()}, 30 derniers jours : ${this.total()} ${this.total() > 1 ? this.pluriel() : this.singulier()}. Flèches gauche et droite pour lire chaque jour.`);
  vise = computed(() => {
    const i = this.actif();
    const j = i === null ? undefined : this.jours()[i];
    // La bulle reste dans la carte, même sur les premiers et derniers jours
    return j ? { nombre: j.nombre, date: this.long(j.date), gauche: Math.min(88, Math.max(8, (i! + 0.5) * 100 / this.jours().length)) } : null;
  });

  bouger(pas: number, e: Event): void {
    e.preventDefault();
    const fin = this.jours().length - 1;
    this.actif.set(Math.min(fin, Math.max(0, (this.actif() ?? fin) + pas)));
  }

  court(date: string): string { return this.format(date, { day: 'numeric', month: 'short' }); }
  long(date: string): string { return this.format(date, { weekday: 'long', day: 'numeric', month: 'long' }); }

  private format(date: string, options: Intl.DateTimeFormatOptions): string {
    return new Date(date + 'T00:00:00Z').toLocaleDateString('fr-FR', { ...options, timeZone: 'UTC' });
  }
}
