import { Component, computed, input } from '@angular/core';

export interface Charge { libelle: string; detail?: string; nombre: number; enRetard: number; }

/** Une barre par ligne, sur la même échelle : la part en retard est en orange. */
@Component({
  selector: 'app-barres-charge',
  template: `
    <ul>
      @for (l of lignes(); track $index) {
        <li>
          <div class="tete"><span><strong>{{ l.libelle }}</strong>@if (l.detail) { <span class="faint"> · {{ l.detail }}</span> }</span><strong class="mono">{{ l.nombre }}</strong></div>
          <div class="piste" role="img" [attr.aria-label]="resume(l)" [title]="resume(l)">
            <div class="barre" [style.width.%]="l.nombre * 100 / max()">
              @if (l.nombre > l.enRetard) { <i class="cours" [style.flex-grow]="l.nombre - l.enRetard"></i> }
              @if (l.enRetard) { <i class="retard" [style.flex-grow]="l.enRetard"></i> }
            </div>
          </div>
          @if (l.enRetard) { <div class="faint">Dont {{ l.enRetard }} en retard</div> }
        </li>
      }
    </ul>
    <div class="legende faint"><span class="puce cours"></span>Sans retard <span class="puce retard"></span>En retard</div>
  `,
  styles: `
    ul { list-style: none; margin: 0; padding: 6px 22px; }
    li { padding: 12px 0; }
    .tete { display: flex; justify-content: space-between; gap: 12px; margin-bottom: 6px; }
    .piste { height: 10px; background: #edf2ed; border-radius: 0 4px 4px 0; }
    .barre { display: flex; gap: 2px; height: 100%; }
    .barre i { flex: 0 1 0; }
    .barre i:last-child { border-radius: 0 4px 4px 0; }
    .cours { background: #2a78d6; } .retard { background: #f28c1e; }
    .legende { display: flex; align-items: center; gap: 8px; padding: 12px 22px; border-top: 1px solid var(--line); }
    .puce { width: 12px; height: 12px; border-radius: 3px; }
    .puce.retard { margin-left: 10px; }
  `
})
export class BarresChargeComponent {
  lignes = input.required<Charge[]>();
  max = computed(() => Math.max(1, ...this.lignes().map(l => l.nombre)));

  resume(l: Charge): string {
    return `${l.libelle} : ${l.nombre}, dont ${l.enRetard} en retard`;
  }
}
