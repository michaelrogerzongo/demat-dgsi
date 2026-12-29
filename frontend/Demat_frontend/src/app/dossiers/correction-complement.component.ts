import { Component, input, OnInit } from '@angular/core';
import { FormControl, FormGroup, ValidatorFn, Validators } from '@angular/forms';
import { ChampDto } from '../core/models/catalogue.model';
import { ChampValeurDto } from '../core/models/dossier.model';
import { ChampsFormulaireComponent } from '../shared/champs-formulaire.component';
import { TitreBlocComponent } from '../shared/titre-bloc.component';
import { ValeurSaisie, valeurInitiale, valeursModifiees } from './correction';

/**
 * Formulaire de dépôt rouvert au citoyen, prérempli, quand l'agent demande un complément.
 * Construit une seule fois : joindre un fichier recharge le dossier sans effacer la saisie.
 */
@Component({
  selector: 'app-correction-complement',
  imports: [ChampsFormulaireComponent, TitreBlocComponent],
  template: `
    <div class="card card-pad section">
      <h2 appTitre="saisie">Corriger mes informations</h2>
      <p class="muted" style="margin:-6px 0 14px">Modifiez ce qui est incorrect. Tout est enregistré quand vous envoyez votre complément.</p>
      <app-champs-formulaire [champs]="champs()" [groupe]="groupe" prefixe="cor-" />
    </div>
  `
})
export class CorrectionComplementComponent implements OnInit {
  champs = input.required<ChampDto[]>();
  valeurs = input.required<ChampValeurDto[]>();

  groupe = new FormGroup<Record<string, FormControl>>({});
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
