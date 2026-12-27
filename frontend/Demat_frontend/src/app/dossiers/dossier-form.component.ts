import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, FormControl, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossierService } from '../core/services/dossier.service';
import { CasesACocherComponent } from '../shared/cases-a-cocher.component';
import { ChampDto, ProcedureDto } from '../core/models/catalogue.model';

@Component({
  selector: 'app-dossier-form',
  imports: [ReactiveFormsModule, RouterLink, CasesACocherComponent],
  template: `
    <div class="page page-narrow">
      <a class="back" routerLink="/dossiers">← Mes dossiers</a>
      <div class="page-head">
        <div>
          <h1>Nouvelle demande</h1>
          <p>Choisissez la démarche et renseignez les informations demandées.</p>
        </div>
      </div>

      <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="verifier()" novalidate>
        @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

        <div class="field">
          <label for="procedure">Démarche</label>
          <select id="procedure" class="input" formControlName="procedure">
            <option value="">Choisissez une démarche</option>
            @for (p of procedures(); track p.id) {
              <option [value]="p.code">{{ p.libelle }}</option>
            }
          </select>
        </div>

        <div class="field">
          <label for="nom">Nom complet</label>
          <input id="nom" class="input" formControlName="nom" autocomplete="name" />
        </div>

        <div class="field">
          <label for="email">Adresse e-mail</label>
          <input id="email" class="input" type="email" formControlName="email" autocomplete="email" />
          <div class="hint">Vous recevrez un message à chaque changement d'état.</div>
        </div>

        @if (chargementChamps()) {
          <div class="empty">Chargement du formulaire…</div>
        } @else if (champs().length > 0) {
          <div class="panel">
            <h2 style="margin-bottom:14px">Informations à renseigner</h2>
            <div [formGroup]="champsGroup" class="stack">
              @for (c of champs(); track c.id) {
                <div class="field">
                  <label [for]="'champ-' + c.code">
                    {{ c.libelle }}
                    @if (c.estObligatoire) { <span class="req" title="obligatoire"> *</span> }
                  </label>

                  @switch (c.typeChamp) {
                    @case ('TEXTE') { <input [id]="'champ-' + c.code" class="input" type="text" [formControlName]="c.code" /> }
                    @case ('EMAIL') { <input [id]="'champ-' + c.code" class="input" type="email" [formControlName]="c.code" /> }
                    @case ('TELEPHONE') { <input [id]="'champ-' + c.code" class="input" type="tel" [formControlName]="c.code" /> }
                    @case ('DATE') { <input [id]="'champ-' + c.code" class="input" type="date" [formControlName]="c.code" /> }
                    @case ('NOMBRE') { <input [id]="'champ-' + c.code" class="input" type="number" [formControlName]="c.code" /> }
                    @case ('MONTANT') { <input [id]="'champ-' + c.code" class="input" type="number" step="0.01" [formControlName]="c.code" /> }
                    @case ('BOOLEAN') {
                      <label class="row" style="gap:8px;align-items:center">
                        <input [id]="'champ-' + c.code" type="checkbox" [formControlName]="c.code" />
                        <span>Cocher si applicable</span>
                      </label>
                    }
                    @case ('CASES') {
                      <app-cases-a-cocher [id]="'champ-' + c.code" [options]="parseOptions(c.optionsJson)" [etiquette]="c.libelle" [formControlName]="c.code" />
                    }
                    @case ('LISTE') {
                      <select [id]="'champ-' + c.code" class="input" [formControlName]="c.code">
                        <option value="">— Choisir —</option>
                        @for (opt of parseOptions(c.optionsJson); track opt) {
                          <option [value]="opt">{{ opt }}</option>
                        }
                      </select>
                    }
                    @case ('FICHIER') {
                      <div class="alert alert-info" style="margin:0">
                        Ce champ sera à ajouter après la création du dossier.
                      </div>
                    }
                    @default { <input [id]="'champ-' + c.code" class="input" type="text" [formControlName]="c.code" /> }
                  }

                  @if (c.aideContextuelle) { <div class="hint">{{ c.aideContextuelle }}</div> }
                  @if (estInvalide(c.code)) {
                    <div class="error">
                      @if (champsGroup.get(c.code)?.errors?.['required']) { Ce champ est obligatoire. }
                      @else if (champsGroup.get(c.code)?.errors?.['pattern']) {
                        {{ c.validationMessage ?? 'Format invalide.' }}
                      }
                    </div>
                  }
                </div>
              }
            </div>
          </div>
        }

        <div class="row" style="justify-content:flex-end">
          <a class="btn btn-secondary" routerLink="/dossiers">Annuler</a>
          <button class="btn btn-primary" type="submit" [disabled]="envoi()">
            {{ envoi() ? 'Vérification…' : 'Vérifier et créer' }}
          </button>
        </div>
      </form>

      @if (recap()) {
        <div class="modal-backdrop" (click)="annulerRecap()">
          <div class="modal" role="dialog" aria-modal="true" aria-label="Confirmez votre demande" (click)="$event.stopPropagation()">
            <div class="modal-head">
              <h2>Confirmez votre demande</h2>
              <p class="muted">Vérifiez les informations avant de créer le dossier.</p>
            </div>
            <div class="modal-body">
              @for (r of recap()!; track r.code) {
                <div class="recap-row">
                  <span class="recap-label">{{ r.libelle }}</span>
                  <span class="recap-value">{{ r.valeur || '—' }}</span>
                </div>
              }
            </div>
            <div class="modal-foot">
              <button class="btn btn-secondary" type="button" (click)="annulerRecap()">Corriger</button>
              <button class="btn btn-primary" type="button" [disabled]="envoi()" (click)="confirmer()">
                {{ envoi() ? 'Création…' : 'Confirmer et créer' }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0,38,0,.6); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 16px; }
    .modal { background: var(--surface); border-radius: var(--r-md); max-width: 520px; width: 100%; max-height: 90vh; display: flex; flex-direction: column; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,.3); }
    .modal-head { padding: 20px 24px 12px; border-bottom: 1px solid var(--line); }
    .modal-head h2 { margin: 0 0 4px; }
    .modal-head p { margin: 0; font-size: .9rem; }
    .modal-body { padding: 16px 24px; overflow-y: auto; flex: 1; }
    .recap-row { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid var(--line); gap: 12px; }
    .recap-row:last-child { border-bottom: none; }
    .recap-label { color: var(--muted); font-weight: 500; }
    .recap-value { text-align: right; word-break: break-word; }
    .modal-foot { padding: 12px 24px 20px; display: flex; justify-content: flex-end; gap: 10px; }
  `]
})
export class DossierFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private auth = inject(AuthService);
  private catalogue = inject(CatalogueService);
  private dossiers = inject(DossierService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  procedures = signal<ProcedureDto[]>([]);
  champs = signal<ChampDto[]>([]);
  chargementChamps = signal(false);
  envoi = signal(false);
  erreur = signal('');
  operationId = signal<string | null>(null);
  recap = signal<{ code: string; libelle: string; valeur: string }[] | null>(null);

  champsGroup = new FormGroup({});

  form = this.fb.nonNullable.group({
    procedure: ['', Validators.required],
    nom: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]]
  });

  ngOnInit(): void {
    const u = this.auth.user();
    const initialProcedure = this.route.snapshot.queryParamMap.get('procedure') ?? '';
    this.form.patchValue({
      nom: this.auth.displayName(),
      email: u?.email ?? '',
      procedure: initialProcedure
    });

    this.form.controls.procedure.valueChanges.subscribe(code => {
      if (code) this.chargerChamps(code);
      else { this.champs.set([]); this.operationId.set(null); this.champsGroup = new FormGroup({}); }
    });

    if (initialProcedure) this.chargerChamps(initialProcedure);

    this.catalogue.getProcedures().subscribe({
      next: data => this.procedures.set((data ?? []).filter(p => p.active)),
      error: () => this.erreur.set('Le catalogue n\'a pas pu être chargé.')
    });
  }

  parseOptions(json: string | null): string[] {
    if (!json) return [];
    try {
      const parsed = JSON.parse(json);
      return Array.isArray(parsed) ? parsed.map(String) : [];
    } catch { return []; }
  }

  estInvalide(code: string): boolean {
    const c = this.champsGroup.get(code);
    return !!c && c.invalid && (c.touched || c.dirty);
  }

  private chargerChamps(procedureCode: string): void {
    this.chargementChamps.set(true);
    this.champs.set([]);
    this.operationId.set(null);

    this.catalogue.getVersions(procedureCode).subscribe({
      next: versions => {
        const active = (versions ?? []).filter(v => v.active).pop();
        if (!active) { this.chargementChamps.set(false); return; }
        this.catalogue.getOperations(procedureCode, active.versionNumero).subscribe({
          next: operations => {
            const saisie = (operations ?? []).find(o => o.typeOperation === 'SAISIE');
            if (!saisie) { this.chargementChamps.set(false); return; }
            this.catalogue.getChamps(procedureCode, active.versionNumero).subscribe({
              next: allChamps => {
                const filtres = (allChamps ?? [])
                  .filter(c => c.operationId === saisie.id && c.estEnLigne && c.active)
                  .sort((a, b) => a.ordre - b.ordre);
                this.champs.set(filtres);
                this.operationId.set(saisie.id);
                this.construireFormulaireChamps(filtres);
                this.chargementChamps.set(false);
              },
              error: () => this.chargementChamps.set(false)
            });
          },
          error: () => this.chargementChamps.set(false)
        });
      },
      error: () => this.chargementChamps.set(false)
    });
  }

  private construireFormulaireChamps(champs: ChampDto[]): void {
    const group: Record<string, FormControl> = {};
    for (const c of champs) {
      if (c.typeChamp === 'FICHIER') continue;
      const validators: ValidatorFn[] = [];
      if (c.estObligatoire) validators.push(Validators.required);
      if (c.validationRegex && c.typeChamp !== 'CASES') {
        try { validators.push(Validators.pattern(new RegExp(c.validationRegex))); } catch { /* ignore */ }
      }
      const initial: string | boolean | string[] = c.typeChamp === 'BOOLEAN' ? false
        : c.typeChamp === 'CASES' ? [] : (c.valeurDefaut ?? '');
      group[c.code] = new FormControl(initial, validators);
    }
    this.champsGroup = new FormGroup(group);
  }

  private collecterValeurs(): Record<string, string> {
    const valeurs: Record<string, string> = {};
    const raw = this.champsGroup.getRawValue() as Record<string, unknown>;
    for (const [code, val] of Object.entries(raw)) {
      if (val === null || val === undefined) continue;
      if (typeof val === 'boolean') { valeurs[code] = String(val); continue; }
      if (Array.isArray(val)) { if (val.length > 0) valeurs[code] = JSON.stringify(val); continue; }
      const s = String(val).trim();
      if (s !== '') valeurs[code] = s;
    }
    return valeurs;
  }

  verifier(): void {
    if (this.form.invalid || this.champsGroup.invalid) {
      this.form.markAllAsTouched();
      this.champsGroup.markAllAsTouched();
      return;
    }
    const valeurs = this.collecterValeurs();
    const recap: { code: string; libelle: string; valeur: string }[] = [];
    for (const c of this.champs()) {
      if (c.typeChamp === 'FICHIER') continue;
      recap.push({
        code: c.code,
        libelle: c.libelle,
        valeur: c.typeChamp === 'CASES' ? this.parseOptions(valeurs[c.code] ?? null).join(', ')
          : c.typeChamp === 'BOOLEAN' ? (valeurs[c.code] === 'true' ? 'Oui' : 'Non') : (valeurs[c.code] ?? '')
      });
    }
    this.recap.set(recap);
  }

  annulerRecap(): void {
    this.recap.set(null);
  }

  confirmer(): void {
    // AuthService.user() peut etre null si le signal n'a pas encore ete peuple
    // (meme probleme que session 19 : actions() bloquait avec user() null).
    // On echoue proprement plutot que `user()!.id` qui leverait un TypeError
    // silencieux (le modal resterait ouvert sans erreur, le test E2E timeout).
    const u = this.auth.user();
    if (!u) {
      this.echec('Session utilisateur indisponible. Reconnectez-vous.');
      return;
    }

    const { procedure, nom, email } = this.form.getRawValue();
    this.envoi.set(true);
    this.erreur.set('');

    this.catalogue.getVersions(procedure).subscribe({
      next: versions => {
        const active = (versions ?? []).filter(v => v.active).pop();
        if (!active) { this.echec('Cette démarche n\'a pas de version en vigueur.'); return; }

        this.dossiers.creer({
          procedureVersionId: active.id,
          usagerId: u.id,
          usagerNom: nom.trim(),
          usagerEmail: email.trim()
        }).subscribe({
          next: dossier => {
            if (!dossier || !dossier.reference) { this.echec('Réponse incomplète du serveur.'); return; }
            const valeurs = this.collecterValeurs();
            const opId = this.operationId();
            if (!opId || Object.keys(valeurs).length === 0) {
              this.router.navigate(['/dossiers', dossier.reference]);
              return;
            }
            this.dossiers.sauvegarderChamps(dossier.id, opId, valeurs, false).subscribe({
              next: () => this.router.navigate(['/dossiers', dossier.reference]),
              error: e => this.echec('Les informations n\'ont pas pu être enregistrées : '
                        + (e?.error?.message ?? 'erreur serveur'))
            });
          },
          error: () => this.echec('Le dossier n\'a pas pu être créé.')
        });
      },
      error: () => this.echec('Le catalogue n\'a pas pu être chargé.')
    });
  }

  private echec(message: string): void {
    this.erreur.set(message);
    this.envoi.set(false);
    this.recap.set(null);
  }
}
