import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminReferentielService } from '../../core/services/admin-referentiel.service';
import { messageErreur } from '../../core/services/admin-procedure.service';
import {
  ACTIONS_ESCALADE,
  ActionEscalade,
  DESTINATAIRES_ESCALADE,
  DestinataireEscalade,
  LIBELLES_ACTION,
  LIBELLES_DESTINATAIRE,
  RegleEscaladeVue
} from '../../core/models/referentiel.model';

interface Edition {
  kind: 'creation' | 'edition';
  item?: RegleEscaladeVue;
}

@Component({
  selector: 'app-regles-escalade-admin',
  imports: [ReactiveFormsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Règles d'escalade</h1>
          <p>Délai après l'échéance au-delà duquel une opération en retard déclenche une escalade, avec son action et son destinataire.</p>
        </div>
        <button class="btn btn-primary" type="button" (click)="ouvrirCreation()">Nouvelle règle</button>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      @if (edition()) {
        <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="soumettre()" novalidate
              style="margin-bottom:18px">
          <h2 style="margin:0;font-size:.95rem">
            {{ estCreation() ? 'Nouvelle règle d\\'escalade' : 'Modifier la règle' }}
          </h2>

          <div class="field">
            <label for="re-nom">Nom</label>
            <input id="re-nom" class="input" formControlName="nom" maxlength="255" />
            @if (invalide('nom')) { <div class="error">Nom obligatoire.</div> }
          </div>

          <div class="field">
            <label for="re-delai">Délai de déclenchement (jours)</label>
            <input id="re-delai" type="number" min="1" max="365" class="input"
                   formControlName="delaiDeclenchementJours" />
            <div class="hint">Nombre de jours après l'échéance avant l'escalade. Entre 1 et 365.</div>
            @if (invalide('delaiDeclenchementJours')) { <div class="error">Entre 1 et 365 jours.</div> }
          </div>

          <div class="field">
            <label for="re-action">Action</label>
            <select id="re-action" class="input" formControlName="action">
              @for (a of actions; track a) {
                <option [value]="a">{{ libellesAction[a] }}</option>
              }
            </select>
          </div>

          <div class="field">
            <label for="re-dest">Destinataire</label>
            <select id="re-dest" class="input" formControlName="destinataire">
              @for (d of destinataires; track d) {
                <option [value]="d">{{ libellesDestinataire[d] }}</option>
              }
            </select>
          </div>

          @if (estEdition()) {
            <label class="check">
              <input type="checkbox" formControlName="active" /> Active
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
                  <th>Nom</th>
                  <th>Délai</th>
                  <th>Action</th>
                  <th>Destinataire</th>
                  <th>État</th>
                  <th class="right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (r of regles(); track r.id) {
                  <tr>
                    <td>{{ r.nom }}</td>
                    <td class="mono">{{ r.delaiDeclenchementJours }} j</td>
                    <td>{{ libellesAction[r.action] }}</td>
                    <td>{{ libellesDestinataire[r.destinataire] }}</td>
                    <td>
                      <span class="badge" [class]="r.active ? 'badge badge-success' : 'badge badge-neutral'">
                        {{ r.active ? 'Active' : 'Inactive' }}
                      </span>
                    </td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        <button class="btn btn-secondary btn-sm" type="button"
                                [disabled]="enCours()" (click)="ouvrirEdition(r)">Modifier</button>
                        <button class="btn btn-danger btn-sm" type="button"
                                [disabled]="enCours()" (click)="supprimer(r)">Supprimer</button>
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="6"><div class="empty">Aucune règle. Créez la première avec « Nouvelle règle ».</div></td></tr>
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
export class ReglesEscaladeAdminComponent implements OnInit {
  private admin = inject(AdminReferentielService);
  private fb = inject(FormBuilder);

  regles = signal<RegleEscaladeVue[]>([]);
  edition = signal<Edition | null>(null);
  enCours = signal(false);
  erreur = signal('');
  message = signal('');
  erreurAction = signal('');

  readonly actions = ACTIONS_ESCALADE;
  readonly destinataires = DESTINATAIRES_ESCALADE;
  readonly libellesAction = LIBELLES_ACTION;
  readonly libellesDestinataire = LIBELLES_DESTINATAIRE;

  form = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(255)]],
    delaiDeclenchementJours: this.fb.nonNullable.control(1, [Validators.required, Validators.min(1), Validators.max(365)]),
    action: this.fb.nonNullable.control<ActionEscalade>(ACTIONS_ESCALADE[0], Validators.required),
    destinataire: this.fb.nonNullable.control<DestinataireEscalade>(DESTINATAIRES_ESCALADE[0], Validators.required),
    active: [true]
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.admin.listerReglesEscalade().subscribe({
      next: data => { this.regles.set(data ?? []); this.erreur.set(''); },
      error: e => this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.'))
    });
  }

  ouvrirCreation(): void {
    this.form.reset({
      nom: '',
      delaiDeclenchementJours: 1,
      action: ACTIONS_ESCALADE[0],
      destinataire: DESTINATAIRES_ESCALADE[0],
      active: true
    });
    this.edition.set({ kind: 'creation' });
    this.erreurAction.set('');
    this.message.set('');
  }

  ouvrirEdition(item: RegleEscaladeVue): void {
    this.form.reset({
      nom: item.nom,
      delaiDeclenchementJours: item.delaiDeclenchementJours,
      action: item.action,
      destinataire: item.destinataire,
      active: item.active
    });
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

  invalide(champ: 'nom' | 'delaiDeclenchementJours'): boolean {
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

    const base = {
      nom: v.nom.trim(),
      delaiDeclenchementJours: v.delaiDeclenchementJours,
      action: v.action,
      destinataire: v.destinataire
    };

    const appel = e.kind === 'creation'
      ? this.admin.creerRegleEscalade(base)
      : this.admin.modifierRegleEscalade(e.item!.id, { ...base, active: v.active });

    appel.subscribe({
      next: () => {
        this.enCours.set(false);
        this.edition.set(null);
        this.message.set(e.kind === 'creation'
          ? `Règle « ${base.nom} » créée.`
          : `Règle « ${base.nom} » enregistrée.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'L\'enregistrement a échoué.'));
      }
    });
  }

  supprimer(item: RegleEscaladeVue): void {
    if (!confirm(`Supprimer la règle « ${item.nom} » ?`)) { return; }
    this.enCours.set(true);
    this.erreurAction.set('');
    this.message.set('');
    this.admin.supprimerRegleEscalade(item.id).subscribe({
      next: () => {
        this.enCours.set(false);
        this.message.set(`Règle « ${item.nom} » supprimée.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'La suppression a échoué.'));
      }
    });
  }
}
