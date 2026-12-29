import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ProcedureDto } from '../core/models/catalogue.model';

/** Une démarche publiée : ce qu'elle est, qui la délivre, et le bouton pour la commencer. */
@Component({
  selector: 'app-demarche-carte',
  imports: [RouterLink],
  template: `
    <article class="card tile">
      <div class="tete">
        <span class="icone" aria-hidden="true"><svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h5" /></svg></span>
        <div>
          <h3>{{ p().libelle }}</h3>
          @if (p().organisationNom) { <span class="faint">{{ p().organisationNom }}</span> }
        </div>
      </div>
      @if (description(); as texte) { <p>{{ texte }}</p> }
      <div class="tile-foot">
        <a [routerLink]="['/catalogue', p().code]" [attr.aria-label]="'Pièces et étapes : ' + p().libelle">Pièces et étapes</a>
        <a class="btn btn-primary btn-sm" routerLink="/dossiers/nouveau" [queryParams]="{ procedure: p().code }"
           [attr.aria-label]="'Commencer : ' + p().libelle">Commencer</a>
      </div>
    </article>
  `,
  styles: `
    :host { display: grid; }
    .tile { gap: 12px; }
    .tete { display: flex; align-items: center; gap: 14px; }
    .icone { display: grid; place-items: center; flex: none; width: 42px; height: 42px; border-radius: var(--r-md); background: var(--primary-soft); color: var(--primary); }
    h3 { font-size: 1.12rem; font-weight: 750; line-height: 1.35; }
    .tile-foot { border-top: 1px solid var(--line); padding-top: 14px; }
  `
})
export class DemarcheCarteComponent {
  p = input.required<ProcedureDto>();
  /** Une description identique au titre n'apprend rien : elle n'est pas répétée. */
  description = computed(() => {
    const d = this.p().description?.trim() ?? '';
    return d.toLowerCase() === this.p().libelle.trim().toLowerCase() ? '' : d;
  });
}
