import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { correspond, FiltreListesComponent } from './filtre-listes.component';

@Component({
  imports: [ReactiveFormsModule, FiltreListesComponent],
  template: `
    <label for="pays">Pays</label>
    <select id="pays" class="input" [formControl]="pays">
      <option value="">Choisir</option><option value="BF">Burkina Faso</option><option value="BJ">Bénin</option><option value="CI">Côte d'Ivoire</option>
    </select>
    <app-filtre-listes />`
})
class HoteComponent { pays = new FormControl('', Validators.required); }

describe('Filtre des listes déroulantes', () => {
  beforeEach(() => {
    // jsdom ne connaît pas l'API popover
    HTMLElement.prototype.showPopover ??= () => {};
    HTMLElement.prototype.hidePopover ??= () => {};
  });

  function monter() {
    const f = TestBed.createComponent(HoteComponent);
    document.body.appendChild(f.nativeElement);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    const liste = el.querySelector<HTMLSelectElement>('#pays')!;
    const champ = el.querySelector<HTMLInputElement>('[role=combobox]')!;
    return {
      f, liste, champ,
      textes: () => { f.detectChanges(); return Array.from(el.querySelectorAll('[role=option]'), o => o.textContent!.trim()); },
      clic: () => liste.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true, button: 0 })),
      ecrire: (t: string) => { champ.value = t; champ.dispatchEvent(new Event('input')); },
      touche: (cible: HTMLElement, key: string) => cible.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true }))
    };
  }

  it('ignore les accents, les majuscules et l\'ordre des mots', () => {
    expect(correspond('Bénin', 'BENIN')).toBe(true);
    expect(correspond('Extrait de casier judiciaire', 'judi extr')).toBe(true);
    expect(correspond('Bénin', 'togo')).toBe(false);
  });

  it('remplace le menu du navigateur et filtre les choix', () => {
    const t = monter();
    expect(t.clic()).toBe(false);
    expect(t.textes()).toEqual(['Choisir', 'Burkina Faso', 'Bénin', 'Côte d\'Ivoire']);
    t.ecrire('cote');
    expect(t.textes()).toEqual(['Côte d\'Ivoire']);
  });

  it('transmet le choix au formulaire', () => {
    const t = monter();
    t.touche(t.liste, 'b');
    expect(t.textes()).toEqual(['Burkina Faso', 'Bénin']);
    t.touche(t.champ, 'ArrowDown');
    t.touche(t.champ, 'Enter');
    expect(t.f.componentInstance.pays.value).toBe('BJ');
    expect(document.activeElement).toBe(t.liste);
  });

  it('ne signale pas d\'erreur pendant le choix, seulement après un départ sans réponse', () => {
    const t = monter();
    t.clic();
    expect(t.f.componentInstance.pays.touched).toBe(false);
    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
    expect(t.f.componentInstance.pays.touched).toBe(true);
  });

  it('Échap ferme sans rien changer', () => {
    const t = monter();
    t.f.componentInstance.pays.setValue('BF');
    t.clic();
    t.ecrire('cote');
    t.touche(t.champ, 'Escape');
    expect(t.f.componentInstance.pays.value).toBe('BF');
  });

  it('laisse une liste désactivée tranquille', () => {
    const t = monter();
    t.f.componentInstance.pays.disable();
    t.clic();
    expect(t.textes()).toEqual([]);
  });
});
