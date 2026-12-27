import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { forkJoin, of, switchMap } from 'rxjs';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { AdminOrganisationService } from '../core/services/admin-organisation.service';
import { AdminUtilisateurService } from '../core/services/admin-utilisateur.service';
import { OrganisationVue } from '../core/models/organisation.model';
import { estManagerSur } from './managers';
import { UtilisateurVue } from '../core/models/utilisateur.model';

@Component({
  selector: 'app-procedure-form',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="page page-narrow">
      <p style="margin-bottom:14px"><a routerLink="/admin/procedures">← Procédures</a></p>
      <div class="page-head">
        <div>
          <h1>{{ code ? 'Modifier la procédure' : 'Nouvelle procédure' }}</h1>
          <p>
            @if (code) { Le code ne peut plus être changé. }
            @else { Le code identifie la procédure et ne pourra plus être modifié. }
          </p>
        </div>
      </div>

      <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

        <div class="field">
          <label for="code">Code</label>
          <input id="code" class="input mono" formControlName="code" maxlength="50" autocomplete="off"
                 [attr.aria-invalid]="invalide('code')" />
          <div class="hint">Lettres, chiffres et _ (par exemple CASIER_JUD). Enregistré en majuscules.</div>
          @if (invalide('code')) { <div class="error">Saisissez un code : une lettre au début, puis lettres, chiffres ou _.</div> }
        </div>

        <div class="field">
          <label for="libelle">Libellé</label>
          <input id="libelle" class="input" formControlName="libelle" maxlength="255" [attr.aria-invalid]="invalide('libelle')" />
          @if (invalide('libelle')) { <div class="error">Saisissez le libellé de la procédure.</div> }
        </div>

        <div class="field">
          <label for="description">Description</label>
          <textarea id="description" class="input" rows="4" formControlName="description" maxlength="2000"></textarea>
          <div class="hint">Ce que le citoyen doit savoir avant de commencer. Facultatif.</div>
        </div>

        <div class="field">
          <label for="org">Organisation</label>
          <select id="org" class="input" formControlName="organisationId" [attr.aria-invalid]="invalide('organisationId')">
            <option value="">Choisissez une organisation</option>
            @for (o of organisations(); track o.id) { <option [value]="o.id">{{ o.nom }}</option> }
          </select>
          @if (invalide('organisationId')) { <div class="error">Choisissez une organisation.</div> }
        </div>

        @if (nomme()) {
          <div class="field">
            <label for="resp">Manager de procédure</label>
            <select id="resp" class="input" formControlName="responsableId">
              <option value="">À nommer plus tard</option>
              @for (u of managers(); track u.id) { <option [value]="u.id">{{ u.nom }}</option> }
            </select>
            @if (organisationChoisie() && managers().length === 0) {
              <div class="hint">Personne n'a encore le rôle de manager dans cette organisation. Donnez-le depuis la fiche d'un <a routerLink="/admin/utilisateurs">utilisateur</a>.</div>
            } @else {
              <div class="hint">Seules les personnes qui ont le rôle de manager apparaissent ici. Le manager configure les opérations, affecte les agents et publie la procédure.</div>
            }
          </div>
        }

        @if (!code) { <p class="muted">La procédure sera créée en brouillon, avec sa version 0. Les citoyens la verront après sa publication.</p> }

        <div class="row" style="justify-content:flex-end">
          <a class="btn btn-secondary" routerLink="/admin/procedures">Annuler</a>
          <button class="btn btn-primary" type="submit" [disabled]="envoi()">
            {{ envoi() ? 'Enregistrement…' : (code ? 'Enregistrer les modifications' : 'Créer la procédure') }}
          </button>
        </div>
      </form>
    </div>
  `
})
export class ProcedureFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private admin = inject(AdminProcedureService);
  private adminOrg = inject(AdminOrganisationService);
  private adminUser = inject(AdminUtilisateurService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  code: string | null = null;
  private responsableActuel: string | null = null;
  organisationChoisie = signal('');
  /** Ceux qui ont le rôle de manager dans l'organisation choisie. */
  managers = computed(() => this.agents().filter(u =>
    estManagerSur(u, this.organisationChoisie(), this.organisations())));
  private rattachementSeul = false;
  nomme = signal(false);
  envoi = signal(false);
  erreur = signal('');
  organisations = signal<OrganisationVue[]>([]);
  agents = signal<UtilisateurVue[]>([]);

  form = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.maxLength(50), Validators.pattern(/^[A-Za-z][A-Za-z0-9_]*$/)]],
    libelle: ['', [Validators.required, Validators.maxLength(255)]],
    description: ['', Validators.maxLength(2000)],
    organisationId: ['', Validators.required],
    responsableId: ['']
  });

  ngOnInit(): void {
    this.code = this.route.snapshot.paramMap.get('code');
    if (this.code) this.form.controls.code.disable();
    this.form.controls.organisationId.valueChanges.subscribe(id => {
      this.organisationChoisie.set(id);
      const choisi = this.form.controls.responsableId.value;
      if (choisi && !this.managers().some(u => u.id === choisi)) this.form.controls.responsableId.setValue('');
    });
    forkJoin({
      procedure: this.code ? this.admin.consulter(this.code) : of(null),
      orgs: this.adminOrg.arborescence(),
      users: this.adminUser.lister('AGENT')
    }).subscribe({
      next: ({ procedure: p, orgs, users }) => {
        const plat = aplatirOrganisations(orgs).filter(o => o.active);
        this.organisations.set(plat);
        this.agents.set(users.filter(u => u.actif));
        this.nomme.set(p ? !!p.organisationId && p.administrable === true : true);
        this.responsableActuel = p?.responsableId ?? null;
        this.form.patchValue(p
          ? { code: p.code, libelle: p.libelle, description: p.description ?? '',
              organisationId: p.organisationId ?? '', responsableId: p.responsableId ?? '' }
          : { organisationId: plat.length === 1 ? plat[0].id : '' });
        // Le super administrateur rattache la procédure ; le reste revient à l'administrateur de l'organisation.
        this.rattachementSeul = p?.administrable === true && !p.organisationId;
      },
      error: e => this.erreur.set(messageErreur(e, 'Le formulaire n\'a pas pu être chargé.'))
    });
  }

  invalide(champ: 'code' | 'libelle' | 'organisationId'): boolean {
    const c = this.form.controls[champ];
    return c.invalid && (c.touched || c.dirty);
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const description = v.description.trim() || null;
    this.envoi.set(true);
    this.erreur.set('');
    const onError = (e: unknown) => {
      this.erreur.set(messageErreur(e, 'La procédure n\'a pas pu être enregistrée.'));
      this.envoi.set(false);
    };
    const code = this.code;
    const enregistree = code
      ? this.admin.modifier(code, { libelle: v.libelle.trim(), description })
      : this.admin.creer({ code: v.code.trim(), libelle: v.libelle.trim(), description, active: true, organisationId: v.organisationId });
    enregistree.pipe(switchMap(p => {
      // Création ratée à mi-chemin : on reste sur la procédure créée, sans la recréer.
      this.code = p.code;
      const responsableId = v.responsableId || null;
      return p.organisationId === v.organisationId && responsableId === this.responsableActuel ? of(null)
        : this.admin.remplacerOrganisationResponsable(p.code, { organisationId: v.organisationId, responsableId });
    })).subscribe({
      next: () => this.router.navigate([this.rattachementSeul ? '/dashboard' : '/admin/procedures']),
      error: onError
    });
  }
}


/** Aplatit la hiérarchie d'organisations en liste ordonnée (parent puis enfants). */
function aplatirOrganisations(arbre: OrganisationVue[]): OrganisationVue[] {
  const out: OrganisationVue[] = [];
  const parcourir = (noeuds: OrganisationVue[]) => {
    for (const n of noeuds) {
      out.push(n);
      if (n.enfants && n.enfants.length) parcourir(n.enfants);
    }
  };
  parcourir(arbre);
  return out;
}
