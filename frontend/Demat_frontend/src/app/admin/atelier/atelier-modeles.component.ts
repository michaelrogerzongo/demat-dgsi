import { Component, HostListener, OnDestroy, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  AdminModeleDocumentService, AnalyseModele, GroupeVariables, ModeEdition, ModeleDocument, SessionEdition, telecharger
} from '../../core/services/admin-modele-document.service';
import { AdminProcedureService, messageErreur, ModeleActe } from '../../core/services/admin-procedure.service';
import { ProfilService } from '../../core/services/profil.service';
import { CreationModeleComponent } from './creation-modele.component';
import { EditeurCollaboraComponent, EtatEditeur } from './editeur-collabora.component';
import { PanneauVariablesComponent } from './panneau-variables.component';

/**
 * Atelier des modèles : mise en page des modèles Word dans Collabora et placement des variables.
 * Paramètres : ?modele=… (modèle à ouvrir), ?procedure=… (procédure dont on insère les champs ; les modèles
 * créés ou importés lui sont liés), ?organisation=… (organisation des modèles créés).
 * Les variables proposées sont les champs de la procédure, et seulement pour le modèle de cette procédure.
 */
@Component({
  selector: 'app-atelier-modeles',
  imports: [DatePipe, RouterLink, EditeurCollaboraComponent, PanneauVariablesComponent, CreationModeleComponent],
  styles: [`
    .atelier { display: grid; grid-template-columns: 210px minmax(0, 1fr) 270px; gap: 16px; align-items: start; padding: 14px 20px 20px; }
    .atelier.reduit { grid-template-columns: 40px minmax(0, 1fr) 270px; }
    .atelier.reduit nav.colonne { overflow: visible; }
    .entete { padding: 18px 20px 0; }
    .entete h1 { font-size: 1.45rem; }
    .entete p { margin-top: 2px; }
    /* Plein écran : l'atelier recouvre le menu de l'application. L'iframe n'est pas rechargée. */
    .plein { position: fixed; inset: 0; z-index: 40; background: var(--canvas); overflow-y: auto; }
    .plein .entete { padding-top: 10px; }
    .plein .entete p { display: none; }
    .colonne { position: sticky; top: 12px; max-height: calc(100vh - 24px); overflow-y: auto; }
    .entete-colonne { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
    .replier { font: inherit; font-size: 1rem; line-height: 1; width: 32px; height: 32px; border: 1px solid var(--line-strong); border-radius: var(--r-sm); background: var(--surface); color: var(--muted); cursor: pointer; }
    .replier:hover { background: var(--sunken); color: var(--ink); }
    .modeles { list-style: none; margin: 12px 0 16px; padding: 0; }
    .modeles li + li { margin-top: 6px; }
    .modele { display: block; width: 100%; text-align: left; font: inherit; cursor: pointer; padding: 10px 12px;
              background: var(--surface); border: 1px solid var(--line); border-left: 4px solid transparent; border-radius: var(--r-sm); }
    .modele:hover { background: var(--sunken); }
    .modele.actif { border-left-color: var(--primary); background: var(--primary-soft); }
    .modele strong { display: block; font-size: .9rem; font-weight: 600; color: var(--ink); }
    .modele .meta { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; font-size: .87rem; color: var(--muted); margin-top: 3px; }
    .document { min-width: 0; }
    .titre h2 { font-size: 1.15rem; }
    .titre p { color: var(--muted); font-size: .87rem; margin-top: 2px; }
    .barre { display: flex; justify-content: space-between; align-items: center; gap: 10px 16px; flex-wrap: wrap; margin-bottom: 10px; }
    .barre .row-wrap { gap: 8px; }
    .bascule { display: inline-flex; border: 1px solid var(--line-strong); border-radius: var(--r-sm); overflow: hidden; }
    .bascule button { font: inherit; font-size: .87rem; font-weight: 550; padding: 8px 12px; border: 0; background: var(--surface); color: var(--muted); cursor: pointer; }
    .bascule button + button { border-left: 1px solid var(--line-strong); }
    .bascule button[aria-pressed='true'] { background: var(--ink); color: #fff; }
    .bascule button:disabled { cursor: not-allowed; opacity: .5; }
    .editeur { height: calc(100vh - 150px); min-height: 640px; }
    .plein .editeur { height: calc(100vh - 130px); }
    .apercu { position: fixed; inset: 0; z-index: 50; background: rgba(23, 35, 26, .55); display: grid; place-items: center; padding: 24px; }
    .apercu .card { width: min(960px, 100%); height: min(90vh, 1100px); display: flex; flex-direction: column; overflow: hidden; }
    .apercu iframe { flex: 1; border: 0; width: 100%; background: var(--sunken); }
    @media (max-width: 1180px) {
      .atelier, .atelier.reduit { grid-template-columns: minmax(0, 1fr); }
      .colonne { position: static; max-height: none; }
    }
    @media (max-width: 720px) { .atelier, .entete { padding-left: 16px; padding-right: 16px; } }
  `],
  template: `
    <div [class.plein]="pleinEcran()">
    <div class="entete">
      <div class="page-head" style="margin-bottom:0">
        <div>
          <h1>Atelier des modèles</h1>
          <p>Mise en page des documents officiels et placement des variables.</p>
        </div>
        <div class="row-wrap">
          @if (nomUtilisateur()) { <span class="faint">Connecté : <strong>{{ nomUtilisateur() }}</strong></span> }
          <button class="btn btn-secondary btn-sm" type="button" [attr.aria-pressed]="pleinEcran()" (click)="pleinEcran.set(!pleinEcran())"
                  [title]="pleinEcran() ? 'Revenir à l\\'affichage normal (Échap)' : 'Masquer le menu pour agrandir le document'">
            {{ pleinEcran() ? 'Quitter le plein écran' : 'Plein écran' }}
          </button>
          <a class="btn btn-secondary btn-sm" [routerLink]="retour()">{{ procedure() ? 'Retour à la procédure' : 'Retour à la bibliothèque' }}</a>
        </div>
      </div>
    </div>

    <div class="atelier" [class.reduit]="modelesReduits()">
      <!-- Colonne de gauche : les modèles -->
      <nav class="colonne" aria-labelledby="titre-modeles">
        @if (modelesReduits()) {
          <button class="replier" type="button" title="Afficher la liste des modèles" aria-label="Afficher la liste des modèles"
                  [attr.aria-expanded]="false" (click)="modelesReduits.set(false)">›</button>
          <h2 id="titre-modeles" class="fichier">Modèles</h2>
        } @else {
        <div class="entete-colonne">
          <h2 id="titre-modeles" style="font-size:1rem">Modèles</h2>
          <button class="replier" type="button" title="Replier la liste pour agrandir le document" aria-label="Replier la liste des modèles"
                  [attr.aria-expanded]="true" (click)="modelesReduits.set(true)">‹</button>
        </div>
        @if (organisationCreation()) {
          <div style="margin-top:12px">
            @if (creation()) {
              <app-creation-modele [organisationId]="organisationCreation()!" [modeles]="modeles()" [procedure]="procedure()"
                                   (cree)="apresCreation($event)" (lie)="apresLiaison($event)" (annule)="creation.set(false)" />
            } @else {
              <button class="btn btn-primary btn-sm btn-block" type="button" (click)="creation.set(true)">Créer le modèle</button>
            }
          </div>
        }
        <ul class="modeles">
          @for (m of modeles(); track m.id) {
            <li>
              <button type="button" class="modele" [class.actif]="m.id === selection()?.id"
                      [attr.aria-current]="m.id === selection()?.id ? 'true' : null" (click)="choisir(m)">
                <strong>{{ m.nom }}</strong>
                <span class="meta">
                  Version {{ m.numeroVersion ?? 1 }}
                  @if (m.verrouille) { <span class="badge badge-warning">Verrouillé</span> }
                  @if (m.id === modeleProcedure()) { <span class="badge badge-success">Cette procédure</span> }
                  @else if ((m.nombreProcedures ?? 0) > 1) { <span class="badge badge-info">Partagé</span> }
                  @else if (m.nombreProcedures) { <span class="badge badge-info">Utilisé</span> }
                </span>
              </button>
            </li>
          } @empty {
            @if (!chargement()) { <li class="faint">Aucun modèle. Importez un fichier Word pour commencer.</li> }
          }
        </ul>
        @if (organisationImport()) {
          <label class="btn btn-secondary btn-sm btn-block" style="cursor:pointer">
            {{ import() ? 'Vérification…' : 'Importer un .docx' }}
            <input class="fichier" type="file" accept=".docx" [disabled]="import()" (change)="importer($event)" />
          </label>
        }
        }
      </nav>

      <!-- Colonne du centre : le document -->
      <section class="document">
        @if (selection(); as m) {
          <div class="barre">
            <div class="titre">
              <h2>{{ m.nom }}</h2>
              <p>
                Version {{ m.numeroVersion ?? 1 }}, modifiée le {{ (m.dateModification ?? m.dateCreation) | date:'dd/MM/yyyy HH:mm' }}@if (m.modifiePar) { par {{ m.modifiePar }}}
                @if (nonEnregistre()) { · <strong style="color:var(--amber)">Modifications non enregistrées</strong> }
              </p>
            </div>
            <div class="row-wrap">
              <div class="bascule" role="group" aria-label="Mode d'ouverture">
                <button type="button" [attr.aria-pressed]="session()?.mode === 'edition'" [disabled]="!!raisonEdition()"
                        [title]="raisonEdition()" (click)="changerMode('edition')">Édition</button>
                <button type="button" [attr.aria-pressed]="session()?.mode === 'lecture'" (click)="changerMode('lecture')">Lecture seule</button>
              </div>
              @if (enEdition()) {
                <button class="btn btn-primary btn-sm" type="button" [disabled]="etatEditeur() !== 'pret'" (click)="enregistrer()">Enregistrer</button>
              }
              <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="apercu()">Aperçu PDF</button>
              @if (gerable()) {
                <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="basculerVerrou()">
                  {{ m.verrouille ? 'Déverrouiller l\\'édition' : 'Verrouiller l\\'édition' }}
                </button>
              }
              <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="telechargerWord()">Télécharger</button>
            </div>
          </div>

          @if (m.verrouille) {
            <div class="alert alert-warning" role="status" style="margin-bottom:12px">
              <strong>Édition verrouillée</strong>@if (m.verrouilleLe) { le {{ m.verrouilleLe | date:'dd/MM/yyyy HH:mm' }}}@if (m.verrouillePar) { par {{ m.verrouillePar }}}.
              On ne peut plus écrire dans le fichier ni y placer de variables.
            </div>
          } @else if (session()?.mode === 'lecture') {
            <div class="alert alert-info" role="status" style="margin-bottom:12px">
              Lecture seule. {{ session()?.raison ?? 'Le document ne peut pas être modifié dans cette session.' }}
            </div>
          }
          @if (analyse()?.inconnues?.length) {
            <div class="alert alert-error" role="status" style="margin-bottom:12px">
              {{ analyse()!.inconnues.length === 1 ? 'Une variable est inconnue et ne sera pas remplie'
                 : analyse()!.inconnues.length + ' variables sont inconnues et ne seront pas remplies' }} (voir « Dans ce modèle »).
            </div>
          }
        }
        @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:12px">{{ message() }}</div> }
        @if (erreur()) { <div class="alert alert-error" role="alert" style="margin-bottom:12px">{{ erreur() }}</div> }

        <div class="editeur">
          <app-editeur-collabora [session]="session()" [glisserActif]="glisserEnCours()"
                                 (etatChange)="etatEditeur.set($event)" (modifie)="nonEnregistre.set($event)"
                                 (enregistre)="apresEnregistrement($event)" />
        </div>
      </section>

      <!-- Colonne de droite : les variables -->
      <aside class="colonne card card-pad">
        <app-panneau-variables [groupes]="groupes()" [analyse]="analyse()" [actif]="insertionActive()"
                               [raisonInactif]="raisonInactif()" [sansVariables]="sansVariables()"
                               (inserer)="inserer($event)" (glisser)="glisserEnCours.set($event)" />
      </aside>
    </div>
    </div>

    @if (apercuUrl(); as url) {
      <div class="apercu" role="dialog" aria-modal="true" aria-label="Aperçu PDF du modèle" (click)="fermerApercu()">
        <div class="card" (click)="$event.stopPropagation()">
          <div class="card-head">
            <strong>Aperçu PDF : chaque variable est remplacée par [son code]</strong>
            <button class="btn btn-secondary btn-sm" type="button" (click)="fermerApercu()">Fermer</button>
          </div>
          <iframe [src]="url" title="Aperçu PDF du modèle"></iframe>
        </div>
      </div>
    }
  `
})
export class AtelierModelesComponent implements OnInit, OnDestroy {
  private service = inject(AdminModeleDocumentService);
  private procedures = inject(AdminProcedureService);
  private profil = inject(ProfilService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private sanitizer = inject(DomSanitizer);
  private editeur = viewChild.required(EditeurCollaboraComponent);

  readonly modeles = signal<ModeleDocument[]>([]);
  readonly selection = signal<ModeleDocument | null>(null);
  readonly modeDemande = signal<ModeEdition>('edition');
  readonly session = signal<SessionEdition | null>(null);
  readonly groupes = signal<GroupeVariables[]>([]);
  readonly analyse = signal<AnalyseModele | null>(null);
  readonly etatEditeur = signal<EtatEditeur>('vide');
  readonly nonEnregistre = signal(false);
  readonly glisserEnCours = signal(false);
  readonly chargement = signal(true);
  readonly occupe = signal(false);
  readonly import = signal(false);
  readonly creation = signal(false);
  readonly message = signal('');
  readonly erreur = signal('');
  readonly procedure = signal<string | null>(null);
  readonly modeleProcedure = signal<string | null>(null);
  readonly apercuUrl = signal<SafeResourceUrl | null>(null);
  /** L'atelier recouvre le menu de l'application, pour agrandir le document. */
  readonly pleinEcran = signal(false);
  /** La colonne « Modèles » est repliée, pour agrandir le document. */
  readonly modelesReduits = signal(false);
  private urlBlob: string | null = null;
  private apercuApresEnregistrement = false;
  private organisationParametre = signal<string | null>(null);

  readonly nomUtilisateur = computed(() => this.profil.moi()?.nom ?? '');
  /** Organisations où je gère les modèles. */
  private mesOrganisations = computed(() => [...new Set(this.profil.affectations()
    .filter(a => ['ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE'].includes(a.profilCode)).map(a => a.organisationId))]);
  readonly organisationImport = computed(() => this.organisationParametre() ?? this.selection()?.organisationId ?? this.mesOrganisations()[0] ?? null);
  readonly organisationCreation = computed(() => this.organisationParametre() ?? this.mesOrganisations()[0] ?? null);
  /** La liste ne contient que les modèles de mes organisations : je peux les gérer. */
  readonly gerable = computed(() => !!this.selection() && this.modeles().some(m => m.id === this.selection()!.id));
  readonly enEdition = computed(() => this.session()?.mode === 'edition');
  readonly insertionActive = computed(() => this.enEdition() && this.etatEditeur() === 'pret');
  readonly raisonEdition = computed(() => !this.gerable() ? 'Votre profil permet seulement de consulter ce modèle.'
    : this.selection()?.verrouille ? 'Édition verrouillée.'
    : (this.selection()?.nombreProcedures ?? 0) > 1 ? 'Modèle partagé par plusieurs procédures : créez une copie depuis la procédure pour le modifier.' : '');
  /** Pourquoi le panneau ne propose aucune variable ; vide quand il montre les champs de la procédure. */
  readonly sansVariables = computed(() => {
    if (!this.procedure()) return 'Ouvrez ce modèle depuis sa procédure pour insérer ses champs.';
    if (!this.selection()) return '';
    if (this.selection()!.id !== this.modeleProcedure()) {
      return 'Ce modèle n\'est pas celui de la procédure. Ouvrez le modèle de la procédure, ou créez-le, pour insérer ses champs.';
    }
    return this.groupes().length ? '' : 'La procédure n\'a encore aucun champ. Ajoutez des champs à ses opérations, puis rouvrez le modèle.';
  });
  readonly raisonInactif = computed(() => {
    const s = this.session();
    if (!s) return 'Choisissez un modèle.';
    if (this.selection()?.verrouille) return 'L\'édition est verrouillée : on ne peut plus placer de variables.';
    if (s.mode === 'lecture') return s.raison ?? 'Le modèle est ouvert en lecture seule.';
    return this.etatEditeur() === 'erreur' ? 'L\'éditeur n\'est pas disponible.' : 'Le document est en cours d\'ouverture…';
  });
  readonly retour = computed(() => this.procedure() ? ['/admin/procedures', this.procedure()!, 'versions'] : ['/admin/modeles-document']);

  ngOnInit(): void {
    const p = this.route.snapshot.queryParamMap;
    this.procedure.set(p.get('procedure'));
    this.organisationParametre.set(p.get('organisation'));
    const aOuvrir = p.get('modele');
    const demarrer = () => this.chargerListe(() => {
      const id = aOuvrir ?? this.modeleProcedure();
      const m = this.modeles().find(x => x.id === id) ?? (id ? null : this.modeles()[0]);
      if (m) this.choisir(m);
      else if (id) this.erreur.set('Ce modèle n\'est pas dans votre bibliothèque.');
    });
    // Le modèle de la procédure d'abord : lui seul reçoit les champs de la procédure.
    if (this.procedure()) {
      this.procedures.modeleActe(this.procedure()!).subscribe({
        next: a => { this.modeleProcedure.set(a.modeleId); demarrer(); },
        error: () => demarrer()
      });
    } else {
      demarrer();
    }
  }

  ngOnDestroy(): void {
    this.fermerApercu();
  }

  /** Échap ferme d'abord l'aperçu, puis quitte le plein écran. */
  @HostListener('document:keydown.escape')
  echap(): void {
    if (this.apercuUrl()) this.fermerApercu();
    else this.pleinEcran.set(false);
  }

  choisir(m: ModeleDocument): void {
    this.message.set('');
    this.erreur.set('');
    this.selection.set(m);
    this.router.navigate([], { queryParams: { modele: m.id }, queryParamsHandling: 'merge', replaceUrl: true });
    this.groupes.set([]);
    if (this.procedure() && m.id === this.modeleProcedure()) {
      this.service.variables(m.id, this.procedure()).subscribe({ next: g => this.groupes.set(g), error: () => this.groupes.set([]) });
    }
    this.ouvrir(m);
  }

  changerMode(mode: ModeEdition): void {
    this.message.set('');
    this.modeDemande.set(mode);
    const m = this.selection();
    if (m) this.ouvrir(m);
  }

  enregistrer(): void {
    this.editeur().enregistrer();
  }

  inserer(texte: string): void {
    this.editeur().inserer(texte);
  }

  apresEnregistrement(succes: boolean): void {
    if (!succes) {
      this.apercuApresEnregistrement = false;
      this.erreur.set('L\'enregistrement a échoué. Vos modifications sont toujours dans l\'éditeur.');
      return;
    }
    this.nonEnregistre.set(false);
    this.erreur.set('');
    const m = this.selection();
    if (!m) return;
    this.chargerListe();
    this.chargerAnalyse(m.id);
    if (this.apercuApresEnregistrement) {
      this.apercuApresEnregistrement = false;
      this.afficherApercu(m);
    } else {
      this.message.set('Modèle enregistré.');
    }
  }

  /** Enregistre d'abord les modifications en cours : l'aperçu montre le document enregistré. */
  apercu(): void {
    const m = this.selection();
    if (!m) return;
    this.erreur.set('');
    if (this.insertionActive() && this.nonEnregistre()) {
      this.apercuApresEnregistrement = true;
      this.editeur().enregistrer();
    } else {
      this.afficherApercu(m);
    }
  }

  fermerApercu(): void {
    if (this.urlBlob) URL.revokeObjectURL(this.urlBlob);
    this.urlBlob = null;
    this.apercuUrl.set(null);
  }

  basculerVerrou(): void {
    const m = this.selection();
    if (!m) return;
    const verrouiller = !m.verrouille;
    this.occupe.set(true);
    this.erreur.set('');
    this.service.verrouiller(m.id, verrouiller).subscribe({
      next: () => {
        this.occupe.set(false);
        this.chargerListe(() => {
          const maj = this.modeles().find(x => x.id === m.id);
          if (maj) { this.selection.set(maj); this.ouvrir(maj); }
          this.message.set(verrouiller ? 'Édition verrouillée : le modèle s\'ouvre désormais en lecture seule pour tout le monde.'
            : 'Édition déverrouillée : le modèle peut de nouveau être modifié.');
        });
      },
      error: e => { this.occupe.set(false); this.erreur.set(messageErreur(e, 'Le verrou n\'a pas pu être changé.')); }
    });
  }

  telechargerWord(): void {
    const m = this.selection();
    if (!m) return;
    this.occupe.set(true);
    this.service.fichier(m.id).subscribe({
      next: b => { this.occupe.set(false); telecharger(b, m.fichierNom); },
      error: () => { this.occupe.set(false); this.erreur.set('Le fichier n\'a pas pu être téléchargé.'); }
    });
  }

  importer(event: Event): void {
    const champ = event.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    const organisation = this.organisationImport();
    if (!fichier || !organisation) return;
    this.erreur.set(this.service.verifier(fichier));
    if (this.erreur()) return;
    this.import.set(true);
    const code = this.procedure();
    if (code) {
      // Depuis une procédure, le fichier importé devient son modèle.
      this.procedures.creerModeleActe(code, { source: 'IMPORT', fichier }).subscribe({
        next: a => { this.import.set(false); this.apresLiaison(a, 'importé'); },
        error: e => { this.import.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être importé.')); }
      });
      return;
    }
    this.service.creer({ organisationId: organisation, nom: '', source: 'IMPORT', fichier }).subscribe({
      next: m => { this.import.set(false); this.apresCreation(m, `Modèle « ${m.nom} » importé.`); },
      error: e => { this.import.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être importé.')); }
    });
  }

  apresCreation(m: ModeleDocument, texte = `Modèle « ${m.nom} » créé. Mettez-le en page puis enregistrez.`): void {
    this.creation.set(false);
    this.chargerListe(() => {
      this.choisir(this.modeles().find(x => x.id === m.id) ?? m);
      this.message.set(texte);
    });
  }

  /** Un modèle vient d'être créé ou importé pour la procédure, et lui est lié : on l'ouvre avec ses champs. */
  apresLiaison(a: ModeleActe, action = 'créé'): void {
    this.creation.set(false);
    this.modeleProcedure.set(a.modeleId);
    this.chargerListe(() => {
      const m = this.modeles().find(x => x.id === a.modeleId);
      if (!m) return;
      this.choisir(m);
      this.message.set(`Modèle « ${m.nom} » ${action} et lié à la procédure. Insérez ses champs, puis enregistrez.`);
    });
  }

  // ------------------------------------------------------------------

  private ouvrir(m: ModeleDocument): void {
    this.nonEnregistre.set(false);
    this.service.edition(m.id, this.modeDemande()).subscribe({
      next: s => { this.session.set(s); this.editeur().ouvrir(); },
      error: e => { this.session.set(null); this.editeur().fermer(); this.erreur.set(messageErreur(e, 'L\'éditeur n\'a pas pu être ouvert.')); }
    });
    this.chargerAnalyse(m.id);
  }

  private chargerAnalyse(id: string): void {
    this.service.analyse(id, this.procedure()).subscribe({ next: a => this.analyse.set(a), error: () => this.analyse.set(null) });
  }

  private chargerListe(ensuite?: () => void): void {
    this.service.lister().subscribe({
      next: l => {
        this.modeles.set(l ?? []);
        this.chargement.set(false);
        const id = this.selection()?.id;
        const maj = id ? this.modeles().find(x => x.id === id) : undefined;
        if (maj) this.selection.set(maj);
        ensuite?.();
      },
      error: e => { this.chargement.set(false); this.erreur.set(messageErreur(e, 'Les modèles n\'ont pas pu être chargés.')); }
    });
  }

  private afficherApercu(m: ModeleDocument): void {
    this.occupe.set(true);
    this.service.apercu(m.id).subscribe({
      next: b => {
        this.occupe.set(false);
        this.fermerApercu();
        this.urlBlob = URL.createObjectURL(new Blob([b], { type: 'application/pdf' }));
        this.apercuUrl.set(this.sanitizer.bypassSecurityTrustResourceUrl(this.urlBlob));
      },
      error: e => { this.occupe.set(false); this.erreur.set(messageErreur(e, 'L\'aperçu n\'a pas pu être produit.')); }
    });
  }
}
