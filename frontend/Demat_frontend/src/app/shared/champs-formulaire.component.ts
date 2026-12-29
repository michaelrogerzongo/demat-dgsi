import { Component, computed, effect, input, signal } from '@angular/core';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { merge } from 'rxjs';
import { ChampDto } from '../core/models/catalogue.model';
import { lireOptions } from '../dossiers/correction';
import { CasesACocherComponent } from './cases-a-cocher.component';
import { aideUtile, disposer, lisible } from './disposition';

/** Affiche les champs configurés d'une opération, quels qu'ils soient. La page parente garde le FormGroup. */
@Component({
  selector: 'app-champs-formulaire',
  imports: [ReactiveFormsModule, CasesACocherComponent],
  template: `
    <div class="grille" [formGroup]="groupe()">
      @for (l of lignes(); track l.champ.id) {
        @let c = l.champ;
        @let id = prefixe() + c.code;
        @let erreur = erreurs()[c.code];
        <div class="field" [class.large]="l.large">
          @if (c.typeChamp === 'BOOLEAN') {
            <label class="oui">
              <input [id]="id" type="checkbox" [formControlName]="c.code" />
              <span>{{ lisible(c.libelle) }}</span>
            </label>
          } @else {
            <label [for]="id">{{ lisible(c.libelle) }}@if (c.estObligatoire) { <span class="req" title="obligatoire"> *</span> }</label>
            @switch (c.typeChamp) {
              @case ('LISTE') {
                <select [id]="id" class="input" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'">
                  <option value="">Choisir</option>
                  @for (o of options(c); track o) { <option [value]="o">{{ lisible(o) }}</option> }
                </select>
              }
              @case ('CASES') {
                <app-cases-a-cocher [id]="id" [options]="options(c)" [etiquette]="c.libelle" [formControlName]="c.code" />
              }
              @case ('DATE') { <input [id]="id" class="input" type="date" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" /> }
              @case ('NOMBRE') { <input [id]="id" class="input" type="number" step="any" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" /> }
              @case ('MONTANT') { <input [id]="id" class="input" type="number" step="0.01" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" /> }
              @case ('EMAIL') { <input [id]="id" class="input" type="email" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" /> }
              @case ('TELEPHONE') { <input [id]="id" class="input" type="tel" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" /> }
              @default {
                @if (l.long) {
                  <textarea [id]="id" class="input" rows="3" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'"></textarea>
                } @else {
                  <input [id]="id" class="input" type="text" [formControlName]="c.code" [attr.aria-invalid]="!!erreur" [attr.aria-describedby]="id + '-info'" />
                }
              }
            }
          }
          <div [id]="id + '-info'">
            @if (aide(c); as a) { <div class="hint">{{ a }}</div> }
            @if (erreur) { <div class="error">{{ erreur }}</div> }
          </div>
        </div>
      }
    </div>
  `,
  styles: `
    :host { display: block; container-type: inline-size; }
    .grille { display: grid; grid-template-columns: minmax(0, 1fr); gap: 16px 20px; }
    .field { min-width: 0; }
    .field label { overflow-wrap: anywhere; }
    .field .oui { display: flex; align-items: flex-start; gap: 12px; margin: 0; min-height: 34px; padding: 6px 10px; font-size: .94rem; border: 1.5px solid var(--line-strong); border-radius: var(--r-sm); background: var(--surface); cursor: pointer; }
    .oui:hover { background: var(--sunken); }
    .oui:has(:checked) { border-color: var(--primary); background: var(--primary-soft); }
    .oui input { width: 18px; height: 18px; margin: 2px 0 0; flex: none; accent-color: var(--primary); }
    @media (max-width: 720px) { .field .oui { min-height: 44px; padding: 11px 12px; } }
    /* La largeur du bloc compte, pas celle de l'écran : le même formulaire sert dans une colonne étroite. */
    @container (min-width: 600px) {
      .grille { grid-template-columns: repeat(2, minmax(0, 1fr)); }
      .large { grid-column: 1 / -1; }
    }
  `
})
export class ChampsFormulaireComponent {
  champs = input.required<ChampDto[]>();
  groupe = input.required<FormGroup>();
  /** Début des identifiants HTML, pour distinguer deux formulaires d'une même page. */
  prefixe = input('champ-');

  protected lisible = lisible;
  protected aide = aideUtile;
  protected options = (c: ChampDto) => lireOptions(c.optionsJson);
  /** Un champ sans contrôle (fichier) se joint ailleurs : il n'est pas affiché ici. */
  protected lignes = computed(() => disposer(this.champs().filter(c => this.groupe().get(c.code)), this.options));

  private changement = signal(0);
  protected erreurs = computed(() => {
    this.changement();
    const e: Record<string, string> = {};
    for (const { champ } of this.lignes()) {
      const ctl = this.groupe().get(champ.code);
      if (!ctl?.invalid || !(ctl.touched || ctl.dirty)) continue;
      e[champ.code] = ctl.errors?.['required'] ? 'Ce champ est obligatoire.' : champ.validationMessage ?? 'Format invalide.';
    }
    return e;
  });

  constructor() {
    // Les contrôles ne sont pas des signaux : on suit leurs événements (saisie, sortie du champ, envoi).
    effect(nettoyer => {
      const suivi = merge(...Object.values(this.groupe().controls).map(c => c.events))
        .subscribe(() => this.changement.update(n => n + 1));
      nettoyer(() => suivi.unsubscribe());
    });
  }
}
