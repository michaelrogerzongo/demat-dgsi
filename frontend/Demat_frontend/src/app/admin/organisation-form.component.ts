import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AdminOrganisationService } from '../core/services/admin-organisation.service';
import { messageErreur } from '../core/services/admin-procedure.service';

@Component({
  selector: 'app-organisation-form',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <div class="page page-narrow">
      <p style="margin-bottom:14px"><a routerLink="/admin/organisations">← Organisations</a></p>
      <div class="page-head">
        <div>
          <h1>{{ id ? 'Modifier l\\'organisation' : 'Nouvelle organisation' }}</h1>
          <p>Une direction, un ministère ou un service qui gère ses propres procédures.</p>
        </div>
      </div>

      <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="submit()" novalidate>
        @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

        <div class="field">
          <label for="nom">Nom de l'organisation</label>
          <input id="nom" class="input" formControlName="nom" maxlength="255" [attr.aria-invalid]="invalide('nom')" />
          @if (invalide('nom')) { <div class="error">Saisissez le nom de l'organisation.</div> }
        </div>

        <div class="field">
          <label for="parentId">Rattachée à</label>
          <select id="parentId" class="input" formControlName="parentId">
            <option [ngValue]="null">Aucune : organisation principale</option>
            @for (o of optionsParente(); track o.id) {
              <option [ngValue]="o.id">{{ o.libelle }}</option>
            }
          </select>
          <div class="hint">Facultatif. Choisissez une organisation si celle-ci est l'un de ses services.</div>
        </div>

        <div class="row" style="justify-content:flex-end">
          <a class="btn btn-secondary" routerLink="/admin/organisations">Annuler</a>
          <button class="btn btn-primary" type="submit" [disabled]="envoi()">
            {{ envoi() ? 'Enregistrement…' : (id ? 'Enregistrer les modifications' : 'Créer l\\'organisation') }}
          </button>
        </div>
      </form>
    </div>
  `
})
export class OrganisationFormComponent implements OnInit {
  private fb = inject(FormBuilder);
  private admin = inject(AdminOrganisationService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  id: string | null = null;
  envoi = signal(false);
  erreur = signal('');
  optionsParente = signal<{ id: string; libelle: string }[]>([]);

  form = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(255)]],
    parentId: [null as string | null]
  });

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id');
    this.admin.arborescence().subscribe({
      next: list => {
        const opts: { id: string; libelle: string }[] = [];
        const collecter = (orgs: any[], prefixe: string) => {
          for (const o of orgs) {
            if (o.id === this.id) continue;
            opts.push({ id: o.id, libelle: prefixe + o.nom });
            if (o.enfants?.length) collecter(o.enfants, prefixe + o.nom + ' › ');
          }
        };
        collecter(list ?? [], '');
        this.optionsParente.set(opts);
      }
    });
    if (this.id) {
      this.admin.consulter(this.id).subscribe({
        next: o => this.form.patchValue({ nom: o.nom, parentId: o.parentId }),
        error: e => this.erreur.set(messageErreur(e, 'L\'organisation n\'a pas pu être chargée.'))
      });
    }
  }

  invalide(champ: 'nom'): boolean {
    const c = this.form.controls[champ];
    return c.invalid && (c.touched || c.dirty);
  }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    this.envoi.set(true);
    this.erreur.set('');
    const demande = { nom: v.nom.trim(), parentId: v.parentId };
    const appel = this.id
      ? this.admin.modifier(this.id, demande)
      : this.admin.creer(demande);
    appel.subscribe({
      next: () => this.router.navigate(['/admin/organisations']),
      error: e => { this.erreur.set(messageErreur(e, 'L\'enregistrement a échoué.')); this.envoi.set(false); }
    });
  }
}
