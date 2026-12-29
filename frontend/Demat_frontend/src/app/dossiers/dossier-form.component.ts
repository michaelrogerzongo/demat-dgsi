import { Component, computed, ElementRef, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, FormControl, FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossierService } from '../core/services/dossier.service';
import { ProfilService } from '../core/services/profil.service';
import { ChampsFormulaireComponent } from '../shared/champs-formulaire.component';
import { aideUtile, lisible } from '../shared/disposition';
import { TitreBlocComponent } from '../shared/titre-bloc.component';
import { lireOptions } from './correction';
import { ChampDto, ProcedureDto } from '../core/models/catalogue.model';

@Component({
  selector: 'app-dossier-form',
  imports: [ReactiveFormsModule, RouterLink, ChampsFormulaireComponent, TitreBlocComponent],
  template: `
    <div class="page page-formulaire">
      <a class="back" routerLink="/dossiers">← Mes dossiers</a>
      <div class="page-head">
        <div>
          <h1>Nouvelle demande</h1>
          <p>Choisissez la démarche et renseignez les informations demandées.</p>
        </div>
      </div>

      <form class="card" [formGroup]="form" (ngSubmit)="verifier()" novalidate>
        <section class="bloc choix">
          @if (erreur()) { <div class="alert alert-error section" role="alert">{{ erreur() }}</div> }
          <div class="demarche">
          <span class="embleme" aria-hidden="true"><svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h5" /></svg></span>
          <div class="field">
            <label for="procedure">Démarche<span class="req" title="obligatoire"> *</span></label>
            <select id="procedure" class="input" formControlName="procedure">
              <option value="">Choisissez une démarche</option>
              @for (p of procedures(); track p.id) {
                <option [value]="p.code">{{ p.libelle }}</option>
              }
            </select>
            @if (form.controls.procedure.touched && form.controls.procedure.invalid) { <div class="error">Choisissez une démarche.</div> }
            @if (choisie()?.organisationNom; as organisation) { <div class="hint">Délivrée par : <strong>{{ organisation }}</strong></div> }
          </div>
          </div>
        </section>

        <section class="bloc">
          <h2 appTitre="personne" [fini]="avancement().coordonnees">Vos coordonnées</h2>
          <div class="paire">
            <div class="field">
              <label for="nom">Nom complet<span class="req" title="obligatoire"> *</span></label>
              <input id="nom" class="input" formControlName="nom" autocomplete="name" />
              @if (form.controls.nom.touched && form.controls.nom.invalid) { <div class="error">Ce champ est obligatoire.</div> }
            </div>
            <div class="field">
              <label for="email">Adresse e-mail<span class="req" title="obligatoire"> *</span></label>
              <input id="email" class="input" type="email" formControlName="email" autocomplete="email" />
              <div class="hint">Vous recevrez un message à chaque changement d'état.</div>
              @if (form.controls.email.touched && form.controls.email.invalid) { <div class="error">Indiquez une adresse e-mail valide.</div> }
            </div>
          </div>
        </section>

        @if (chargementChamps()) {
          <section class="bloc empty">Chargement du formulaire…</section>
        } @else {
          @if (saisies().length) {
            <section class="bloc">
              <h2 appTitre="saisie" [fini]="avancement().informations">Informations à renseigner</h2>
              <app-champs-formulaire [champs]="saisies()" [groupe]="champsGroup" />
            </section>
          }
          @if (pieces().length) {
            <section class="bloc">
              <h2 appTitre="pieces">Pièces à préparer</h2>
              <p class="muted">Vous les ajouterez à l'étape suivante, sur la page de votre dossier.</p>
              <ul class="pieces">
                @for (c of pieces(); track c.id) {
                  <li>
                    <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6" /></svg>
                    <div><strong>{{ lisible(c.libelle) }}</strong>@if (aide(c); as a) { <div class="faint">{{ a }}</div> }</div>
                    <span class="badge" [class]="c.estObligatoire ? 'badge badge-warning' : 'badge badge-neutral'">{{ c.estObligatoire ? 'Obligatoire' : 'Facultatif' }}</span>
                  </li>
                }
              </ul>
            </section>
          }
        }

        <div class="pied">
          <div class="avancement">
            <span><strong>{{ avancement().remplis }} sur {{ avancement().total }}</strong> champs obligatoires <span class="req">*</span> remplis</span>
            <span class="jauge" aria-hidden="true"><i [style.width.%]="100 * avancement().remplis / avancement().total"></i></span>
          </div>
          <a class="btn btn-secondary" routerLink="/dossiers">Annuler</a>
          <button class="btn btn-primary" type="submit" [disabled]="envoi() || chargementChamps()">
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
    .page-formulaire { max-width: 900px; }
    .bloc { padding: 20px 28px 22px; }
    .bloc + .bloc { border-top: 1px solid var(--line); }
    form.card { border-top: 4px solid var(--primary); box-shadow: 0 1px 2px rgba(0,38,0,.05), 0 10px 28px rgba(0,38,0,.07); }
    .choix { background: var(--primary-soft); border-radius: 6px 6px 0 0; }
    .demarche { display: flex; align-items: flex-start; gap: 16px; }
    .demarche .field { flex: 1; min-width: 0; }
    .embleme { display: grid; place-items: center; flex: none; width: 52px; height: 52px; margin-top: 3px; border-radius: var(--r-md); background: var(--primary); color: #fff; }
    .bloc h2 + .muted { margin: -6px 0 12px; }
    .paire { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr)); gap: 16px 20px; }
    .pieces { list-style: none; margin: 0; padding: 0; border: 1px solid var(--line); border-radius: var(--r-md); }
    .pieces li { display: flex; align-items: center; gap: 14px; padding: 9px 14px; }
    .pieces li + li { border-top: 1px solid var(--line); }
    .pieces li > div { flex: 1; min-width: 0; overflow-wrap: anywhere; }
    .pieces svg { flex: none; color: var(--primary); }
    .pied { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 12px; padding: 14px 28px; border-top: 1px solid var(--line); background: var(--sunken); border-radius: 0 0 var(--r-md) var(--r-md); position: sticky; bottom: 0; z-index: 1; }
    .avancement { margin-right: auto; display: grid; gap: 6px; font-size: .87rem; color: var(--muted); }
    .avancement strong { color: var(--ink); }
    .jauge { display: block; height: 6px; border-radius: 3px; background: var(--line); overflow: hidden; }
    .jauge i { display: block; height: 100%; border-radius: 3px; background: var(--primary); transition: width 200ms ease; }
    @media (max-width: 720px) {
      .bloc { padding: 16px 16px 18px; }
      .embleme { display: none; }
      /* Avec le clavier ouvert, un pied fixe cacherait le champ en cours. */
      .pied { padding: 14px 16px; position: static; }
      .avancement { flex-basis: 100%; }
      .pied .btn-primary { flex: 1; }
    }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0,38,0,.6); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 16px; }
    .modal { background: var(--surface); border-radius: var(--r-md); max-width: 680px; width: 100%; max-height: 90vh; display: flex; flex-direction: column; overflow: hidden; box-shadow: 0 20px 60px rgba(0,0,0,.3); }
    .modal-head { padding: 20px 24px 12px; border-bottom: 1px solid var(--line); }
    .modal-head h2 { margin: 0 0 4px; }
    .modal-head p { margin: 0; font-size: .95rem; }
    .modal-body { padding: 16px 24px; overflow-y: auto; flex: 1; }
    .recap-row { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid var(--line); gap: 12px; }
    .recap-row:last-child { border-bottom: none; }
    .recap-label { color: var(--muted); font-weight: 500; }
    .recap-value { text-align: right; word-break: break-word; white-space: pre-line; }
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
  private profil = inject(ProfilService);
  private page = inject<ElementRef<HTMLElement>>(ElementRef);

  protected lisible = lisible;
  protected aide = aideUtile;

  procedures = signal<ProcedureDto[]>([]);
  champs = signal<ChampDto[]>([]);
  /** Les fichiers se joignent après la création du dossier : ils sont annoncés à part. */
  saisies = computed(() => this.champs().filter(c => c.typeChamp !== 'FICHIER'));
  pieces = computed(() => this.champs().filter(c => c.typeChamp === 'FICHIER'));
  chargementChamps = signal(false);
  envoi = signal(false);
  erreur = signal('');
  operationId = signal<string | null>(null);
  recap = signal<{ code: string; libelle: string; valeur: string }[] | null>(null);

  champsGroup = new FormGroup({});

  protected choisie = computed(() => { this.saisie(); return this.procedures().find(p => p.code === this.form.controls.procedure.value); });

  /** Change à chaque saisie : les formulaires réactifs ne sont pas des signaux. */
  private saisie = signal(0);
  protected avancement = computed(() => {
    this.saisie();
    const { procedure, nom, email } = this.form.controls;
    // Une case oui / non a toujours une réponse : elle n'est pas comptée.
    const requis = this.saisies().filter(c => c.estObligatoire && c.typeChamp !== 'BOOLEAN').map(c => this.champsGroup.get(c.code));
    const coordonnees = [nom, email].filter(c => c.valid).length;
    const informations = requis.filter(c => c?.valid).length;
    return {
      remplis: (procedure.valid ? 1 : 0) + coordonnees + informations,
      total: 3 + requis.length,
      coordonnees: coordonnees === 2,
      informations: requis.length > 0 && informations === requis.length && this.champsGroup.valid
    };
  });

  form = this.fb.nonNullable.group({
    procedure: ['', Validators.required],
    nom: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]]
  });

  ngOnInit(): void {
    this.form.valueChanges.subscribe(() => this.saisie.update(n => n + 1));
    const u = this.auth.user();
    const initialProcedure = this.route.snapshot.queryParamMap.get('procedure') ?? '';
    this.form.patchValue({
      nom: this.auth.displayName(),
      email: u?.email ?? '',
      procedure: initialProcedure
    });

    // Le vrai nom de la personne remplace l'identifiant de connexion, sauf si elle a déjà écrit.
    this.profil.charger().subscribe(() => {
      const nom = this.profil.moi()?.nom;
      if (nom && this.form.controls.nom.pristine) this.form.controls.nom.setValue(nom);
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
        : c.typeChamp === 'CASES' ? []
        // L'adresse du compte est proposée au lieu d'être redemandée
        : c.valeurDefaut || (c.typeChamp === 'EMAIL' ? this.auth.user()?.email ?? '' : '');
      group[c.code] = new FormControl(initial, validators);
    }
    this.champsGroup = new FormGroup(group);
    this.champsGroup.valueChanges.subscribe(() => this.saisie.update(n => n + 1));
    this.saisie.update(n => n + 1);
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
      setTimeout(() => this.page.nativeElement.querySelector<HTMLElement>('.input.ng-invalid, app-cases-a-cocher.ng-invalid input')?.focus());
      return;
    }
    const valeurs = this.collecterValeurs();
    const recap: { code: string; libelle: string; valeur: string }[] = [];
    for (const c of this.champs()) {
      if (c.typeChamp === 'FICHIER') continue;
      recap.push({
        code: c.code,
        libelle: lisible(c.libelle),
        valeur: c.typeChamp === 'CASES' ? lireOptions(valeurs[c.code] ?? null).map(lisible).join(', ')
          : c.typeChamp === 'LISTE' ? lisible(valeurs[c.code] ?? '')
          : c.typeChamp === 'DATE' ? (valeurs[c.code] ?? '').split('-').reverse().join('/')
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
