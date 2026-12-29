import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { switchMap } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminModeleDocumentService, ModeleDocument, telecharger } from '../core/services/admin-modele-document.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { ProfilService } from '../core/services/profil.service';
import { correspond } from '../shared/filtre-listes.component';
import { TitreBlocComponent } from '../shared/titre-bloc.component';

/** La liste des modèles Word, à choisir ensuite dans chaque procédure. */
@Component({
  selector: 'app-modeles-document',
  imports: [DatePipe, FormsModule, RouterLink, TitreBlocComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Modèles de documents</h1>
          <p>Les modèles Word qui servent à créer les documents délivrés par vos procédures.</p>
        </div>
        <div class="row-wrap">
          <a class="btn btn-secondary" routerLink="/admin/atelier-modeles">Atelier des modèles</a>
          @if (organisations().length && !formulaire()) {
            <button class="btn btn-primary" type="button" (click)="ouvert.set(true)"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Ajouter un modèle</button>
          }
        </div>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreur()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreur() }}</div> }

      @if (formulaire()) {
        <section class="card card-pad ajout" aria-label="Ajouter un modèle">
          <h2 appTitre="pieces">Ajouter un modèle</h2>
          <div class="champs">
            <div class="field large">
              <label for="m-fichier">Fichier Word<span class="req" title="obligatoire"> *</span></label>
              <label class="depot" [class.survol]="survol()" [class.pret]="fichier()" (dragover)="$event.preventDefault(); survol.set(true)" (dragleave)="survol.set(false)" (drop)="deposer($event)">
                <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 16V4M7 9l5-5 5 5M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3" /></svg>
                @if (fichier(); as f) {
                  <span><strong>{{ f.name }}</strong><span class="faint">{{ taille(f.size) }} · cliquez pour changer de fichier</span></span>
                } @else {
                  <span><strong>Choisir un fichier ou le déposer ici</strong><span class="faint">Format .docx, 5 Mo au maximum</span></span>
                }
                <input id="m-fichier" class="fichier" type="file" accept=".docx" aria-describedby="m-fichier-aide" (change)="choisir($event)" />
              </label>
              <div id="m-fichier-aide" class="hint">Écrivez dans Word les codes à remplir, par exemple {{ '{demandeur}, {dossier}, {date}' }}. La liste complète est dans chaque procédure, à la rubrique « Document délivré ».</div>
            </div>
            <div class="field">
              <label for="m-nom">Nom du modèle</label>
              <input id="m-nom" class="input" maxlength="255" [(ngModel)]="nom" placeholder="Exemple : Certificat de résidence" />
            </div>
            <div class="field">
              <label for="m-procedure">Utiliser pour la procédure</label>
              <select id="m-procedure" class="input" [(ngModel)]="procedure">
                <option value="">Aucune pour l'instant</option>
                @for (p of procedures(); track p.id) { <option [value]="p.code">{{ p.libelle }}</option> }
              </select>
              <div class="hint">Sans procédure, le modèle est gardé dans la liste mais aucun acte ne l'utilise.</div>
            </div>
            @if (organisations().length > 1) {
              <div class="field">
                <label for="m-org">Organisation</label>
                <select id="m-org" class="input" [(ngModel)]="organisationId">
                  @for (o of organisations(); track o.id) { <option [ngValue]="o.id">{{ o.nom }}</option> }
                </select>
              </div>
            }
          </div>
          <div class="row-wrap gestes">
            @if (modeles().length) { <button class="btn btn-secondary" type="button" [disabled]="envoi()" (click)="fermer()">Annuler</button> }
            <button class="btn btn-primary" type="button" [disabled]="envoi() || !fichier()" (click)="ajouter()">{{ envoi() ? 'Vérification du modèle…' : 'Ajouter le modèle' }}</button>
          </div>
        </section>
      }

      <div class="card cadre">
        @if (modeles().length) {
          <div class="outils">
            <div class="tabs" role="group" aria-label="Filtrer les modèles">
              <button type="button" [attr.aria-pressed]="!inutilises()" (click)="inutilises.set(false)">Tous <span class="nombre">{{ modeles().length }}</span></button>
              <button type="button" [attr.aria-pressed]="inutilises()" (click)="inutilises.set(true)">Non utilisés <span class="nombre">{{ nombreInutilises() }}</span></button>
            </div>
            <label class="champ-recherche">
              <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4" /></svg>
              <input class="input" type="search" placeholder="Nom ou fichier" aria-label="Rechercher un modèle" [(ngModel)]="recherche" />
            </label>
          </div>
        }
        @if (chargement()) {
          <div class="empty">Chargement…</div>
        } @else if (!modeles().length) {
          <div class="empty"><h3>Aucun modèle</h3><p>Sans modèle Word, les documents utilisent un texte simple.</p></div>
        } @else if (!visibles().length) {
          <div class="empty" role="status">
            <h3>{{ recherche().trim() ? 'Aucun modèle trouvé' : 'Tous vos modèles sont utilisés' }}</h3>
            <button class="btn btn-secondary" type="button" (click)="recherche.set(''); inutilises.set(false)">Afficher tous les modèles</button>
          </div>
        } @else {
          <ul class="modeles">
            @for (m of visibles(); track m.id) {
              <li>
                <span class="word" aria-hidden="true">W</span>
                <div class="objet">
                  <h3>{{ m.nom }}</h3>
                  <div class="faint">{{ m.fichierNom }} · {{ m.organisationNom }}</div>
                  <div class="faint">
                    @if (m.dateModification) { Modifié le {{ m.dateModification | date:'dd/MM/yyyy' }}@if (m.modifiePar) { par {{ m.modifiePar }} } }
                    @else { Ajouté le {{ m.dateCreation | date:'dd/MM/yyyy' }} }
                  </div>
                </div>
                <div class="etats">
                  @if (m.nombreProcedures) { <span class="badge badge-success">{{ m.nombreProcedures }} procédure{{ m.nombreProcedures > 1 ? 's' : '' }}</span> }
                  @else { <span class="badge badge-warning">Non utilisé</span> }
                  @if (m.verrouille) { <span class="badge badge-neutral">Verrouillé</span> }
                </div>
                <div class="gestes">
                  @if (aSupprimer() === m.id) {
                    <span class="question" role="alert">Supprimer ce modèle ?</span>
                    <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === m.id" (click)="aSupprimer.set(null)">Garder</button>
                    <button class="btn btn-danger btn-sm" type="button" [disabled]="enCours() === m.id" (click)="supprimer(m)">Confirmer</button>
                  } @else {
                    <a class="btn btn-primary btn-sm" routerLink="/admin/atelier-modeles" [queryParams]="{ modele: m.id }" attr.aria-label="Ouvrir dans l'atelier : {{ m.nom }}">Ouvrir dans l'atelier</a>
                    <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === m.id" [attr.aria-label]="'Aperçu PDF : ' + m.nom" (click)="apercu(m)">Aperçu PDF</button>
                    <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === m.id" [attr.aria-label]="'Télécharger le fichier Word : ' + m.nom" (click)="word(m)">Word</button>
                    <button class="btn btn-danger btn-sm corbeille" type="button" title="Supprimer" [attr.aria-label]="'Supprimer : ' + m.nom" (click)="aSupprimer.set(m.id)"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3" /></svg></button>
                  }
                </div>
              </li>
            }
          </ul>
        }
      </div>
    </div>
  `,
  styles: `
    .ajout { margin-bottom: 22px; }
    .champs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px 20px; }
    .large { grid-column: 1 / -1; }
    .field .depot { position: relative; display: flex; align-items: center; gap: 14px; margin: 0; padding: 14px 18px; border: 1.5px dashed var(--line-strong); border-radius: var(--r-md); background: var(--sunken); cursor: pointer; font-weight: 400; }
    .depot svg { flex: none; color: var(--primary); }
    .depot > span { min-width: 0; overflow-wrap: anywhere; }
    .depot strong, .depot .faint { display: block; }
    .field .depot:hover, .field .depot.survol, .field .depot.pret { border-color: var(--primary); background: var(--primary-soft); }
    .field .depot.pret { border-style: solid; }
    .depot:focus-within { outline: 2px solid var(--primary); outline-offset: 2px; }
    .ajout > .gestes { margin-top: 18px; justify-content: flex-end; }

    .modeles { list-style: none; margin: 0; padding: 0; }
    .modeles li { display: grid; grid-template-columns: 42px minmax(0, 1fr) auto; align-items: center; gap: 10px 16px; padding: 14px 22px; }
    .modeles li + li { border-top: 1px solid var(--line); }
    .word { display: grid; place-items: center; width: 42px; height: 42px; border-radius: var(--r-md); background: var(--info-soft); color: var(--info); font-size: 1.2rem; font-weight: 800; }
    .objet { min-width: 0; overflow-wrap: anywhere; }
    .etats { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; }
    .modeles .gestes { grid-column: 2 / -1; display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
    .corbeille { margin-left: auto; padding: 6px 10px; }
    .question { font-weight: 650; color: var(--danger); }
    @media (max-width: 720px) {
      .champs { grid-template-columns: minmax(0, 1fr); }
      .modeles li { grid-template-columns: 42px minmax(0, 1fr); padding: 14px 16px; }
      .etats { grid-column: 2; justify-content: flex-start; }
      .modeles .gestes { grid-column: 1 / -1; }
      .modeles .gestes a, .question { flex-basis: 100%; }
    }
  `
})
export class ModelesDocumentComponent implements OnInit {
  private service = inject(AdminModeleDocumentService);
  private profil = inject(ProfilService);
  private adminProcedures = inject(AdminProcedureService);

  /** Mes organisations, comme administrateur ou manager. */
  organisations = computed(() => {
    const uniques = new Map(this.profil.affectations()
      .filter(a => ['ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE'].includes(a.profilCode))
      .map(a => [a.organisationId, a.organisationNom]));
    return [...uniques].map(([id, nom]) => ({ id, nom }));
  });
  organisationId = signal<string | null>(null);
  nom = signal('');
  fichier = signal<File | null>(null);
  procedures = signal<ProcedureDto[]>([]);
  procedure = signal('');
  private champ: HTMLInputElement | null = null;
  modeles = signal<ModeleDocument[]>([]);
  chargement = signal(true);
  envoi = signal(false);
  enCours = signal<string | null>(null);
  aSupprimer = signal<string | null>(null);
  /** Sans modèle, il n'y a rien d'autre à faire ici : le formulaire est déjà ouvert. */
  ouvert = signal(false);
  formulaire = computed(() => this.organisations().length > 0 && !this.chargement() && (this.ouvert() || !this.modeles().length));
  survol = signal(false);
  recherche = signal('');
  inutilises = signal(false);
  nombreInutilises = computed(() => this.modeles().filter(m => !m.nombreProcedures).length);
  visibles = computed(() => this.modeles().filter(m => (!this.inutilises() || !m.nombreProcedures)
    && correspond(`${m.nom} ${m.fichierNom} ${m.organisationNom}`, this.recherche().trim())));
  message = signal('');
  erreur = signal('');

  ngOnInit(): void {
    this.organisationId.set(this.organisations()[0]?.id ?? null);
    this.charger();
    this.adminProcedures.lister().subscribe({
      next: l => this.procedures.set((l ?? []).filter(p => p.organisationId && (p.administrable || p.configurable))),
      error: () => {}
    });
  }

  private charger(): void {
    this.service.lister().subscribe({
      next: l => { this.modeles.set(l ?? []); this.chargement.set(false); },
      error: e => { this.chargement.set(false); this.erreur.set(messageErreur(e, 'Les modèles n\'ont pas pu être chargés.')); }
    });
  }

  choisir(event: Event): void {
    this.champ = event.target as HTMLInputElement;
    this.retenir(this.champ.files?.[0] ?? null);
  }

  deposer(event: DragEvent): void {
    event.preventDefault();
    this.survol.set(false);
    if (event.dataTransfer?.files.length) this.retenir(event.dataTransfer.files[0]);
  }

  taille(octets: number): string {
    return octets < 1_048_576 ? `${Math.max(1, Math.round(octets / 1024))} Ko` : `${(octets / 1_048_576).toFixed(1)} Mo`;
  }

  fermer(): void {
    this.ouvert.set(false);
    this.nom.set('');
    this.procedure.set('');
    this.fichier.set(null);
    this.erreur.set('');
  }

  private retenir(f: File | null): void {
    this.erreur.set(f ? this.service.verifier(f) : '');
    this.fichier.set(this.erreur() ? null : f);
  }

  ajouter(): void {
    const f = this.fichier();
    const organisation = this.organisationId();
    if (!f || !organisation) return;
    this.envoi.set(true);
    this.erreur.set('');
    this.message.set('');
    this.service.ajouter(organisation, f, this.nom()).subscribe({
      next: m => {
        this.envoi.set(false);
        this.nom.set('');
        this.fichier.set(null);
        if (this.champ) this.champ.value = '';
        this.ouvert.set(false);
        const p = this.procedures().find(x => x.code === this.procedure());
        this.procedure.set('');
        if (p) { this.utiliser(m, p); return; }
        this.message.set(`Modèle « ${m.nom} » ajouté. Il reste à le choisir dans une procédure.`);
        this.charger();
      },
      error: e => { this.envoi.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être ajouté.')); }
    });
  }

  /** Relie le nouveau modèle à la procédure, sans toucher au titre ni au texte. */
  private utiliser(m: ModeleDocument, p: ProcedureDto): void {
    this.envoi.set(true);
    this.adminProcedures.modeleActe(p.code).pipe(
      switchMap(a => this.adminProcedures.enregistrerModeleActe(p.code,
        { titre: a.titre ?? '', texte: a.texte ?? '', delivre: true, modeleId: m.id }))
    ).subscribe({
      next: () => { this.envoi.set(false); this.message.set(`Modèle « ${m.nom} » ajouté et utilisé par « ${p.libelle} ».`); this.charger(); },
      error: e => {
        this.envoi.set(false);
        this.erreur.set(`Modèle ajouté, mais pas utilisé par « ${p.libelle} » : ${messageErreur(e, 'le choix n\'a pas pu être enregistré.')}`);
        this.charger();
      }
    });
  }

  apercu(m: ModeleDocument): void {
    this.recuperer(m, this.service.apercu(m.id), `Apercu ${m.nom}.pdf`);
  }

  word(m: ModeleDocument): void {
    this.recuperer(m, this.service.fichier(m.id), m.fichierNom);
  }

  private recuperer(m: ModeleDocument, appel: ReturnType<AdminModeleDocumentService['fichier']>, nom: string): void {
    this.enCours.set(m.id);
    this.erreur.set('');
    appel.subscribe({
      next: b => { this.enCours.set(null); telecharger(b, nom); },
      error: () => { this.enCours.set(null); this.erreur.set('Le fichier n\'a pas pu être téléchargé.'); }
    });
  }

  supprimer(m: ModeleDocument): void {
    this.enCours.set(m.id);
    this.erreur.set('');
    this.message.set('');
    this.service.supprimer(m.id).subscribe({
      next: () => { this.enCours.set(null); this.aSupprimer.set(null); this.message.set(`Modèle « ${m.nom} » supprimé.`); this.charger(); },
      error: e => { this.enCours.set(null); this.aSupprimer.set(null); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être supprimé.')); }
    });
  }
}
