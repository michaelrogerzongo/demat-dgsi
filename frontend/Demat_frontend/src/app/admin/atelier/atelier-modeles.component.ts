import { Component, HostListener, OnDestroy, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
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
  imports: [DatePipe, FormsModule, RouterLink, EditeurCollaboraComponent, PanneauVariablesComponent, CreationModeleComponent],
  styles: [`
    .atelier { max-width: 1600px; margin: 0 auto; padding: 18px 20px 20px; }
    /* Plein écran : l'atelier recouvre le menu de l'application. L'iframe n'est pas rechargée. */
    .plein { position: fixed; inset: 0; z-index: 40; background: var(--canvas); overflow-y: auto; }
    .plein .atelier { max-width: none; padding-top: 10px; }
    .tete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px 16px; margin-bottom: 12px; }
    .tete h1 { font-size: 1.45rem; }
    .tete .back { margin: 0 0 2px; }
    .plein .tete .back { display: none; }

    .commandes { margin-bottom: 16px; }
    .ouvert { display: flex; align-items: center; gap: 14px; flex: 1 1 380px; min-width: 0; }
    .word { display: grid; place-items: center; flex: none; width: 42px; height: 42px; border-radius: var(--r-md); background: var(--info-soft); color: var(--info); font-size: 1.2rem; font-weight: 800; }
    .choix { flex: 1; min-width: 0; max-width: 460px; }
    .choix .input { font-weight: 650; }
    .barre { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 10px 18px; }
    .etat { flex: 1 1 200px; min-width: 0; color: var(--muted); font-size: .87rem; }
    .etat strong { color: var(--amber); }
    .bascule { display: inline-flex; border: 1px solid var(--line-strong); border-radius: var(--r-sm); overflow: hidden; }
    .bascule button { font: inherit; font-size: .88rem; font-weight: 650; min-height: 32px; padding: 5px 12px; border: 0; background: var(--surface); color: var(--muted); cursor: pointer; }
    .bascule button + button { border-left: 1px solid var(--line-strong); }
    .bascule button[aria-pressed='true'] { background: var(--primary-soft); color: var(--primary); }
    .bascule button:disabled { cursor: not-allowed; opacity: .5; }
    .importer { cursor: pointer; }
    .creation { max-width: 720px; margin-bottom: 16px; }
    .alert { margin-bottom: 12px; }

    .plan { display: grid; grid-template-columns: minmax(0, 1fr) 280px; gap: 16px; align-items: start; }
    .document { min-width: 0; }
    .variables { position: sticky; top: 12px; max-height: calc(100vh - 24px); overflow-y: auto; padding: 18px; }
    .editeur { height: calc(100vh - 60px); min-height: 640px; }
    .plein .editeur { height: calc(100vh - 210px); }
    .apercu { position: fixed; inset: 0; z-index: 50; background: rgba(23, 35, 26, .55); display: grid; place-items: center; padding: 24px; }
    .apercu .card { width: min(960px, 100%); height: min(90vh, 1100px); display: flex; flex-direction: column; overflow: hidden; }
    .apercu iframe { flex: 1; border: 0; width: 100%; background: var(--sunken); }
    @media (max-width: 1180px) {
      .plan { grid-template-columns: minmax(0, 1fr); }
      .variables { position: static; max-height: none; }
    }
    @media (max-width: 720px) {
      .atelier { padding: 16px; }
      .barre { padding: 12px; }
      .bascule { width: 100%; }
      .bascule button { flex: 1; min-height: 42px; }
      .etat { flex-basis: 100%; }
      .barre > .btn { flex: 1 1 40%; }
      .barre > .btn-primary { flex-basis: 100%; }
      .outils .row-wrap, .outils .row-wrap > * { flex: 1 1 auto; }
    }
  `],
  template: `
    <div [class.plein]="pleinEcran()">
    <div class="atelier">
      <div class="tete">
        <div>
          <a class="back" [routerLink]="retour()">← {{ procedure() ? 'Retour à la procédure' : 'Modèles de documents' }}</a>
          <h1>Atelier des modèles</h1>
        </div>
        <button class="btn btn-secondary btn-sm" type="button" [attr.aria-pressed]="pleinEcran()" (click)="pleinEcran.set(!pleinEcran())"
                [title]="pleinEcran() ? 'Revenir à l\\'affichage normal (Échap)' : 'Masquer le menu pour agrandir le document'">
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" /></svg>{{ pleinEcran() ? 'Quitter le plein écran' : 'Plein écran' }}
        </button>
      </div>

      <!-- Le modèle ouvert et ses commandes -->
      <div class="card cadre commandes">
        <div class="outils">
          <div class="ouvert">
            <span class="word" aria-hidden="true">W</span>
            <div class="choix">
              <select class="input" aria-label="Modèle ouvert" [ngModel]="selection()?.id ?? null" (ngModelChange)="choisirId($event)">
                @if (!selection()) { <option [ngValue]="null">{{ chargement() ? 'Chargement…' : modeles().length ? 'Choisir un modèle' : 'Aucun modèle' }}</option> }
                @for (m of modeles(); track m.id) { <option [ngValue]="m.id">{{ m.nom }}{{ precision(m) }}</option> }
              </select>
            </div>
          </div>
          <div class="row-wrap">
            @if (organisationCreation()) {
              <button class="btn btn-secondary btn-sm" type="button" [attr.aria-expanded]="creation()" (click)="creation.set(!creation())"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Créer un modèle</button>
            }
            @if (organisationImport()) {
              <label class="btn btn-secondary btn-sm importer">
                {{ import() ? 'Vérification…' : 'Importer un .docx' }}
                <input class="fichier" type="file" accept=".docx" [disabled]="import()" (change)="importer($event)" />
              </label>
            }
          </div>
        </div>
        @if (selection(); as m) {
          <div class="barre">
            <div class="bascule" role="group" aria-label="Mode d'ouverture">
              <button type="button" [attr.aria-pressed]="session()?.mode === 'edition'" [disabled]="!!raisonEdition()"
                      [title]="raisonEdition()" (click)="changerMode('edition')">Édition</button>
              <button type="button" [attr.aria-pressed]="session()?.mode === 'lecture'" (click)="changerMode('lecture')">Lecture seule</button>
            </div>
            <div class="etat">
              Version {{ m.numeroVersion ?? 1 }}, modifiée le {{ (m.dateModification ?? m.dateCreation) | date:'dd/MM/yyyy HH:mm' }}@if (m.modifiePar) { par {{ m.modifiePar }}}
              @if (nonEnregistre()) { · <strong>Modifications non enregistrées</strong> }
            </div>
            @if (gerable()) {
              <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="basculerVerrou()"
                      [attr.aria-label]="m.verrouille ? 'Déverrouiller l\\'édition' : 'Verrouiller l\\'édition'">
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3" /></svg>{{ m.verrouille ? 'Déverrouiller' : 'Verrouiller' }}
              </button>
            }
            <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="telechargerWord()">Télécharger</button>
            <button class="btn btn-secondary btn-sm" type="button" [disabled]="occupe()" (click)="apercu()">Aperçu PDF</button>
            @if (enEdition()) {
              <button class="btn btn-primary btn-sm" type="button" [disabled]="etatEditeur() !== 'pret'" (click)="enregistrer()">Enregistrer</button>
            }
          </div>
        }
      </div>

      @if (creation() && organisationCreation()) {
        <div class="creation">
          <app-creation-modele [organisationId]="organisationCreation()!" [modeles]="modeles()" [procedure]="procedure()"
                               (cree)="apresCreation($event)" (lie)="apresLiaison($event)" (annule)="creation.set(false)" />
        </div>
      }

      <div class="plan">
      <section class="document" aria-label="Document">
        @if (selection(); as m) {
          @if (m.verrouille) {
            <div class="alert alert-warning" role="status">
              <strong>Édition verrouillée</strong>@if (m.verrouilleLe) { le {{ m.verrouilleLe | date:'dd/MM/yyyy HH:mm' }}}@if (m.verrouillePar) { par {{ m.verrouillePar }}}.
              On ne peut plus écrire dans le fichier ni y placer de variables.
            </div>
          } @else if (session()?.mode === 'lecture') {
            <div class="alert alert-info" role="status">
              Lecture seule. {{ session()?.raison ?? 'Le document ne peut pas être modifié dans cette session.' }}
            </div>
          }
          @if (analyse()?.inconnues?.length) {
            <div class="alert alert-error" role="status">
              {{ analyse()!.inconnues.length === 1 ? 'Une variable est inconnue et ne sera pas remplie'
                 : analyse()!.inconnues.length + ' variables sont inconnues et ne seront pas remplies' }} (voir « Dans ce modèle »).
            </div>
          }
        }
        @if (message()) { <div class="alert alert-info" role="status">{{ message() }}</div> }
        @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }

        <div class="editeur">
          <app-editeur-collabora [session]="session()" [glisserActif]="glisserEnCours()"
                                 (etatChange)="etatEditeur.set($event)" (modifie)="nonEnregistre.set($event)"
                                 (enregistre)="apresEnregistrement($event)" />
        </div>
      </section>

      <!-- Colonne de droite : les variables -->
      <aside class="variables card">
        <app-panneau-variables [groupes]="groupes()" [analyse]="analyse()" [actif]="insertionActive()"
                               [raisonInactif]="raisonInactif()" [sansVariables]="sansVariables()"
                               (inserer)="inserer($event)" (glisser)="glisserEnCours.set($event)" />
      </aside>
      </div>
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
  private urlBlob: string | null = null;
  private apercuApresEnregistrement = false;
  private organisationParametre = signal<string | null>(null);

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

  choisirId(id: string | null): void {
    const m = this.modeles().find(x => x.id === id);
    if (m) this.choisir(m);
  }

  /** Ce qui distingue un modèle dans la liste. */
  precision(m: ModeleDocument): string {
    return (m.id === this.modeleProcedure() ? ' · cette procédure' : (m.nombreProcedures ?? 0) > 1 ? ' · partagé' : m.nombreProcedures ? ' · utilisé' : '')
      + (m.verrouille ? ' · verrouillé' : '');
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
