import { Component, computed, input } from '@angular/core';

const TRACES = {
  personne: 'M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z',
  saisie: 'M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z',
  pieces: 'M21 11.5l-8.8 8.8a5.5 5.5 0 0 1-7.8-7.8l8.9-8.8a3.7 3.7 0 0 1 5.2 5.2l-8.9 8.8a1.8 1.8 0 0 1-2.6-2.6l8.2-8.1',
  liste: 'M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01',
  acte: 'M12 15a6 6 0 1 0 0-12 6 6 0 0 0 0 12zM8.5 14l-1.5 7 5-3 5 3-1.5-7',
  horloge: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2',
  message: 'M21 15a2 2 0 0 1-2 2H8l-5 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z',
  decision: 'M9 11l3 3 8-8M20 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h9',
  coche: 'M5 12.5l4.5 4.5L19 7.5'
};

/** Titre d'un bloc précédé de son icône. `fini` la remplace par une coche. */
@Component({
  selector: 'h2[appTitre]',
  template: `
    <span class="repere"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path [attr.d]="trace()" /></svg></span>
    <span><ng-content /></span>
  `,
  host: { '[class.fini]': 'fini()' },
  styles: `
    :host { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; font-size: 1.13rem; }
    .repere { display: grid; place-items: center; flex: none; width: 30px; height: 30px; border-radius: 8px; background: var(--primary-soft); color: var(--primary); transition: background-color 150ms ease, color 150ms ease; }
    :host(.fini) .repere { background: var(--primary); color: #fff; }
  `
})
export class TitreBlocComponent {
  appTitre = input.required<keyof typeof TRACES>();
  fini = input(false);
  protected trace = computed(() => TRACES[this.fini() ? 'coche' : this.appTitre()]);
}
