import { Component, input } from '@angular/core';

const ICONES = {
  organisation: 'M4 21V8l8-4 8 4v13M2 21h20M9 21v-6h6v6',
  personnes: 'M9 4.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM2.5 20c0-3.5 3-6 6.5-6s6.5 2.5 6.5 6M16 4.5a3.5 3.5 0 0 1 0 7M21.5 20c0-2.5-1.5-4.5-3.5-5.5',
  procedure: 'M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01',
  dossier: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
  retard: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',
  accepte: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM8 12l3 3 5-6',
  refuse: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM9 9l6 6M15 9l-6 6',
  arrivee: 'M4 13l2-8h12l2 8v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1zM4 13h5l1 2h4l1-2h5'
};

/** Un chiffre clé avec son icône. */
@Component({
  selector: 'app-chiffre',
  template: `
    <span class="icone" [class]="'icone ' + ton()" aria-hidden="true"><svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="icones[icone()]" /></svg></span>
    <span><span class="value">{{ valeur() }}</span><span class="label">{{ libelle() }}</span></span>
  `,
  styles: `
    :host { display: flex; align-items: center; gap: 16px; padding: 18px 20px; height: 100%; }
    .icone { display: grid; place-items: center; width: 46px; height: 46px; border-radius: 12px; flex: none; }
    .vert { background: var(--primary-soft); color: var(--primary); }
    .bleu { background: var(--info-soft); color: var(--info); }
    .orange { background: var(--amber-soft); color: var(--amber); }
    .rouge { background: var(--danger-soft); color: var(--danger); }
    .gris { background: #e9efe9; color: #46564a; }
    .value { display: block; font-size: 1.75rem; font-weight: 800; letter-spacing: -0.02em; line-height: 1.1; color: var(--ink); }
    .label { display: block; color: var(--muted); font-size: 0.92rem; margin-top: 4px; }
  `
})
export class ChiffreComponent {
  valeur = input.required<number>();
  libelle = input.required<string>();
  icone = input.required<keyof typeof ICONES>();
  ton = input<'vert' | 'bleu' | 'orange' | 'rouge' | 'gris'>('vert');
  protected icones = ICONES;
}
