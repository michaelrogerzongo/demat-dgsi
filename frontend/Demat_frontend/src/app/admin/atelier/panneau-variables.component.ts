import { Component, computed, input, output, signal } from '@angular/core';
import { AnalyseModele, GroupeVariables, VariableModele } from '../../core/services/admin-modele-document.service';
import { balise, filtrerGroupes } from './collabora';

/** Les variables à placer dans le modèle (clic ou glisser-déposer), et celles qu'il contient déjà. */
@Component({
  selector: 'app-panneau-variables',
  styles: [`
    :host { display: block; }
    h2 { font-size: 1rem; }
    h3 { font-size: .87rem; font-weight: 650; color: var(--muted); text-transform: uppercase; letter-spacing: .04em; margin: 18px 0 8px; }
    .aide { font-size: .87rem; color: var(--muted); margin: 6px 0 12px; }
    ul { list-style: none; margin: 0; padding: 0; }
    li + li { margin-top: 8px; }
    .variable { display: block; width: 100%; text-align: left; font: inherit; cursor: grab; padding: 10px 12px;
                background: var(--surface); border: 1px solid var(--line); border-radius: var(--r-sm);
                transition: border-color 120ms ease, background-color 120ms ease; }
    .variable:hover:not(:disabled) { border-color: var(--primary); background: var(--primary-soft); }
    .variable:focus-visible { outline: 2px solid var(--primary); outline-offset: 2px; }
    .variable:disabled { cursor: not-allowed; opacity: .55; }
    .variable strong { display: block; font-size: .88rem; font-weight: 600; color: var(--ink); }
    .variable code { display: block; margin-top: 3px; font-size: .87rem; color: var(--primary); }
    .analyse { border-top: 1px solid var(--line); margin-top: 22px; padding-top: 18px; }
    .analyse li { font-size: .87rem; display: flex; gap: 8px; align-items: baseline; flex-wrap: wrap; }
    .analyse code { font-size: .87rem; }
    .inconnue code, .inconnue span { color: var(--danger); }
  `],
  template: `
    <section aria-labelledby="titre-variables">
      <h2 id="titre-variables">Variables</h2>
      @if (sansVariables()) {
        <div class="alert alert-info" role="status" style="margin-top:8px">{{ sansVariables() }}</div>
      } @else {
      <p class="aide">
        @if (actif()) {
          Placez le curseur dans le document, puis cliquez sur une variable ou faites-la glisser sur le document.
        } @else {
          {{ raisonInactif() }}
        }
      </p>
      <input class="input" type="search" placeholder="Rechercher une variable" aria-label="Rechercher une variable"
             [value]="filtre()" (input)="filtre.set($any($event.target).value)" />

      @for (g of groupesVisibles(); track g.categorie) {
        <h3>{{ g.categorie }}</h3>
        <ul>
          @for (v of g.variables; track v.code) {
            <li>
              <button type="button" class="variable" [disabled]="!actif()" [draggable]="actif()"
                      [attr.data-code]="v.code" [title]="'Insérer ' + balise(v.code)"
                      (click)="inserer.emit(balise(v.code))"
                      (dragstart)="commencer($event, v)" (dragend)="glisser.emit(false)">
                <strong>{{ v.libelle }}</strong>
                <code>{{ balise(v.code) }}</code>
              </button>
            </li>
          }
        </ul>
      } @empty {
        <p class="aide">Aucune variable ne correspond à « {{ filtre() }} ».</p>
      }
      }
    </section>

    <section class="analyse" aria-labelledby="titre-analyse">
      <h2 id="titre-analyse">Dans ce modèle</h2>
      @if (analyse(); as a) {
        @if (!a.connues.length && !a.inconnues.length) {
          <p class="aide">Aucune variable pour l'instant. La liste se met à jour à chaque enregistrement.</p>
        } @else {
          <ul>
            @for (v of a.connues; track v.code) {
              <li><code>{{ balise(v.code) }}</code> <span class="muted">{{ v.libelle }}</span></li>
            }
            @for (code of a.inconnues; track code) {
              <li class="inconnue"><code>{{ balise(code) }}</code> <span>Inconnue : elle ne sera pas remplie.</span></li>
            }
          </ul>
        }
      } @else {
        <p class="aide">Ouvrez un modèle pour voir ses variables.</p>
      }
    </section>
  `
})
export class PanneauVariablesComponent {
  readonly groupes = input<GroupeVariables[]>([]);
  readonly analyse = input<AnalyseModele | null>(null);
  readonly actif = input(false);
  readonly raisonInactif = input('');
  /** Pourquoi aucune variable n'est proposée (pas de procédure, procédure sans champ…). Vide : la liste s'affiche. */
  readonly sansVariables = input('');

  readonly inserer = output<string>();
  readonly glisser = output<boolean>();

  readonly filtre = signal('');
  readonly groupesVisibles = computed(() => filtrerGroupes(this.groupes(), this.filtre()));
  readonly balise = balise;

  commencer(e: DragEvent, v: VariableModele): void {
    e.dataTransfer?.setData('text/plain', balise(v.code));
    if (e.dataTransfer) e.dataTransfer.effectAllowed = 'copy';
    this.glisser.emit(true);
  }
}
