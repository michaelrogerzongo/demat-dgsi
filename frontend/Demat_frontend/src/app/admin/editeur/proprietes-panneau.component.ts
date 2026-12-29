import { Component, effect, inject, input, output, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, FormBuilder, FormControl, FormArray, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  ChampContenu,
  EditeurTypes,
  OperationContenu,
  PanneauMode,
  SauvegardeChamp,
  SauvegardeOperation,
  TypeOption,
  TypeValidation,
  ValidationRule,
  ValidationVue
} from '../../core/models/editeur.model';
import { aDesOptions, lireOptions } from './editeur-logique';
import { RegleEscaladeVue, TypeDocumentVue } from '../../core/models/referentiel.model';

const CODE_PATTERN = /^[A-Za-z][A-Za-z0-9_]*$/;

@Component({
  selector: 'app-proprietes-panneau',
  imports: [ReactiveFormsModule],
  template: `
    <div class="panneau">
      @if (mode().kind === 'vide') {
        <div class="card card-pad">
          <div class="empty">
            <h3>Propriétés</h3>
            <p class="muted">Sélectionnez une opération ou un champ dans le circuit, ou créez-en un.</p>
          </div>
        </div>
      }

      @if (estOperation()) {
        <form class="card card-pad stack" [formGroup]="operationForm"
              (ngSubmit)="soumettreOperation()" novalidate>
          <h2 class="panneau-titre">{{ enCreation() ? 'Nouvelle opération' : 'Opération' }}</h2>
          @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

          @if (enCreation()) {
            <div class="field">
              <label for="op-code">Code</label>
              <input id="op-code" class="input mono" formControlName="code" maxlength="50" autocomplete="off" />
              <div class="hint">Lettres, chiffres et _, commençant par une lettre. Non modifiable ensuite.</div>
              @if (invalide(operationForm.controls.code)) { <div class="error">Code invalide.</div> }
            </div>
          }

          <div class="field">
            <label for="op-libelle">Libellé</label>
            <input id="op-libelle" class="input" formControlName="libelle" maxlength="255" />
            @if (invalide(operationForm.controls.libelle)) { <div class="error">Libellé obligatoire.</div> }
          </div>

          <div class="field">
            <label for="op-desc">Description</label>
            <textarea id="op-desc" class="input" rows="2" formControlName="description" maxlength="2000"></textarea>
          </div>

          <div class="field">
            <label for="op-type">Type d'opération</label>
            <select id="op-type" class="input" formControlName="typeOperation">
              @for (t of typesOperation(); track t.code) {
                <option [value]="t.code">{{ t.libelle }}</option>
              }
            </select>
          </div>

          <div class="field">
            <label for="op-delai">Délai (jours)</label>
            <input id="op-delai" type="number" min="0" max="365" class="input" formControlName="delaiJours" />
            <div class="hint">Facultatif. Sert au calcul de l'échéance de l'opération.</div>
            @if (invalide(operationForm.controls.delaiJours)) { <div class="error">Entre 0 et 365 jours.</div> }
          </div>

          <div class="field">
            <label for="op-regle">Règle d'escalade</label>
            <select id="op-regle" class="input" formControlName="regleEscaladeId">
              <option [ngValue]="null">Aucune</option>
              @for (r of reglesEscalade(); track r.id) {
                <option [ngValue]="r.id">{{ libelleOptionRegle(r) }}</option>
              }
            </select>
            <div class="hint">Détermine le délai, l'action et le destinataire de l'escalade en cas de retard.</div>
          </div>

          <label class="check">
            <input type="checkbox" formControlName="estObligatoire" /> Opération obligatoire
          </label>
          @if (!enCreation()) {
            <label class="check">
              <input type="checkbox" formControlName="active" /> Active
            </label>
          }

          <div class="row" style="justify-content:flex-end">
            @if (!enCreation()) {
              <button type="button" class="btn btn-danger btn-sm"
                      [disabled]="lectureSeule() || enCours()"
                      (click)="supprimer.emit()">Supprimer</button>
            }
            <button type="button" class="btn btn-secondary btn-sm" (click)="annuler.emit()">Fermer</button>
            <button type="submit" class="btn btn-primary btn-sm"
                    [disabled]="lectureSeule() || enCours() || operationForm.invalid">
              {{ enCours() ? 'Enregistrement…' : 'Enregistrer' }}
            </button>
          </div>
        </form>
      }

      @if (estOperationExistante()) {
        <div class="card card-pad stack" style="margin-top:18px">
          <h2 class="panneau-titre">Documents exigés</h2>
          <p class="hint">Types de documents que le demandeur doit fournir à cette étape.</p>
          @if (typesDocuments().length === 0) {
            <div class="faint">Aucun type de document configuré. Créez-en dans « Types de documents ».</div>
          } @else {
            <div class="checkbox-list">
              @for (t of typesDocuments(); track t.id) {
                <label class="check">
                  <input type="checkbox"
                         [checked]="estDocumentExige(t.id)"
                         [disabled]="lectureSeule() || enCours()"
                         (change)="toggleDocumentExige(t.id)" />
                  <span>{{ t.nom }}</span>
                </label>
              }
            </div>
          }
        </div>
      }

      @if (estChamp()) {
        <form class="card card-pad stack" [formGroup]="champForm"
              (ngSubmit)="soumettreChamp()" novalidate>
          <h2 class="panneau-titre">{{ enCreation() ? 'Nouveau champ' : 'Champ' }}</h2>
          @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

          <div class="field">
            <label for="ch-libelle">Libellé</label>
            <input id="ch-libelle" class="input" formControlName="libelle" maxlength="255" />
            @if (invalide(champForm.controls.libelle)) { <div class="error">Libellé obligatoire.</div> }
          </div>

          <div class="field">
            <label for="ch-type">Type de champ</label>
            <select id="ch-type" class="input" formControlName="typeChamp">
              @for (t of typesChamp(); track t.code) {
                <option [value]="t.code">{{ t.libelle }}</option>
              }
            </select>
          </div>

          @if (avecOptions()) {
            <fieldset class="valeurs" formArrayName="options">
              <legend>Valeurs proposées</legend>
              <p class="hint">{{ typeChampCourant === 'CASES' ? 'Une case par valeur. Le demandeur peut en cocher plusieurs.' : 'Le demandeur choisit une seule valeur.' }}</p>
              @for (ctrl of optionsArray.controls; track ctrl; let i = $index) {
                <div class="valeur">
                  <input class="input" [formControlName]="i" maxlength="200" [id]="'ch-valeur-' + i"
                         [placeholder]="'Valeur ' + (i + 1)" [attr.aria-label]="'Valeur ' + (i + 1)"
                         (keydown.enter)="$event.preventDefault(); ajouterOption()" />
                  <button type="button" class="btn btn-secondary btn-sm"
                          (click)="retirerOption(i)"
                          [disabled]="lectureSeule() || optionsArray.length <= 1"
                          [attr.aria-label]="'Retirer la valeur ' + (i + 1)">×</button>
                </div>
              }
              <button type="button" class="btn btn-secondary btn-sm" [disabled]="lectureSeule()" (click)="ajouterOption()">+ Ajouter une valeur</button>
            </fieldset>
          }

          <label class="check"><input type="checkbox" formControlName="estObligatoire" /> Obligatoire</label>

          <details class="plus">
            <summary>Plus d'options</summary>
            <div class="stack">
              <div class="field">
                <label for="ch-desc">Description</label>
                <textarea id="ch-desc" class="input" rows="2" formControlName="description" maxlength="2000"></textarea>
              </div>
              @if (typeChampCourant !== 'CASES') {
                <div class="field">
                  <label for="ch-defaut">Valeur par défaut</label>
                  <input id="ch-defaut" class="input" formControlName="valeurDefaut" maxlength="2000" />
                </div>
                <div class="field" formArrayName="validations">
                  <label>Validations</label>
                  @for (v of validationsArray.controls; track $index; let i = $index) {
                    <div class="validation-row" [formGroupName]="i">
                      <select class="input" formControlName="type" aria-label="Type de validation">
                        @for (t of typesValidation; track t.code) {
                          <option [value]="t.code">{{ t.libelle }}</option>
                        }
                      </select>
                      <input class="input mono" formControlName="parametre"
                             [placeholder]="placeholderPour(v.get('type')?.value)"
                             aria-label="Paramètre" />
                      <input class="input" formControlName="message"
                             placeholder="Message d'erreur (optionnel)" maxlength="500"
                             aria-label="Message d'erreur" />
                      <button type="button" class="btn btn-secondary btn-sm"
                              (click)="retirerValidation(i)" aria-label="Retirer">×</button>
                    </div>
                  }
                  <button type="button" class="btn btn-secondary btn-sm"
                          (click)="ajouterValidation()">+ Validation</button>
                  @if (validationsArray.length === 0) {
                    <div class="hint">Aucune validation. Le champ accepte toutes les valeurs de son type.</div>
                  }
                </div>
              }
              <label class="check"><input type="checkbox" formControlName="estVisible" /> Visible</label>
              <label class="check"><input type="checkbox" formControlName="estEnLigne" /> Affiché dans le formulaire en ligne</label>

              <div class="field">
                <label for="ch-aide">Aide contextuelle</label>
                <textarea id="ch-aide" class="input" rows="2" formControlName="aideContextuelle" maxlength="2000"></textarea>
              </div>

              @if (!enCreation()) {
                <label class="check"><input type="checkbox" formControlName="active" /> Actif</label>
              }
            </div>
          </details>

          <div class="row" style="justify-content:flex-end">
            @if (!enCreation()) {
              <button type="button" class="btn btn-danger btn-sm"
                      [disabled]="lectureSeule() || enCours()"
                      (click)="supprimer.emit()">Supprimer</button>
            }
            <button type="button" class="btn btn-secondary btn-sm" (click)="annuler.emit()">Fermer</button>
            <button type="submit" class="btn btn-primary btn-sm"
                    [disabled]="lectureSeule() || enCours() || champForm.invalid">
              {{ enCours() ? 'Enregistrement…' : 'Enregistrer' }}
            </button>
          </div>
        </form>
      }
    </div>
  `,
  styles: [`
    .panneau-titre { font-size: .95rem; margin: 0 0 4px; }
    .check {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: .87rem;
      cursor: pointer;
    }
    .checkbox-list {
      display: flex;
      flex-direction: column;
      gap: 6px;
      max-height: 220px;
      overflow-y: auto;
      padding: 4px 0;
    }
    .valeurs { border: 1px solid var(--line); border-radius: var(--r-sm); padding: 10px 12px 12px; margin: 0; min-width: 0; }
    .valeurs legend { font-size: .87rem; font-weight: 550; padding: 0 4px; }
    .valeurs .hint { font-size: .87rem; color: var(--muted); margin: 0 0 8px; }
    .valeur { display: flex; gap: 6px; margin-bottom: 6px; }
    .valeur .input { flex: 1; min-width: 0; }
    .plus summary { cursor: pointer; font-size: .87rem; color: var(--primary); font-weight: 550; }
    .plus .stack { margin-top: 12px; }
    .validation-row {
      display: grid;
      grid-template-columns: 1fr auto;
      gap: 6px;
      margin-bottom: 6px;
      align-items: center;
    }
    .validation-row select, .validation-row input {
      min-width: 0;
    }
  `]
})
export class ProprietesPanneauComponent {
  private fb = inject(FormBuilder);

  mode = input.required<PanneauMode>();
  types = input<EditeurTypes | null>(null);
  reglesEscalade = input<RegleEscaladeVue[]>([]);
  typesDocuments = input<TypeDocumentVue[]>([]);
  lectureSeule = input(false);
  enCours = input(false);

  enregistrerOperation = output<SauvegardeOperation>();
  enregistrerChamp = output<SauvegardeChamp>();
  remplacerDocumentsExiges = output<{ operationId: string; typeDocumentIds: string[] }>();
  supprimer = output<void>();
  annuler = output<void>();

  readonly erreur = signal('');

  readonly operationForm = this.fb.group({
    code: this.fb.nonNullable.control('', [Validators.required, Validators.pattern(CODE_PATTERN), Validators.maxLength(50)]),
    libelle: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(255)]),
    description: this.fb.nonNullable.control('', Validators.maxLength(2000)),
    typeOperation: this.fb.nonNullable.control('', Validators.required),
    estObligatoire: this.fb.nonNullable.control(true),
    delaiJours: this.fb.control<number | null>(null, [Validators.min(0), Validators.max(365)]),
    regleEscaladeId: this.fb.control<string | null>(null),
    active: this.fb.nonNullable.control(true)
  });

  readonly champForm = this.fb.group({
    libelle: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(255)]),
    description: this.fb.nonNullable.control('', Validators.maxLength(2000)),
    typeChamp: this.fb.nonNullable.control('', Validators.required),
    options: this.fb.array<FormControl<string>>([]),
    validations: this.fb.array<FormGroup>([]),
    estObligatoire: this.fb.nonNullable.control(false),
    estVisible: this.fb.nonNullable.control(true),
    estEnLigne: this.fb.nonNullable.control(true),
    valeurDefaut: this.fb.nonNullable.control('', Validators.maxLength(2000)),
    aideContextuelle: this.fb.nonNullable.control('', Validators.maxLength(2000)),
    active: this.fb.nonNullable.control(true)
  });

  readonly typesValidation: { code: TypeValidation; libelle: string }[] = [
    { code: 'REGEX',        libelle: 'Expression régulière' },
    { code: 'LONGUEUR_MIN', libelle: 'Longueur minimale' },
    { code: 'LONGUEUR_MAX', libelle: 'Longueur maximale' },
    { code: 'DATE_MIN',     libelle: 'Date minimale' },
    { code: 'DATE_MAX',     libelle: 'Date maximale' },
    { code: 'VALEUR_MIN',   libelle: 'Valeur minimale' },
    { code: 'VALEUR_MAX',   libelle: 'Valeur maximale' }
  ];

  get validationsArray(): FormArray<FormGroup> {
    return this.champForm.controls.validations;
  }

  placeholderPour(type: string | null | undefined): string {
    switch (type) {
      case 'REGEX': return '^[A-Z0-9]{6,20}$';
      case 'LONGUEUR_MIN':
      case 'LONGUEUR_MAX': return '2';
      case 'DATE_MIN':
      case 'DATE_MAX': return 'aujourd\'hui ou 2026-12-31';
      case 'VALEUR_MIN':
      case 'VALEUR_MAX': return '0';
      default: return '';
    }
  }

  ajouterValidation(): void {
    this.validationsArray.push(this.fb.group({
      type: this.fb.nonNullable.control<TypeValidation>('REGEX', Validators.required),
      parametre: this.fb.nonNullable.control('', Validators.maxLength(500)),
      message: this.fb.nonNullable.control('', Validators.maxLength(500))
    }));
  }

  retirerValidation(i: number): void {
    if (i >= 0 && i < this.validationsArray.length) {
      this.validationsArray.removeAt(i);
    }
  }

  constructor() {
    // Passer à une liste ou à des cases à cocher ouvre tout de suite la saisie des valeurs
    this.champForm.controls.typeChamp.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.amorcerOptions());
    effect(() => {
      const m = this.mode();
      untracked(() => this.chargerSelon(m));
    });
  }

  estOperation(): boolean {
    const k = this.mode().kind;
    return k === 'operation' || k === 'nouvelle-operation';
  }

  estChamp(): boolean {
    const k = this.mode().kind;
    return k === 'champ' || k === 'nouveau-champ';
  }

  enCreation(): boolean {
    const k = this.mode().kind;
    return k === 'nouvelle-operation' || k === 'nouveau-champ';
  }

  typesChamp(): TypeOption[] {
    return this.types()?.typesChamp ?? [];
  }

  typesOperation(): TypeOption[] {
    return this.types()?.typesOperation ?? [];
  }

  get typeChampCourant(): string {
    return this.champForm.controls.typeChamp.value;
  }

  get optionsArray(): FormArray<FormControl<string>> {
    return this.champForm.controls.options;
  }


  // ---------------------------------------------------------------- sections liées à l'opération

  estOperationExistante(): boolean {
    return this.mode().kind === 'operation';
  }

  estDocumentExige(typeDocumentId: string): boolean {
    const m = this.mode();
    if (m.kind !== 'operation') { return false; }
    return m.operation.documentsExiges.some(d => d.typeDocumentId === typeDocumentId);
  }

  toggleDocumentExige(typeDocumentId: string): void {
    const m = this.mode();
    if (m.kind !== 'operation' || this.lectureSeule()) { return; }
    const actuel = new Set(m.operation.documentsExiges
      .map(d => d.typeDocumentId).filter((x): x is string => !!x));
    if (actuel.has(typeDocumentId)) { actuel.delete(typeDocumentId); }
    else { actuel.add(typeDocumentId); }
    this.remplacerDocumentsExiges.emit({
      operationId: m.operation.id,
      typeDocumentIds: [...actuel]
    });
  }

  invalide(ctrl: AbstractControl | null): boolean {
    return !!ctrl && ctrl.invalid && (ctrl.touched || ctrl.dirty);
  }

  /** Libellé de l'option — signale les règles désactivées pour que l'admin sache qu'elles ne s'appliquent pas. */
  libelleOptionRegle(r: RegleEscaladeVue): string {
    return r.active ? r.nom : `${r.nom} (désactivée)`;
  }

  avecOptions(): boolean {
    return aDesOptions(this.typeChampCourant);
  }

  ajouterOption(): void {
    this.pousserOption('');
    const i = this.optionsArray.length - 1;
    setTimeout(() => document.getElementById('ch-valeur-' + i)?.focus());
  }

  private pousserOption(valeur: string): void {
    this.optionsArray.push(this.fb.nonNullable.control(valeur, Validators.maxLength(200)));
  }

  private amorcerOptions(): void {
    if (this.avecOptions() && this.optionsArray.length === 0) {
      this.pousserOption('');
      this.pousserOption('');
    }
  }

  retirerOption(i: number): void {
    if (this.optionsArray.length > 1) {
      this.optionsArray.removeAt(i);
    }
  }

  soumettreOperation(): void {
    if (this.lectureSeule() || this.enCours()) {
      return;
    }
    this.operationForm.markAllAsTouched();
    if (this.operationForm.invalid) {
      return;
    }
    this.erreur.set('');
    const v = this.operationForm.getRawValue();
    const description = v.description.trim() || null;
    const delai = v.delaiJours === null || v.delaiJours === undefined || Number.isNaN(v.delaiJours)
      ? null : Math.trunc(v.delaiJours);
    const m = this.mode();

    if (m.kind === 'nouvelle-operation') {
      this.enregistrerOperation.emit({
        id: null,
        payload: {
          code: v.code.trim().toUpperCase(),
          libelle: v.libelle.trim(),
          description,
          typeOperation: v.typeOperation,
          estObligatoire: v.estObligatoire,
          delaiJours: delai,
          regleEscaladeId: v.regleEscaladeId
        }
      });
    } else if (m.kind === 'operation') {
      this.enregistrerOperation.emit({
        id: m.operation.id,
        payload: {
          libelle: v.libelle.trim(),
          description,
          typeOperation: v.typeOperation,
          estObligatoire: v.estObligatoire,
          active: v.active,
          delaiJours: delai,
          regleEscaladeId: v.regleEscaladeId
        }
      });
    }
  }

  soumettreChamp(): void {
    if (this.lectureSeule() || this.enCours()) {
      return;
    }
    this.champForm.markAllAsTouched();
    if (this.champForm.invalid) {
      return;
    }
    const v = this.champForm.getRawValue();
    const typeChamp = v.typeChamp;
    const options = this.avecOptions()
      ? this.optionsArray.controls.map(c => c.value.trim()).filter(x => x.length > 0)
      : null;
    if (options && options.length === 0) {
      this.erreur.set('Saisissez au moins une valeur à proposer.');
      return;
    }
    if (options && new Set(options).size !== options.length) {
      this.erreur.set('Deux valeurs proposées sont identiques.');
      return;
    }
    this.erreur.set('');

    const validations: ValidationRule[] = typeChamp === 'CASES' ? [] : this.validationsArray.controls
      .map(ctrl => {
        const raw = ctrl.getRawValue() as { type: string; parametre: string; message: string };
        return {
          type: raw.type,
          parametre: raw.parametre?.trim() || null,
          message: raw.message?.trim() || null
        };
      })
      .filter(r => !!r.type);

    const base = {
      libelle: v.libelle.trim(),
      description: v.description.trim() || null,
      typeChamp,
      options,
      validations,
      estObligatoire: v.estObligatoire,
      estVisible: v.estVisible,
      estEnLigne: v.estEnLigne,
      valeurDefaut: typeChamp === 'CASES' ? null : v.valeurDefaut.trim() || null,
      aideContextuelle: v.aideContextuelle.trim() || null
    };
    const m = this.mode();

    if (m.kind === 'nouveau-champ') {
      this.enregistrerChamp.emit({
        id: null,
        operationId: m.operationId,
        payload: { ...base, code: '' } // l'éditeur le tire du libellé
      });
    } else if (m.kind === 'champ') {
      this.enregistrerChamp.emit({
        id: m.champ.id,
        operationId: m.operationId,
        payload: { ...base, active: v.active }
      });
    }
  }

  private chargerSelon(m: PanneauMode): void {
    this.erreur.set('');
    if (m.kind === 'operation' || m.kind === 'nouvelle-operation') {
      this.chargerOperation(m);
    } else if (m.kind === 'champ' || m.kind === 'nouveau-champ') {
      this.chargerChamp(m);
    }
  }

  private chargerOperation(m: PanneauMode): void {
    if (m.kind === 'operation') {
      const o: OperationContenu = m.operation;
      this.operationForm.patchValue({
        code: o.code,
        libelle: o.libelle,
        description: o.description ?? '',
        typeOperation: o.typeOperation,
        estObligatoire: o.estObligatoire,
        delaiJours: o.delaiJours,
        regleEscaladeId: o.regleEscaladeId,
        active: o.active
      });
    } else {
      this.operationForm.patchValue({
        code: '',
        libelle: '',
        description: '',
        typeOperation: this.typesOperation()[0]?.code ?? '',
        estObligatoire: true,
        delaiJours: null,
        regleEscaladeId: null,
        active: true
      });
    }
    this.operationForm.markAsPristine();
    this.operationForm.markAsUntouched();
  }

  private chargerChamp(m: PanneauMode): void {
    this.optionsArray.clear({ emitEvent: false });
    this.validationsArray.clear({ emitEvent: false });
    if (m.kind === 'champ') {
      const c: ChampContenu = m.champ;
      this.champForm.patchValue({
        libelle: c.libelle,
        description: c.description ?? '',
        typeChamp: c.typeChamp,
        estObligatoire: c.estObligatoire,
        estVisible: c.estVisible,
        estEnLigne: c.estEnLigne,
        valeurDefaut: c.valeurDefaut ?? '',
        aideContextuelle: c.aideContextuelle ?? '',
        active: c.active
      });
      this.optionsArray.clear({ emitEvent: false });
      for (const o of lireOptions(c.optionsJson)) { this.pousserOption(o); }
      this.amorcerOptions();
      for (const vv of c.validations ?? []) {
        this.validationsArray.push(this.fb.group({
          type: this.fb.nonNullable.control<TypeValidation>((vv.type as TypeValidation) ?? 'REGEX', Validators.required),
          parametre: this.fb.nonNullable.control(vv.parametre ?? '', Validators.maxLength(500)),
          message: this.fb.nonNullable.control(vv.message ?? '', Validators.maxLength(500))
        }), { emitEvent: false });
      }
    } else {
      const typeChamp = this.typesChamp()[0]?.code ?? '';
      this.champForm.patchValue({
        libelle: '',
        description: '',
        typeChamp,
        estObligatoire: false,
        estVisible: true,
        estEnLigne: true,
        valeurDefaut: '',
        aideContextuelle: '',
        active: true
      });
    }
    this.champForm.markAsPristine();
    this.champForm.markAsUntouched();
  }
}
