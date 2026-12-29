import { Component, computed, input } from '@angular/core';
import { ETAT_TONE } from '../core/etat';

const CERCLE = 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z';
const TRACES: Record<string, string> = {
  BROUILLON: 'M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z',
  SOUMIS: 'M22 2L11 13M22 2l-7 20-4-9-9-4z',
  EN_COURS: CERCLE + 'M12 7v5l3 2',
  EN_ATTENTE_COMPLEMENT: CERCLE + 'M12 7.5v5M12 16h.01',
  ACCEPTE: CERCLE + 'M8 12.5l2.7 2.7L16 9.5',
  REFUSE: CERCLE + 'M15 9l-6 6M9 9l6 6',
  ANNULE: 'M9 14L4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3',
  // Les notifications qui ne suivent pas un changement d'état
  ACTE_DELIVRE: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M12 11v6M9.5 14.5L12 17l2.5-2.5',
  ESCALADE_OPERATION: CERCLE + 'M12 7.5v5M12 16h.01'
};
const TONS: Record<string, string> = { ...ETAT_TONE, ACTE_DELIVRE: 'success', ESCALADE_OPERATION: 'warning' };

/** Carré coloré qui dit l'état d'un dossier d'un coup d'œil. Décoratif : l'état est aussi écrit à côté. */
@Component({
  selector: 'app-etat-icone',
  template: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="trace()" /></svg>`,
  host: { 'aria-hidden': 'true', '[class]': 'ton()' },
  styles: `
    :host { display: grid; place-items: center; flex: none; width: 42px; height: 42px; border-radius: var(--r-md); background: #e9efe9; color: #46564a; }
    :host(.info) { background: var(--info-soft); color: var(--info); }
    :host(.warning) { background: var(--amber-soft); color: var(--amber); }
    :host(.success) { background: var(--success-soft); color: var(--success); }
    :host(.danger) { background: var(--danger-soft); color: var(--danger); }
  `
})
export class EtatIconeComponent {
  etat = input.required<string>();
  protected trace = computed(() => TRACES[this.etat()] ?? TRACES['EN_COURS']);
  protected ton = computed(() => TONS[this.etat()] ?? 'neutral');
}
