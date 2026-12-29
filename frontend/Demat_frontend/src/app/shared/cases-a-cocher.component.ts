import { Component, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { lisible } from './disposition';

/** Groupe de cases à cocher (plusieurs choix). La valeur du contrôle est le tableau des valeurs cochées. */
@Component({
  selector: 'app-cases-a-cocher',
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => CasesACocherComponent), multi: true }],
  template: `
    <div class="cases" role="group" [attr.aria-label]="etiquette()">
      @for (o of options(); track o) {
        <label class="case">
          <input type="checkbox" [checked]="coches().includes(o)" [disabled]="inactif()"
                 (change)="basculer(o)" (blur)="touche()" />
          <span>{{ lisible(o) }}</span>
        </label>
      }
    </div>
  `,
  styles: [`
    .cases { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 250px), 1fr)); gap: 8px 18px; }
    .field .case, .case { display: flex; align-items: flex-start; gap: 8px; margin: 0; font-weight: 500; font-size: .94rem; cursor: pointer; }
    .case input { width: 18px; height: 18px; margin: 2px 0 0; flex: none; accent-color: var(--primary); }
  `]
})
export class CasesACocherComponent implements ControlValueAccessor {
  protected lisible = lisible;
  options = input<string[]>([]);
  etiquette = input('');

  readonly coches = signal<string[]>([]);
  readonly inactif = signal(false);
  private change: (v: string[]) => void = () => {};
  touche: () => void = () => {};

  basculer(o: string): void {
    const actuel = this.coches();
    // On garde l'ordre des valeurs proposées
    const suite = this.options().filter(x => x === o ? !actuel.includes(o) : actuel.includes(x));
    this.coches.set(suite);
    this.change(suite);
  }

  writeValue(v: unknown): void { this.coches.set(Array.isArray(v) ? v.map(String) : []); }
  registerOnChange(fn: (v: string[]) => void): void { this.change = fn; }
  registerOnTouched(fn: () => void): void { this.touche = fn; }
  setDisabledState(d: boolean): void { this.inactif.set(d); }
}
