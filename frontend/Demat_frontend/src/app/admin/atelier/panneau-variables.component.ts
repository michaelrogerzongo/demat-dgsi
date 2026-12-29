import { Component, computed, input, output, signal } from '@angular/core';
import { AnalyseModele, GroupeVariables, VariableModele } from '../../core/services/admin-modele-document.service';
import { balise, filtrerGroupes } from './collabora';
import { lisible } from '../../shared/disposition';
import { TitreBlocComponent } from '../../shared/titre-bloc.component';

/** Les variables à placer dans le modèle (clic ou glisser-déposer), et celles qu'il contient déjà. */
@Component({
  selector: 'app-panneau-variables',
  imports: [TitreBlocComponent],
  styles: [`
    :host { display: block; }
    h2 { margin-bottom: 8px; }
    h3 { font-size: .9rem; font-weight: 700; color: var(--primary); margin: 16px 0 6px; }
    .aide { font-size: .87rem; color: var(--muted); margin: 0 0 12px; }
    ul { list-style: none; margin: 0; padding: 0; }
    li + li { margin-top: 6px; }
    .variable { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 0 8px; width: 100%; text-align: left; font: inherit; cursor: grab; padding: 7px 10px;
                background: var(--surface); border: 1px solid var(--line-strong); border-radius: var(--r-sm);
                transition: border-color 120ms ease, background-color 120ms ease; }
    .variable:hover:not(:disabled) { border-color: var(--primary); background: var(--primary-soft); }
    .variable:focus-visible { outline: 2px solid var(--primary); outline-offset: 2px; }
    .variable:disabled { cursor: not-allowed; opacity: .55; }
    .variable strong { font-size: .92rem; font-weight: 650; color: var(--ink); overflow-wrap: anywhere; }
    .variable code { grid-column: 1; font-size: .87rem; color: var(--muted); overflow-wrap: anywhere; }
    .placee { grid-column: 2; grid-row: 1 / span 2; color: var(--primary); }
    .analyse { border-top: 1px solid var(--line); margin-top: 18px; padding-top: 16px; }
    .analyse li { padding: 6px 0; font-size: .9rem; overflow-wrap: anywhere; }
    .analyse li + li { margin: 0; border-top: 1px solid var(--line); }
    .analyse strong { display: block; font-weight: 600; }
    .analyse code { font-size: .87rem; color: var(--muted); }
    .analyse .inconnue code, .inconnue strong { color: var(--danger); }
  `],
  template: `
    <section aria-labelledby="titre-variables">
      <h2 id="titre-variables" appTitre="saisie">Variables à placer</h2>
      @if (sansVariables()) {
        <div class="alert alert-info" role="status">{{ sansVariables() }}</div>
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
        <h3>{{ lisible(g.categorie) }}</h3>
        <ul>
          @for (v of g.variables; track v.code) {
            <li>
              <button type="button" class="variable" [disabled]="!actif()" [draggable]="actif()"
                      [attr.data-code]="v.code" [title]="'Insérer ' + balise(v.code)"
                      (click)="inserer.emit(balise(v.code))"
                      (dragstart)="commencer($event, v)" (dragend)="glisser.emit(false)">
                <strong>{{ lisible(v.libelle) }}</strong>
                <code>{{ balise(v.code) }}</code>
                @if (placees().has(v.code)) { <svg class="placee" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" role="img" aria-label="Déjà dans le modèle"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg> }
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
      <h2 id="titre-analyse" appTitre="pieces">Dans ce modèle</h2>
      @if (analyse(); as a) {
        @if (!a.connues.length && !a.inconnues.length) {
          <p class="aide">Aucune variable pour l'instant. La liste se met à jour à chaque enregistrement.</p>
        } @else {
          <ul>
            @for (v of a.connues; track v.code) {
              <li><strong>{{ lisible(v.libelle) }}</strong><code>{{ balise(v.code) }}</code></li>
            }
            @for (code of a.inconnues; track code) {
              <li class="inconnue"><strong>Inconnue : elle ne sera pas remplie</strong><code>{{ balise(code) }}</code></li>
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
  /** Les codes déjà présents dans le document enregistré. */
  readonly placees = computed(() => new Set((this.analyse()?.connues ?? []).map(v => v.code)));
  readonly balise = balise;
  protected readonly lisible = lisible;

  commencer(e: DragEvent, v: VariableModele): void {
    e.dataTransfer?.setData('text/plain', balise(v.code));
    if (e.dataTransfer) e.dataTransfer.effectAllowed = 'copy';
    this.glisser.emit(true);
  }
}
