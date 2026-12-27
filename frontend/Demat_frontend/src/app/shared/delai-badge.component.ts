import { Component, input } from '@angular/core';

/** Délai restant avant l'échéance d'une étape, en jours. */
@Component({
  selector: 'app-delai',
  template: `
    @if (jours() === null) { <span class="faint">Sans échéance</span> }
    @else if (jours()! < 0) { <span class="badge badge-danger">En retard de {{ -jours()! }} j</span> }
    @else if (jours() === 0) { <span class="badge badge-warning">Aujourd'hui</span> }
    @else { <span class="badge badge-neutral">Reste {{ jours() }} j</span> }
  `
})
export class DelaiBadgeComponent {
  jours = input.required<number | null>();
}
