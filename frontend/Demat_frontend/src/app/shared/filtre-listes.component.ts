import { afterRenderEffect, Component, computed, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';

/** Sans accents ni majuscules : « benin » trouve « Bénin ». */
const simplifier = (t: string) => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/** Chaque mot saisi doit figurer dans le texte, dans n'importe quel ordre. */
export function correspond(texte: string, recherche: string): boolean {
  const t = simplifier(texte);
  return simplifier(recherche).split(/\s+/).every(mot => t.includes(mot));
}

/**
 * Ajoute un filtre à toutes les listes déroulantes de l'application (`select.input`), présentes et à venir.
 * Placé une seule fois, à la racine. Le <select> reste en place : il porte toujours la valeur,
 * la validation et le libellé ; seul son menu est remplacé par ce panneau.
 */
@Component({
  selector: 'app-filtre-listes',
  template: `
    <div #panneau class="panneau" popover="manual">
      <div class="recherche">
        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" /></svg>
        <input #champ type="text" role="combobox" aria-expanded="true" aria-controls="filtre-liste" aria-autocomplete="list"
               autocomplete="off" spellcheck="false" placeholder="Rechercher…" [attr.aria-label]="'Rechercher : ' + titre()"
               [attr.aria-activedescendant]="visibles().length ? 'filtre-option-' + actif() : null"
               (input)="filtrer(champ.value)" (keydown)="clavier($event)" />
      </div>
      <ul id="filtre-liste" role="listbox" [attr.aria-label]="titre()" (mousedown)="$event.preventDefault()">
        @for (o of visibles(); track o; let i = $index) {
          <li role="option" [id]="'filtre-option-' + i" [class.actif]="i === actif()" [class.vide]="!o.value"
              [attr.aria-selected]="o.selected" [attr.aria-disabled]="o.disabled || null"
              (mousemove)="actif.set(i)" (click)="choisir(o)">
            <span>{{ o.text }}</span>
            @if (o.selected && o.value) {
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
            }
          </li>
        }
      </ul>
      <div class="aucun" role="status">{{ ouverte() && !visibles().length ? 'Aucun résultat' : '' }}</div>
    </div>
  `,
  styles: `
    .panneau { position: fixed; inset: auto; margin: 0; padding: 0; overflow: hidden; color: var(--ink); background: var(--surface); border: 1px solid var(--line-strong); border-radius: var(--r-md); box-shadow: 0 12px 32px rgba(0,38,0,.2); }
    .panneau:popover-open { display: flex; flex-direction: column; }
    .recherche { display: flex; align-items: center; gap: 8px; flex: none; padding: 0 12px; border-bottom: 1px solid var(--line); color: var(--muted); }
    .recherche:focus-within { box-shadow: inset 0 -2px 0 var(--primary); }
    .recherche svg { flex: none; }
    .recherche input { flex: 1; min-width: 0; height: 38px; padding: 0; border: 0; outline: none; background: none; font: inherit; font-size: .94rem; color: var(--ink); }
    .recherche input::placeholder { color: var(--faint); }
    ul { list-style: none; margin: 0; padding: 5px; overflow-y: auto; overscroll-behavior: contain; }
    li { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 7px 10px; border-radius: var(--r-sm); font-size: .94rem; line-height: 1.35; cursor: pointer; overflow-wrap: anywhere; }
    li svg { flex: none; color: var(--primary); }
    li.actif { background: var(--primary-soft); }
    li[aria-selected='true']:not(.vide) { font-weight: 650; }
    li.vide { color: var(--faint); }
    li[aria-disabled] { opacity: .5; cursor: not-allowed; }
    .aucun:not(:empty) { padding: 4px 14px 14px; color: var(--muted); font-size: .94rem; }
    @media (max-width: 720px) {
      .recherche input { height: 44px; font-size: 16px; }
      li { min-height: 44px; font-size: 16px; }
    }
  `
})
export class FiltreListesComponent {
  private panneau = viewChild.required<ElementRef<HTMLElement>>('panneau');
  private champ = viewChild.required<ElementRef<HTMLInputElement>>('champ');

  protected ouverte = signal<HTMLSelectElement | null>(null);
  protected titre = signal('');
  protected actif = signal(0);
  private options = signal<HTMLOptionElement[]>([]);
  private recherche = signal('');
  /** « Choisir… » n'est pas un résultat : cette ligne disparaît dès qu'on filtre. */
  protected visibles = computed(() => {
    const r = this.recherche().trim();
    return r ? this.options().filter(o => o.value && correspond(o.text, r)) : this.options();
  });

  private toucher: { x: number; y: number } | null = null;
  private transfert = false;

  constructor() {
    const fin = new AbortController();
    inject(DestroyRef).onDestroy(() => fin.abort());
    const ecoute = { capture: true, signal: fin.signal };

    document.addEventListener('mousedown', e => {
      const liste = this.listeDe(e.target);
      if (liste && e.button === 0) { e.preventDefault(); this.basculer(liste); }
      else if (!this.dansPanneau(e.target)) this.fermer(false);
    }, ecoute);

    // Sur écran tactile, le menu du téléphone s'ouvre au lever du doigt, sauf si l'on faisait défiler la page.
    document.addEventListener('touchstart', e => {
      const t = e.touches[0];
      this.toucher = this.listeDe(e.target) && t ? { x: t.clientX, y: t.clientY } : null;
    }, { ...ecoute, passive: true });
    document.addEventListener('touchend', e => {
      const liste = this.listeDe(e.target), debut = this.toucher, t = e.changedTouches[0];
      if (!liste || !debut || !e.cancelable || Math.hypot(t.clientX - debut.x, t.clientY - debut.y) > 10) return;
      e.preventDefault();
      this.basculer(liste);
    }, { ...ecoute, passive: false });

    document.addEventListener('keydown', e => {
      const liste = this.listeDe(e.target);
      if (!liste || e.ctrlKey || e.metaKey) return;
      const lettre = e.key.length === 1 && e.key !== ' ';
      if (!lettre && !['Enter', ' ', 'ArrowDown', 'ArrowUp', 'F4'].includes(e.key)) return;
      e.preventDefault();
      this.ouvrir(liste, lettre ? e.key : '');
    }, ecoute);

    // Passer au filtre n'est pas quitter le champ : sans cela, « obligatoire » s'afficherait pendant le choix.
    document.addEventListener('blur', e => { if (this.transfert) e.stopImmediatePropagation(); }, ecoute);

    const placer = () => this.placer();
    document.addEventListener('scroll', e => { if (!this.dansPanneau(e.target)) placer(); }, ecoute);
    window.addEventListener('resize', placer, { signal: fin.signal });
    window.visualViewport?.addEventListener('resize', placer, { signal: fin.signal });
    window.addEventListener('popstate', () => this.fermer(false), { signal: fin.signal });

    afterRenderEffect(() => {
      const i = this.actif();
      if (this.ouverte() && this.visibles().length) document.getElementById('filtre-option-' + i)?.scrollIntoView?.({ block: 'nearest' });
    });
  }

  protected filtrer(texte: string): void {
    this.recherche.set(texte);
    this.actif.set(texte.trim() ? 0 : this.indexChoisi());
  }

  protected clavier(e: KeyboardEvent): void {
    const n = this.visibles().length;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      if (n) this.actif.update(i => (i + (e.key === 'ArrowDown' ? 1 : n - 1)) % n);
    } else if (e.key === 'Enter') {
      e.preventDefault();
      const o = this.visibles()[this.actif()];
      if (o) this.choisir(o);
    } else if (e.key === 'Escape') {
      e.preventDefault();
      e.stopPropagation();
      this.fermer(true);
    } else if (e.key === 'Tab') {
      // Le focus revient sur la liste ; la touche Tab poursuit ensuite vers le champ voisin.
      this.fermer(true);
    }
  }

  protected choisir(o: HTMLOptionElement): void {
    const liste = this.ouverte();
    if (!liste || o.disabled) return;
    const change = !o.selected;
    o.selected = true;
    this.fermer(true);
    if (change) for (const type of ['input', 'change']) liste.dispatchEvent(new Event(type, { bubbles: true }));
  }

  private listeDe(cible: EventTarget | null): HTMLSelectElement | null {
    const liste = cible instanceof Element ? cible.closest<HTMLSelectElement>('select.input') : null;
    return liste && !liste.disabled && !liste.multiple ? liste : null;
  }

  private dansPanneau(cible: EventTarget | null): boolean {
    return cible instanceof Node && this.panneau().nativeElement.contains(cible);
  }

  private basculer(liste: HTMLSelectElement): void {
    if (this.ouverte() === liste) this.fermer(true);
    else this.ouvrir(liste, '');
  }

  private ouvrir(liste: HTMLSelectElement, debut: string): void {
    this.fermer(false);
    liste.focus({ preventScroll: true });
    this.options.set(Array.from(liste.options).filter(o => !o.hidden));
    this.titre.set(liste.getAttribute('aria-label') ?? liste.labels?.[0]?.textContent?.replace('*', '').trim() ?? 'liste');
    this.ouverte.set(liste);
    this.filtrer(debut);
    this.placer();
    this.panneau().nativeElement.showPopover();
    const champ = this.champ().nativeElement;
    champ.value = debut;
    this.transfert = true;
    champ.focus({ preventScroll: true });
    this.transfert = false;
  }

  /** `retour` : le focus revient sur la liste. Sinon la personne est partie ailleurs, et la liste l'apprend. */
  private fermer(retour: boolean): void {
    const liste = this.ouverte();
    if (!liste) return;
    this.ouverte.set(null);
    if (retour) liste.focus({ preventScroll: true });
    else liste.dispatchEvent(new Event('blur'));
    this.panneau().nativeElement.hidePopover();
  }

  private indexChoisi(): number {
    return Math.max(0, this.options().findIndex(o => o.selected));
  }

  /** Sous la liste s'il y a la place, sinon au-dessus ; jamais hors de l'écran ni sous le clavier du téléphone. */
  private placer(): void {
    const liste = this.ouverte();
    if (!liste) return;
    const r = liste.getBoundingClientRect(), ecran = window.visualViewport?.height ?? window.innerHeight;
    if (!liste.isConnected || r.bottom < 0 || r.top > window.innerHeight) { this.fermer(false); return; }
    const dessous = ecran - r.bottom - 12, dessus = r.top - 12;
    const enBas = dessous >= 260 || dessous >= dessus;
    const largeur = Math.min(Math.max(r.width, 240), window.innerWidth - 16);
    Object.assign(this.panneau().nativeElement.style, {
      width: largeur + 'px',
      left: Math.max(8, Math.min(r.left, window.innerWidth - largeur - 8)) + 'px',
      top: enBas ? r.bottom + 4 + 'px' : 'auto',
      bottom: enBas ? 'auto' : window.innerHeight - r.top + 4 + 'px',
      maxHeight: Math.max(140, Math.min(320, enBas ? dessous : dessus)) + 'px'
    });
  }
}
