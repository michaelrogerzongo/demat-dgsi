import { Component, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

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
          <span>{{ o }}</span>
        </label>
      }
    </div>
  `,
  styles: [`
    .cases { display: flex; flex-direction: column; gap: 8px; }
    .field .case, .case { display: flex; align-items: flex-start; gap: 8px; margin: 0; font-weight: 400; font-size: .92rem; cursor: pointer; }
    .case input { margin-top: 3px; flex: none; }
  `]
})
export class CasesACocherComponent implements ControlValueAccessor {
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
