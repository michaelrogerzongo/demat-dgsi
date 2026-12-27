import { Component, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminModeleDocumentService, ModeleDocument, SourceModele } from '../../core/services/admin-modele-document.service';
import { AdminProcedureService, messageErreur, ModeleActe } from '../../core/services/admin-procedure.service';

/**
 * « Créer le modèle » : page vide, copie d'un modèle de la bibliothèque, ou import d'un fichier Word.
 * Avec une procédure, le fichier créé lui est propre et lui est lié aussitôt (sortie « lie ») ;
 * sinon il est ajouté à la bibliothèque de l'organisation (sortie « cree »).
 */
@Component({
  selector: 'app-creation-modele',
  imports: [FormsModule],
  styles: [`
    .choix { display: grid; gap: 8px; margin: 0; padding: 0; border: 0; }
    .choix label { display: flex; gap: 10px; align-items: flex-start; padding: 10px 12px; border: 1px solid var(--line); border-radius: var(--r-sm); background: var(--surface); cursor: pointer; font-weight: 400; }
    .choix label:has(input:checked) { border-color: var(--primary); background: var(--primary-soft); }
    .choix strong { display: block; font-weight: 600; }
    .choix span span { font-size: .82rem; color: var(--muted); }
  `],
  template: `
    <div class="panel stack">
      <h3>Créer le modèle</h3>
      @if (procedure()) {
        <p class="faint" style="margin:0">Le fichier créé sera propre à cette procédure et lié tout de suite. Vous l'ouvrirez ensuite dans l'atelier pour y insérer ses champs.</p>
      }
      <fieldset class="choix">
        <legend class="faint" style="margin-bottom:6px">Point de départ</legend>
        <label><input type="radio" name="source" value="VIDE" [ngModel]="source()" (ngModelChange)="source.set($event)" />
          <span><strong>Page vide</strong><span>Un document A4 vierge, à mettre en page dans l'éditeur.</span></span></label>
        <label><input type="radio" name="source" value="COPIE" [ngModel]="source()" (ngModelChange)="source.set($event)" [disabled]="!modeles().length" />
          <span><strong>Copie d'un modèle de la bibliothèque</strong><span>Le modèle d'origine ne change pas, ni les autres procédures.</span></span></label>
        <label><input type="radio" name="source" value="IMPORT" [ngModel]="source()" (ngModelChange)="source.set($event)" />
          <span><strong>Importer un fichier Word</strong><span>Un fichier .docx de 5 Mo au maximum.</span></span></label>
      </fieldset>

      @if (source() === 'COPIE') {
        <div class="field">
          <label for="creation-source">Modèle à copier</label>
          <select id="creation-source" class="input" [ngModel]="modeleSourceId()" (ngModelChange)="modeleSourceId.set($event)">
            <option [ngValue]="null">Choisir un modèle…</option>
            @for (m of modeles(); track m.id) { <option [ngValue]="m.id">{{ m.nom }} ({{ m.organisationNom }})</option> }
          </select>
        </div>
      }
      @if (source() === 'IMPORT') {
        <div class="field">
          <label for="creation-fichier">Fichier Word (.docx)</label>
          <input id="creation-fichier" class="input" type="file" accept=".docx" (change)="choisirFichier($event)" />
        </div>
      }
      <div class="field">
        <label for="creation-nom">Nom du modèle</label>
        <input id="creation-nom" class="input" maxlength="255" [ngModel]="nom()" (ngModelChange)="nom.set($event)"
               [placeholder]="source() === 'VIDE' && !procedure() ? 'Exemple : Attestation de résidence' : 'Laissé vide : nom proposé automatiquement'" />
      </div>

      @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }
      <div class="row-wrap">
        <button class="btn btn-primary" type="button" [disabled]="!pret() || envoi()" (click)="creer()">
          {{ envoi() ? 'Création…' : 'Créer et ouvrir dans l\\'éditeur' }}
        </button>
        <button class="btn btn-secondary" type="button" [disabled]="envoi()" (click)="annule.emit()">Annuler</button>
      </div>
    </div>
  `
})
export class CreationModeleComponent {
  private service = inject(AdminModeleDocumentService);
  private procedures = inject(AdminProcedureService);

  readonly organisationId = input.required<string>();
  /** Les modèles que l'on peut copier. */
  readonly modeles = input<ModeleDocument[]>([]);
  /** Code de la procédure : le modèle créé lui est lié. */
  readonly procedure = input<string | null>(null);
  readonly cree = output<ModeleDocument>();
  /** Avec une procédure : son document délivré, qui utilise désormais le modèle créé. */
  readonly lie = output<ModeleActe>();
  readonly annule = output<void>();

  readonly source = signal<SourceModele>('VIDE');
  readonly nom = signal('');
  readonly modeleSourceId = signal<string | null>(null);
  readonly fichier = signal<File | null>(null);
  readonly erreur = signal('');
  readonly envoi = signal(false);

  readonly pret = computed(() => {
    switch (this.source()) {
      case 'VIDE': return !!this.procedure() || !!this.nom().trim();
      case 'COPIE': return !!this.modeleSourceId();
      default: return !!this.fichier();
    }
  });

  choisirFichier(event: Event): void {
    const f = (event.target as HTMLInputElement).files?.[0] ?? null;
    this.erreur.set(f ? this.service.verifier(f) : '');
    this.fichier.set(this.erreur() ? null : f);
  }

  creer(): void {
    if (!this.pret()) return;
    this.envoi.set(true);
    this.erreur.set('');
    const code = this.procedure();
    if (code) {
      this.procedures.creerModeleActe(code, {
        source: this.source(), nom: this.nom(), modeleSourceId: this.modeleSourceId(), fichier: this.fichier()
      }).subscribe({
        next: a => { this.envoi.set(false); this.lie.emit(a); },
        error: e => { this.envoi.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être créé.')); }
      });
      return;
    }
    this.service.creer({
      organisationId: this.organisationId(), nom: this.nom().trim(), source: this.source(),
      modeleSourceId: this.modeleSourceId(), fichier: this.fichier()
    }).subscribe({
      next: m => { this.envoi.set(false); this.cree.emit(m); },
      error: e => { this.envoi.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être créé.')); }
    });
  }
}
