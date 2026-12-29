import { Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminReferentielService } from '../../core/services/admin-referentiel.service';
import { messageErreur } from '../../core/services/admin-procedure.service';
import { TypeDocumentVue } from '../../core/models/referentiel.model';

interface Edition {
  kind: 'creation' | 'edition';
  item?: TypeDocumentVue;
}

@Component({
  selector: 'app-types-documents-admin',
  imports: [ReactiveFormsModule, FormsModule],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Types de documents</h1>
          <p>Formats acceptés et taille maximale par type de pièce. Utilisés par les opérations qui exigent un document.</p>
        </div>
        <button class="btn btn-primary" type="button" (click)="ouvrirCreation()">Nouveau type</button>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      @if (edition()) {
        <form class="card card-pad stack" [formGroup]="form" (ngSubmit)="soumettre()" novalidate
              style="margin-bottom:18px">
          <h2 style="margin:0;font-size:.95rem">
            {{ estCreation() ? 'Nouveau type de document' : 'Modifier le type' }}
          </h2>

          <div class="field">
            <label for="td-nom">Nom</label>
            <input id="td-nom" class="input" formControlName="nom" maxlength="255" />
            @if (invalide('nom')) { <div class="error">Nom obligatoire.</div> }
          </div>

          <div class="field">
            <label>Formats autorisés</label>
            <div class="row" style="gap:6px;flex-wrap:wrap;margin-bottom:6px">
              @for (f of formats(); track f) {
                <span class="badge badge-info chip">
                  {{ f }}
                  <button type="button" class="chip-x" (click)="retirerFormat(f)"
                          [attr.aria-label]="'Retirer ' + f">×</button>
                </span>
              }
              @if (formats().length === 0) {
                <span class="faint" style="font-size: .87rem">Aucun format — ajoutez-en un ci-dessous.</span>
              }
            </div>
            <div class="row" style="gap:6px">
              <input class="input" maxlength="20" placeholder="pdf, jpg, png…"
                     [ngModel]="nouveauFormat()" (ngModelChange)="nouveauFormat.set($event)"
                     (keydown.enter)="$event.preventDefault(); ajouterFormat()"
                     [ngModelOptions]="{ standalone: true }" />
              <button type="button" class="btn btn-secondary btn-sm" (click)="ajouterFormat()">+ Ajouter</button>
            </div>
            <div class="hint">Lettres et chiffres uniquement. Dédoublonné automatiquement.</div>
          </div>

          <div class="field">
            <label for="td-taille">Taille maximale (Mo)</label>
            <input id="td-taille" type="number" min="1" max="100" class="input" formControlName="tailleMaxMo" />
            @if (invalide('tailleMaxMo')) { <div class="error">Entre 1 et 100 Mo.</div> }
          </div>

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
                  <th>Formats</th>
                  <th>Taille max</th>
                  <th class="right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (t of types(); track t.id) {
                  <tr>
                    <td>{{ t.nom }}</td>
                    <td>
                      <div class="row" style="gap:4px;flex-wrap:wrap">
                        @for (f of t.formats; track f) {
                          <span class="badge badge-neutral mono">{{ f }}</span>
                        }
                      </div>
                    </td>
                    <td class="mono">{{ t.tailleMaxMo }} Mo</td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        <button class="btn btn-secondary btn-sm" type="button"
                                [disabled]="enCours()" (click)="ouvrirEdition(t)">Modifier</button>
                        <button class="btn btn-danger btn-sm" type="button"
                                [disabled]="enCours()" (click)="supprimer(t)">Supprimer</button>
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
    .chip {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      padding: 3px 8px;
    }
    .chip-x {
      background: none;
      border: none;
      cursor: pointer;
      color: inherit;
      font-size: 1rem;
      line-height: 1;
      padding: 0 2px;
    }
    .chip-x:hover { color: var(--danger); }
  `]
})
export class TypesDocumentsAdminComponent implements OnInit {
  private admin = inject(AdminReferentielService);
  private fb = inject(FormBuilder);

  types = signal<TypeDocumentVue[]>([]);
  edition = signal<Edition | null>(null);
  formats = signal<string[]>([]);
  nouveauFormat = signal('');
  enCours = signal(false);
  erreur = signal('');
  message = signal('');
  erreurAction = signal('');

  form = this.fb.nonNullable.group({
    nom: ['', [Validators.required, Validators.maxLength(255)]],
    tailleMaxMo: this.fb.nonNullable.control(5, [Validators.required, Validators.min(1), Validators.max(100)])
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.admin.listerTypesDocuments().subscribe({
      next: data => { this.types.set(data ?? []); this.erreur.set(''); },
      error: e => this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.'))
    });
  }

  ouvrirCreation(): void {
    this.form.reset({ nom: '', tailleMaxMo: 5 });
    this.formats.set([]);
    this.nouveauFormat.set('');
    this.edition.set({ kind: 'creation' });
    this.erreurAction.set('');
    this.message.set('');
  }

  ouvrirEdition(item: TypeDocumentVue): void {
    this.form.reset({ nom: item.nom, tailleMaxMo: item.tailleMaxMo });
    this.formats.set([...item.formats]);
    this.nouveauFormat.set('');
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

  invalide(champ: 'nom' | 'tailleMaxMo'): boolean {
    const c = this.form.controls[champ];
    return c.invalid && (c.touched || c.dirty);
  }

  ajouterFormat(): void {
    const brut = this.nouveauFormat().trim().toLowerCase();
    const propre = brut.replace(/[^a-z0-9]/g, '');
    if (!propre) { this.nouveauFormat.set(''); return; }
    if (!this.formats().includes(propre)) {
      this.formats.set([...this.formats(), propre]);
    }
    this.nouveauFormat.set('');
  }

  retirerFormat(f: string): void {
    this.formats.set(this.formats().filter(x => x !== f));
  }

  soumettre(): void {
    const e = this.edition();
    if (!e) { return; }
    this.form.markAllAsTouched();
    if (this.form.invalid) { return; }
    if (this.formats().length === 0) {
      this.erreurAction.set('Ajoutez au moins un format.');
      return;
    }

    const v = this.form.getRawValue();
    this.enCours.set(true);
    this.erreurAction.set('');
    this.message.set('');

    const payload = {
      nom: v.nom.trim(),
      formats: this.formats(),
      tailleMaxMo: v.tailleMaxMo
    };

    const appel = e.kind === 'creation'
      ? this.admin.creerTypeDocument(payload)
      : this.admin.modifierTypeDocument(e.item!.id, payload);

    appel.subscribe({
      next: () => {
        this.enCours.set(false);
        this.edition.set(null);
        this.message.set(e.kind === 'creation'
          ? `Type « ${payload.nom} » créé.`
          : `Type « ${payload.nom} » enregistré.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'L\'enregistrement a échoué.'));
      }
    });
  }

  supprimer(item: TypeDocumentVue): void {
    if (!confirm(`Supprimer le type de document « ${item.nom} » ?`)) { return; }
    this.enCours.set(true);
    this.erreurAction.set('');
    this.message.set('');
    this.admin.supprimerTypeDocument(item.id).subscribe({
      next: () => {
        this.enCours.set(false);
        this.message.set(`Type « ${item.nom} » supprimé.`);
        this.charger();
      },
      error: err => {
        this.enCours.set(false);
        this.erreurAction.set(messageErreur(err, 'La suppression a échoué.'));
      }
    });
  }
}
