import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminReferentielService } from '../../core/services/admin-referentiel.service';
import { messageErreur } from '../../core/services/admin-procedure.service';
import { TypeOperationVue } from '../../core/models/referentiel.model';

interface Edition {
  kind: 'creation' | 'edition';
  item?: TypeOperationVue;
}

const CODE_PATTERN = /^[A-Za-z][A-Za-z0-9_]*$/;

@Component({
  selector: 'app-types-operations-admin',
  imports: [ReactiveFormsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Types d'opérations</h1>
          <p>Référentiel commun aux opérations. Un type désactivé n'apparaît plus dans la palette de l'éditeur.</p>
        </div>
        <button class="btn btn-primary" type="button" (click)="ouvrirCreation()">Nouveau type</button>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      @if (edition()) {
        <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="soumettre()" novalidate
              style="margin-bottom:18px">
          <h2 style="margin:0;font-size:.95rem">
            {{ estCreation() ? 'Nouveau type d\\'opération' : 'Modifier le type' }}
          </h2>

          @if (estCreation()) {
            <div class="field">
              <label for="to-code">Code</label>
              <input id="to-code" class="input mono" formControlName="code" maxlength="50" autocomplete="off" />
              <div class="hint">Lettres, chiffres et _, commençant par une lettre. Non modifiable ensuite.</div>
              @if (invalide('code')) { <div class="error">Code invalide.</div> }
            </div>
          }

          <div class="field">
            <label for="to-nom">Nom</label>
            <input id="to-nom" class="input" formControlName="nom" maxlength="255" />
            @if (invalide('nom')) { <div class="error">Nom obligatoire.</div> }
          </div>

          @if (estEdition()) {
            <label class="check">
              <input type="checkbox" formControlName="active" /> Actif
            </label>
          }

          <div class="row" style="justify-content:flex-end">
            <button type="button" class="btn btn-secondary btn-sm" (click)="fermer()">Fermer</button>
            <button type="submit" class="btn btn-primary btn-sm"
                    [disabled]="enCours() || form.invalid">
              {{ enCours() ? 'Enregistrement…' : 'Enregistrer' }}
            </button>
          </div>
        </form>
      }

      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>Code</th>
                  <th>Nom</th>
                  <th>État</th>
                  <th class="right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (t of types(); track t.code) {
                  <tr>
                    <td class="mono">{{ t.code }}</td>
                    <td>{{ t.nom }}</td>
                    <td>
                      <span class="badge" [class]="t.active ? 'badge badge-success' : 'badge badge-neutral'">
                        {{ t.active ? 'Actif' : 'Inactif' }}
                      </span>
                    </td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        <button class="btn btn-secondary btn-sm" type="button"
                                [disabled]="enCours()" (click)="ouvrirEdition(t)">Modifier</button>
                        <button class="btn btn-sm"
                                [class]="t.active ? 'btn btn-danger btn-sm' : 'btn btn-secondary btn-sm'"
                                type="button" [disabled]="enCours()" (click)="basculerActif(t)">
                          {{ t.active ? 'Désactiver' : 'Réactiver' }}
                        </button>
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="4"><div class="empty">Aucun type. Créez le premier avec « Nouveau type ».</div></td></tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .check { display: flex; align-items: center; gap: 8px; font-size: .87rem; cursor: pointer; }
  `]
})
export class TypesOperationsAdminComponent implements OnInit {
  private admin = inject(AdminReferentielService);
  private fb = inject(FormBuilder);

  types = signal<TypeOperationVue[]>([]);
  edition = signal<Edition | null>(null);
  enCours = signal(false);
  erreur = signal('');
  message = signal('');
  erreurAction = signal('');

  form = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(CODE_PATTERN), Validators.maxLength(50)]],
    nom: ['', [Validators.required, Validators.maxLength(255)]],
    active: [true]
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.admin.listerTypesOperations().subscribe({
      next: data => { this.types.set(data ?? []); this.erreur.set(''); },
      error: e => this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.'))
    });
  }

  ouvrirCreation(): void {
    this.form.reset({ code: '', nom: '', active: true });
    this.edition.set({ kind: 'creation' });
    this.erreurAction.set('');
    this.message.set('');
  }

  ouvrirEdition(item: TypeOperationVue): void {
    this.form.reset({ code: item.code, nom: item.nom, active: item.active });
    this.edition.set({ kind: 'edition', item });
    this.erreurAction.set('');
    this.message.set('');
  }

  fermer(): void {
    this.edition.set(null);
    this.erreurAction.set('');
  }

  estCreation(): boolean {
    return this.edition()?.kind === 'creation';
  }

  estEdition(): boolean {
    return this.edition()?.kind === 'edition';
  }

  invalide(champ: 'code' | 'nom'): boolean {
    const c = this.form.controls[champ];
    return c.invalid && (c.touched || c.dirty);
  }

  soumettre(): void {
    const e = this.edition();
    if (!e) { return; }
    this.form.markAllAsTouched();
    if (this.form.invalid) { return; }

    const v = this.form.getRawValue();
    this.enCours.set(true);
    this.erreurAction.set('');
    this.message.set('');

    const appel = e.kind === 'creation'
      ? this.admin.creerTypeOperation({ code: v.code.trim().toUpperCase(), nom: v.nom.trim() })
      : this.admin.modifierTypeOperation(e.item!.code, { nom: v.nom.trim(), active: v.active });

    appel.subscribe({
      next: () => {
        this.enCours.set(false);
        this.edition.set(null);
        this.message.set(e.kind === 'creation'
          ? `Type « ${v.nom} » créé.`
          : `Type « ${v.nom} » enregistré.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'L\'enregistrement a échoué.'));
      }
    });
  }

  basculerActif(item: TypeOperationVue): void {
    this.enCours.set(true);
    this.erreurAction.set('');
    this.message.set('');
    this.admin.modifierTypeOperation(item.code, { nom: item.nom, active: !item.active }).subscribe({
      next: () => {
        this.enCours.set(false);
        this.message.set(`Type « ${item.nom} » ${item.active ? 'désactivé' : 'réactivé'}.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'Le changement a échoué.'));
      }
    });
  }
}
