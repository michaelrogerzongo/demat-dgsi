import { Component, input, OnInit } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ChampDto } from '../core/models/catalogue.model';
import { ChampValeurDto } from '../core/models/dossier.model';
import { CasesACocherComponent } from '../shared/cases-a-cocher.component';
import { lireOptions, ValeurSaisie, valeurInitiale, valeursModifiees } from './correction';

/**
 * Formulaire de dépôt rouvert au citoyen, prérempli, quand l'agent demande un complément.
 * Construit une seule fois : joindre un fichier recharge le dossier sans effacer la saisie.
 */
@Component({
  selector: 'app-correction-complement',
  imports: [ReactiveFormsModule, CasesACocherComponent],
  template: `
    <div class="card card-pad section">
      <h2>Corriger mes informations</h2>
      <p class="muted" style="margin:-8px 0 14px">Modifiez ce qui est incorrect. Tout est enregistré quand vous envoyez votre complément.</p>
      <div [formGroup]="groupe" class="stack">
        @for (c of champs(); track c.id) {
          <div class="field">
            <label [for]="'cor-' + c.code">
              {{ c.libelle }}
              @if (c.estObligatoire) { <span class="req" title="obligatoire"> *</span> }
            </label>
            @switch (c.typeChamp) {
              @case ('EMAIL') { <input [id]="'cor-' + c.code" class="input" type="email" [formControlName]="c.code" /> }
              @case ('TELEPHONE') { <input [id]="'cor-' + c.code" class="input" type="tel" [formControlName]="c.code" /> }
              @case ('DATE') { <input [id]="'cor-' + c.code" class="input" type="date" [formControlName]="c.code" /> }
              @case ('NOMBRE') { <input [id]="'cor-' + c.code" class="input" type="number" step="any" [formControlName]="c.code" /> }
              @case ('MONTANT') { <input [id]="'cor-' + c.code" class="input" type="number" step="0.01" [formControlName]="c.code" /> }
              @case ('BOOLEAN') {
                <label class="row" style="gap:8px;align-items:center">
                  <input [id]="'cor-' + c.code" type="checkbox" [formControlName]="c.code" />
                  <span>Cocher si applicable</span>
                </label>
              }
              @case ('CASES') {
                <app-cases-a-cocher [id]="'cor-' + c.code" [options]="options(c.optionsJson)" [etiquette]="c.libelle" [formControlName]="c.code" />
              }
              @case ('LISTE') {
                <select [id]="'cor-' + c.code" class="input" [formControlName]="c.code">
                  <option value="">— Choisir —</option>
                  @for (opt of options(c.optionsJson); track opt) { <option [value]="opt">{{ opt }}</option> }
                </select>
              }
              @default { <input [id]="'cor-' + c.code" class="input" type="text" [formControlName]="c.code" /> }
            }
            @if (c.aideContextuelle) { <div class="hint">{{ c.aideContextuelle }}</div> }
            @if (groupe.get(c.code); as ctl) {
              @if (ctl.invalid && (ctl.touched || ctl.dirty)) {
                <div class="error">
                  @if (ctl.errors?.['required']) { Ce champ est obligatoire. }
                  @else { {{ c.validationMessage ?? 'Format invalide.' }} }
                </div>
              }
            }
          </div>
        }
      </div>
    </div>
  `
})
export class CorrectionComplementComponent implements OnInit {
  champs = input.required<ChampDto[]>();
  valeurs = input.required<ChampValeurDto[]>();

  groupe = new FormGroup<Record<string, FormControl>>({});
  options = lireOptions;
  private initiales: Record<string, ValeurSaisie> = {};

  ngOnInit(): void {
    for (const c of this.champs()) {
      const regles: ValidatorFn[] = [];
      if (c.estObligatoire) regles.push(Validators.required);
      if (c.validationRegex && c.typeChamp !== 'CASES') {
        try { regles.push(Validators.pattern(new RegExp(c.validationRegex))); } catch { /* règle illisible : le serveur contrôle */ }
      }
      this.initiales[c.code] = valeurInitiale(c, this.valeurs().find(v => v.champId === c.id));
      this.groupe.addControl(c.code, new FormControl(this.initiales[c.code], regles));
    }
  }

  /** Les champs corrigés, ou null si la saisie est invalide. */
  corrections(): Record<string, string> | null {
    if (this.groupe.invalid) {
      this.groupe.markAllAsTouched();
      return null;
    }
    return valeursModifiees(this.initiales, this.groupe.getRawValue());
  }
}
