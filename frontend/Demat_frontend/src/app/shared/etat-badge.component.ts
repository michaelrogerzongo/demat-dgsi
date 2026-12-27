import { Component, computed, input } from '@angular/core';
import { ETAT_LABEL, ETAT_TONE } from '../core/etat';

@Component({
  selector: 'app-etat',
  standalone: true,
  template: `<span class="badge" [class]="'badge badge-' + tone()">{{ label() }}</span>`
})
export class EtatBadgeComponent {
  statut = input.required<string>();
  label = computed(() => ETAT_LABEL[this.statut()] ?? this.statut());
  tone = computed(() => ETAT_TONE[this.statut()] ?? 'neutral');
}
