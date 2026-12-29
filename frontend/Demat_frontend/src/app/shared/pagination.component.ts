import { Component, input, output } from '@angular/core';
import { Position } from './pagination';

/** Pied de liste : position et boutons. Rien ne s'affiche quand tout tient sur une page. */
@Component({
  selector: 'app-pagination',
  template: `
    @if (position().pages > 1) {
      <nav class="row-wrap card-pad" aria-label="Pages" style="justify-content:space-between;align-items:center;border-top:1px solid var(--line)">
        <span class="muted" role="status">{{ position().de }} à {{ position().a }} sur {{ position().total }} {{ nom() }}</span>
        <div class="row" style="align-items:center">
          <button class="btn btn-secondary btn-sm" type="button" [disabled]="position().numero === 1" (click)="aller.emit(position().numero - 1)">Précédent</button>
          <span>Page {{ position().numero }} sur {{ position().pages }}</span>
          <button class="btn btn-secondary btn-sm" type="button" [disabled]="position().numero === position().pages" (click)="aller.emit(position().numero + 1)">Suivant</button>
        </div>
      </nav>
    }
  `
})
export class PaginationComponent {
  position = input.required<Position>();
  /** Ce que la liste contient, au pluriel. */
  nom = input.required<string>();
  aller = output<number>();
}
