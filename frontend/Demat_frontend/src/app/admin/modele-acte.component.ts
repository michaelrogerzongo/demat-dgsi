import { Component, computed, ElementRef, inject, input, OnInit, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AdminModeleDocumentService, telecharger } from '../core/services/admin-modele-document.service';
import { AdminProcedureService, messageErreur, ModeleActe } from '../core/services/admin-procedure.service';
import { TitreBlocComponent } from '../shared/titre-bloc.component';
import { CreationModeleComponent } from './atelier/creation-modele.component';

/** Le document remis au citoyen à la fin de la procédure : un modèle Word choisi dans la liste, ou un texte simple. */
@Component({
  selector: 'app-modele-acte',
  imports: [FormsModule, RouterLink, TitreBlocComponent, CreationModeleComponent],
  template: `
    @if (modele(); as m) {
      <section class="card card-pad stack section">
        <div class="tete">
          <h2 appTitre="acte">Document délivré</h2>
          <a routerLink="/admin/modeles-document">Tous les modèles</a>
        </div>
        <label class="choix" [class.actif]="delivre()">
          <input type="checkbox" [(ngModel)]="delivre" [disabled]="!modifiable()" />
          <span><strong>Cette procédure délivre un document</strong>
            <span class="faint">Quand toutes les opérations sont validées, il est rempli avec les informations du citoyen, qui peut aussitôt le télécharger en PDF.</span></span>
        </label>

        @if (delivre()) {
          @if (!modeleId() && !m.texte) {
            <div class="alert alert-warning"><strong>Aucun modèle Word pour cette procédure.</strong> Créez-le ou importez-le ci-dessous. Sinon, l'acte contiendra seulement un texte standard et, sans opération de type « Délivrance », le manager devra le délivrer lui-même.</div>
          }
          <div class="field">
            <h3>Modèle Word</h3>
            @if (modeleId(); as id) {
              <div class="modele">
                <span class="word" aria-hidden="true">W</span>
                <div class="objet">
                  <strong>{{ modeleActuel() ?? 'Modèle Word' }}</strong>
                  <div class="faint">Utilisé par cette procédure</div>
                </div>
                <div class="gestes">
                  <a class="btn btn-primary btn-sm" routerLink="/admin/atelier-modeles"
                     [queryParams]="{ modele: id, procedure: code(), organisation: organisationId() }">Ouvrir dans l'atelier</a>
                  <button class="btn btn-secondary btn-sm" type="button" [disabled]="envoi()" (click)="apercu(id)">Aperçu PDF</button>
                  @if (modifiable()) {
                    <button class="btn btn-danger btn-sm retirer" type="button" [disabled]="envoi() || chargement()" (click)="choisir(null)">Ne plus utiliser</button>
                  }
                </div>
              </div>
            }
            @if (modifiable() && organisationId()) {
              <div class="row-wrap remplacer">
                @if (modeleId()) { <span class="muted">Remplacer par :</span> }
                <button class="btn btn-sm" [class]="modeleId() ? 'btn-secondary' : 'btn-primary'" type="button" [disabled]="creation() || chargement()" (click)="creation.set(true)">
                  {{ modeleId() ? 'Un nouveau modèle' : 'Créer le modèle' }}
                </button>
                <label class="btn btn-secondary btn-sm importer">
                  {{ chargement() ? 'Vérification du modèle…' : modeleId() ? 'Un fichier Word' : 'Importer un fichier Word' }}
                  <input type="file" class="fichier" accept=".docx" [disabled]="chargement()" (change)="charger($event)" />
                </label>
              </div>
            }
            @if (modifiable()) {
              <div class="hint">Le modèle créé ou importé est propre à cette procédure et lui est lié tout de suite.
                Ouvrez-le dans l'atelier pour y insérer les champs de la procédure : il doit en contenir au moins un pour que la procédure puisse être activée.</div>
            }
            @if (creation() && organisationId()) {
              <div style="margin-top:12px">
                <app-creation-modele [organisationId]="organisationId()!" [procedure]="code()" [modeles]="modeles()"
                                     (lie)="ouvrirAtelier($event)" (annule)="creation.set(false)" />
              </div>
            }
          </div>

          <div class="field">
            <label for="acte-titre">Titre du document</label>
            <input id="acte-titre" class="input" maxlength="255" [(ngModel)]="titre" [placeholder]="m.titreDefaut" [disabled]="!modifiable()" />
            @if (modeleId()) { <div class="hint">Affiché au citoyen et sur la page de vérification. Le contenu vient du modèle Word.</div> }
          </div>

          <details>
            <summary>Codes à écrire dans le modèle Word</summary>
            <p class="muted" style="margin:8px 0">Écrivez ces codes avec leurs accolades aux endroits à remplir. L'écriture {{ '$' + '{CODE}' }} des anciens modèles marche aussi.</p>
            <div class="table-wrap">
              <table class="table">
                <thead><tr><th>Code à écrire</th><th>Remplacé par</th></tr></thead>
                <tbody>
                  @for (v of m.variables; track v.code) { <tr><td class="mono">{{ '{' + v.code + '}' }}</td><td>{{ v.libelle }}</td></tr> }
                </tbody>
              </table>
            </div>
          </details>

          @if (!modeleId()) {
            <div class="field">
              <label for="acte-texte">Texte du document</label>
              <textarea #zone id="acte-texte" class="input" rows="7" maxlength="5000" [(ngModel)]="texte" [placeholder]="m.texteDefaut" [disabled]="!modifiable()"></textarea>
              <div class="hint">Laissé vide, le texte standard affiché en gris est utilisé.</div>
            </div>
            @if (modifiable()) {
              <div>
                <p class="muted" style="margin-bottom:8px">Cliquez pour insérer une information du dossier dans le texte :</p>
                <div class="row-wrap">
                  @for (v of m.variables; track v.code) {
                    <button class="btn btn-secondary btn-sm" type="button" [title]="'{' + v.code + '}'" (click)="inserer(v.code)">{{ v.libelle }}</button>
                  }
                </div>
              </div>
            }
          }
        }

        @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }
        @if (message()) { <div class="alert alert-info" role="status">{{ message() }}</div> }
        @if (modifiable()) {
          <div class="pied"><button class="btn btn-primary" type="button" [disabled]="envoi() || chargement()" (click)="enregistrer()">Enregistrer le document</button></div>
        }
      </section>
    } @else if (erreur()) {
      <div class="alert alert-error" role="alert" style="margin-bottom:22px">{{ erreur() }}</div>
    }
  `,
  styles: `
    .tete { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 0 12px; }
    .tete a { font-weight: 600; line-height: 30px; }
    .tete + .choix { margin-top: 0; }
    .choix { display: flex; align-items: flex-start; gap: 12px; padding: 12px 14px; border: 1px solid var(--line); border-radius: var(--r-md); background: var(--sunken); cursor: pointer; }
    .choix.actif { border-color: var(--primary); background: var(--primary-soft); }
    .choix input { flex: none; width: 18px; height: 18px; margin: 2px 0 0; accent-color: var(--primary); }
    .choix strong, .choix .faint { display: block; }
    h3 { margin-bottom: 8px; font-size: 1rem; }
    .modele { display: grid; grid-template-columns: 42px minmax(0, 1fr); align-items: center; gap: 12px 14px; padding: 14px; border: 1px solid var(--line); border-radius: var(--r-md); }
    .word { display: grid; place-items: center; width: 42px; height: 42px; border-radius: var(--r-md); background: var(--info-soft); color: var(--info); font-size: 1.2rem; font-weight: 800; }
    .objet { min-width: 0; overflow-wrap: anywhere; }
    .gestes { grid-column: 1 / -1; display: flex; flex-wrap: wrap; gap: 8px; }
    .retirer { margin-left: auto; }
    .remplacer { gap: 8px; margin-top: 12px; }
    .field .importer { display: inline-flex; margin: 0; font-size: .88rem; cursor: pointer; }
    summary { cursor: pointer; font-weight: 600; }
    .pied { padding-top: 16px; border-top: 1px solid var(--line); }
    @media (max-width: 720px) {
      .gestes a { flex-basis: 100%; }
      .remplacer .muted { flex-basis: 100%; }
      .pied .btn { width: 100%; }
    }
  `
})
export class ModeleActeComponent implements OnInit {
  private service = inject(AdminProcedureService);
  private documents = inject(AdminModeleDocumentService);
  private router = inject(Router);
  private zone = viewChild<ElementRef<HTMLTextAreaElement>>('zone');
  /** Le formulaire « Créer le modèle » est ouvert. */
  creation = signal(false);

  code = input.required<string>();
  organisationId = input<string | null>(null);
  modifiable = input(false);
  modele = signal<ModeleActe | null>(null);
  /** Les modèles de la bibliothèque, que l'on peut copier. */
  modeles = computed(() => this.modele()?.modeles ?? []);
  delivre = signal(true);
  modeleId = signal<string | null>(null);
  titre = signal('');
  texte = signal('');
  erreur = signal('');
  message = signal('');
  envoi = signal(false);
  chargement = signal(false);

  ngOnInit(): void {
    this.service.modeleActe(this.code()).subscribe({
      next: m => this.afficher(m),
      error: e => this.erreur.set(messageErreur(e, 'Le document délivré n\'a pas pu être chargé.'))
    });
  }

  private afficher(m: ModeleActe): void {
    this.modele.set(m);
    this.delivre.set(m.delivre);
    this.modeleId.set(m.modeleId);
    this.titre.set(m.titre ?? '');
    this.texte.set(m.texte ?? '');
  }

  /** Le modèle enregistré, et non celui qui est seulement sélectionné. */
  modeleActuel = computed(() => this.modele()?.modeles.find(d => d.id === this.modele()?.modeleId)?.nom);

  choisir(id: string | null): void {
    this.modeleId.set(id);
    this.enregistrer();
  }

  /** Importe le fichier : il devient le modèle de cette procédure, à ouvrir ensuite dans l'atelier. */
  charger(event: Event): void {
    const champ = event.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier || !this.organisationId()) return;
    this.message.set('');
    this.erreur.set(this.documents.verifier(fichier));
    if (this.erreur()) return;
    this.chargement.set(true);
    this.service.creerModeleActe(this.code(), { source: 'IMPORT', fichier }).subscribe({
      next: a => {
        this.chargement.set(false);
        this.afficher(a);
        this.message.set(`Modèle « ${this.modeleActuel() ?? fichier.name} » importé et lié à la procédure. `
          + 'Ouvrez-le dans l\'atelier pour y insérer les champs de la procédure.');
      },
      error: e => { this.chargement.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être importé.')); }
    });
  }

  /** Le modèle vient d'être créé et lié à la procédure : on l'ouvre dans l'atelier pour y insérer les champs. */
  ouvrirAtelier(a: ModeleActe): void {
    this.creation.set(false);
    this.afficher(a);
    this.router.navigate(['/admin/atelier-modeles'],
      { queryParams: { modele: a.modeleId, procedure: this.code(), organisation: this.organisationId() } });
  }

  apercu(id: string): void {
    const nom = this.modeles().find(d => d.id === id)?.nom ?? 'modele';
    this.envoi.set(true);
    this.erreur.set('');
    this.documents.apercu(id).subscribe({
      next: b => { this.envoi.set(false); telecharger(b, `Apercu ${nom}.pdf`); },
      error: () => { this.envoi.set(false); this.erreur.set('L\'aperçu n\'a pas pu être produit.'); }
    });
  }

  /** Insère au curseur. Si le texte est vide, on part du texte standard. */
  inserer(code: string): void {
    const zone = this.zone()?.nativeElement;
    const vide = !this.texte();
    const base = vide ? `${this.modele()?.texteDefaut ?? ''} ` : this.texte();
    const debut = vide || !zone ? base.length : zone.selectionStart;
    const fin = vide || !zone ? base.length : zone.selectionEnd;
    const ajout = `{${code}}`;
    this.texte.set(base.slice(0, debut) + ajout + base.slice(fin));
    setTimeout(() => {
      zone?.focus();
      zone?.setSelectionRange(debut + ajout.length, debut + ajout.length);
    });
  }

  enregistrer(): void {
    this.envoi.set(true);
    this.erreur.set('');
    this.message.set('');
    this.service.enregistrerModeleActe(this.code(), {
      titre: this.titre(), texte: this.texte(), delivre: this.delivre(), modeleId: this.modeleId()
    }).subscribe({
      next: m => {
        this.afficher(m);
        this.envoi.set(false);
        const nom = this.modeleActuel();
        this.message.set(!m.delivre ? 'Enregistré : cette procédure se termine sans document.'
          : nom ? `Enregistré. Les prochains actes utiliseront le modèle « ${nom} ».`
          : m.texte ? 'Enregistré. Les prochains actes utiliseront votre texte.'
          : 'Enregistré, mais aucun modèle n\'est choisi.');
      },
      error: e => { this.envoi.set(false); this.modeleId.set(this.modele()?.modeleId ?? null); this.erreur.set(messageErreur(e, 'Le document n\'a pas pu être enregistré.')); }
    });
  }
}
