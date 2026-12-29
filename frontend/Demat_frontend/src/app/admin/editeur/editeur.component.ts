import { Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { CdkDrag, CdkDragDrop, CdkDropList, CdkDropListGroup } from '@angular/cdk/drag-drop';
import { AdminEditeurService } from '../../core/services/admin-editeur.service';
import { AdminReferentielService } from '../../core/services/admin-referentiel.service';
import { AdminUtilisateurService } from '../../core/services/admin-utilisateur.service';
import { AdminProcedureVersionService } from '../../core/services/admin-procedure-version.service';
import { AdminProcedureService, messageErreur } from '../../core/services/admin-procedure.service';
import {
  ChampContenu,
  ChampCreation,
  ContenuVersion,
  DragDonnees,
  DropChampEvent,
  EditeurTypes,
  OperationContenu,
  PanneauMode,
  SauvegardeChamp,
  SauvegardeOperation,
  Selection
} from '../../core/models/editeur.model';
import { RegleEscaladeVue, TypeDocumentVue } from '../../core/models/referentiel.model';
import { UtilisateurVue } from '../../core/models/utilisateur.model';
import { OperationBlocComponent } from './operation-bloc.component';
import { ProprietesPanneauComponent } from './proprietes-panneau.component';
import {
  codeDepuisLibelle,
  deplacerChamp,
  reordonnerChamps,
  reordonnerOperations
} from './editeur-logique';

@Component({
  selector: 'app-editeur',
  imports: [
    RouterLink,
    CdkDrag,
    CdkDropList,
    CdkDropListGroup,
    OperationBlocComponent,
    ProprietesPanneauComponent
  ],
  template: `
    <div class="page">
      <p style="margin-bottom:14px">
        <a [routerLink]="['/admin/procedures', code, 'versions']">← Versions de {{ code }}</a>
      </p>

      <div class="page-head">
        <div>
          <h1>{{ libelle() || code }} — version {{ numero }}</h1>
          <p>Cliquez sur une opération pour gérer ses agents et ses champs.{{ lectureSeule() ? '' : ' Glissez une ligne pour changer l\\'ordre.' }}</p>
        </div>
        @if (contenu()) {
          <div class="row-wrap">
            <span class="badge" [class]="badgeStatut()">{{ labelStatut() }}</span>
            @if (!lectureSeule()) {
              <button class="btn btn-primary" type="button" [disabled]="enCours()" (click)="publier()">Publier cette version</button>
            }
          </div>
        }
      </div>

      @if (message()) {
        <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div>
      }
      @if (erreur()) {
        <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreur() }}</div>
      }

      @if (lectureSeule()) {
        <div class="alert alert-warning verrou" role="status">
          <span>{{ raisonVerrou() }}</span>
          @if (configurable()) {
            <button class="btn btn-primary btn-sm" type="button" [disabled]="enCours()" (click)="modifierProcedure()">Modifier la procédure</button>
          }
        </div>
      }

      @if (chargement()) {
        <div class="card card-pad"><div class="empty">Chargement…</div></div>
      } @else if (contenu()) {
        <div class="editeur" [class.avec-panneau]="selection() !== null" cdkDropListGroup>
          <section class="card operations">
            <div class="circuit-entete">
              <h2>Opérations</h2>
              @if (configurable()) {
                <button type="button" class="btn btn-primary" [disabled]="enCours()"
                        (click)="nouvelleOperation()">+ Ajouter une opération</button>
              }
            </div>
            <div role="table" aria-label="Opérations">
            @if (operations().length > 0) {
              <div class="colonnes" role="row">
                <span role="columnheader">N°</span><span role="columnheader">Opération</span><span class="large" role="columnheader">Type</span>
                <span role="columnheader">Champs</span><span class="large" role="columnheader">Agents</span><span class="large" role="columnheader">Délai</span><span></span>
              </div>
            }
            <div class="circuit-liste"
                 cdkDropList [cdkDropListData]="operations()"
                 [cdkDropListEnterPredicate]="peutEntrerOperation"
                 (cdkDropListDropped)="dropOperation($event)">
              @for (op of operations(); track op.id) {
                <app-operation-bloc
                  cdkDrag
                  [cdkDragData]="donneesOperation(op)"
                  [cdkDragDisabled]="lectureSeule()"
                  [operation]="op"
                  [selection]="selection()"
                  [libellesTypes]="libellesTypes()"
                  [lectureSeule]="lectureSeule()"
                  [ouverte]="ouvertes().has(op.code)"
                  [peutAjouter]="configurable() && !enCours()"
                  [agents]="agentsDisponibles()"
                  (changerAgents)="remplacerIntervenants(op, $event)"
                  (basculer)="basculer($event.code)"
                  (selectionnerOperation)="selectionnerOperation($event)"
                  (selectionnerChamp)="selectionnerChamp($event)"
                  (ajouterChamp)="nouveauChamp($event)"
                  (deposerChamp)="dropChamp($event)">
                </app-operation-bloc>
              } @empty {
                <div>
                  <div class="empty">Aucune opération. Commencez par une opération de type « Saisie » : c'est le formulaire du citoyen.</div>
                </div>
              }
            </div>
            </div>
          </section>

          @if (selection() !== null) {
          <aside #panneau>
            <app-proprietes-panneau
              [mode]="modePanneau()"
              [types]="types()"
              [reglesEscalade]="reglesEscalade()"
              [typesDocuments]="typesDocuments()"
              [lectureSeule]="lectureSeule()"
              [enCours]="enCours()"
              (enregistrerOperation)="enregistrerOperation($event)"
              (enregistrerChamp)="enregistrerChamp($event)"
              (remplacerDocumentsExiges)="onRemplacerDocumentsExiges($event)"
              (supprimer)="supprimerSelection()"
              (annuler)="annulerSelection()">
            </app-proprietes-panneau>
          </aside>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .editeur {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 16px;
      align-items: start;
    }
    .operations { container: operations / inline-size; --colonnes-operations: 24px minmax(0, 1fr) 110px 62px 56px 50px 88px; overflow: hidden; }
    .colonnes { display: grid; grid-template-columns: var(--colonnes-operations); gap: 12px; padding: 10px 18px; background: var(--sunken); border-block: 1px solid var(--line); color: var(--muted); font-size: .87rem; font-weight: 600; }
    @container operations (max-width: 620px) {
      .colonnes, .circuit-liste { --colonnes-operations: 24px minmax(0, 1fr) 62px 88px; }
      .large { display: none; }
    }
    @media (min-width: 1101px) {
      .avec-panneau { grid-template-columns: minmax(0, 1fr) 340px; }
      .editeur > aside { position: sticky; top: 12px; max-height: calc(100vh - 24px); overflow-y: auto; padding: 1px; }
    }
    .circuit-entete {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      flex-wrap: wrap;
      padding: 14px 18px;
    }
    .circuit-entete h2 { margin: 0; font-size: 1rem; }
    .circuit-liste { min-height: 40px; }
    .verrou {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      flex-wrap: wrap;
      margin-bottom: 18px;
    }
  `]
})
export class EditeurComponent implements OnInit {
  private admin = inject(AdminEditeurService);
  private referentiel = inject(AdminReferentielService);
  private utilisateurs = inject(AdminUtilisateurService);
  private procedures = inject(AdminProcedureService);
  private versions = inject(AdminProcedureVersionService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  code = '';
  numero = 0;

  private panneau = viewChild<ElementRef<HTMLElement>>('panneau');

  readonly types = signal<EditeurTypes | null>(null);
  readonly reglesEscalade = signal<RegleEscaladeVue[]>([]);
  readonly typesDocuments = signal<TypeDocumentVue[]>([]);
  readonly agentsDisponibles = signal<UtilisateurVue[]>([]);
  readonly contenu = signal<ContenuVersion | null>(null);
  readonly selection = signal<Selection | null>(null);
  readonly chargement = signal(true);
  readonly enCours = signal(false);
  readonly erreur = signal('');
  readonly message = signal('');

  readonly configurable = signal(false);
  readonly libelle = signal('');
  /** Codes des opérations dépliées (le code reste le même d'une version à l'autre). */
  readonly ouvertes = signal<ReadonlySet<string>>(new Set());
  readonly operations = computed<OperationContenu[]>(() => this.contenu()?.operations ?? []);
  readonly lectureSeule = computed(() => !this.configurable() || this.contenu()?.modifiable === false);
  readonly raisonVerrou = computed(() => !this.configurable()
    ? 'Consultation seule : le manager de la procédure la configure.'
    : 'Cette version est publiée ou archivée. Les agents se changent ici directement ; les autres modifications iront dans une nouvelle version, créée automatiquement.');
  readonly libellesTypes = computed<Record<string, string>>(() => {
    const m: Record<string, string> = {};
    const t = this.types();
    if (t) {
      for (const x of t.typesChamp) { m[x.code] = x.libelle; }
      for (const x of t.typesOperation) { m[x.code] = x.libelle; }
    }
    return m;
  });
  readonly modePanneau = computed<PanneauMode>(() => {
    const s = this.selection();
    if (!s) { return { kind: 'vide' }; }
    if (s.kind === 'creation-operation') { return { kind: 'nouvelle-operation' }; }
    if (s.kind === 'creation-champ') { return { kind: 'nouveau-champ', operationId: s.operationId }; }
    if (s.kind === 'operation') {
      const op = this.operations().find(o => o.id === s.id);
      return op ? { kind: 'operation', operation: op } : { kind: 'vide' };
    }
    const trouve = this.trouverChamp(s.id);
    return trouve ? { kind: 'champ', champ: trouve.champ, operationId: trouve.operationId } : { kind: 'vide' };
  });

  ngOnInit(): void {
    this.code = this.route.snapshot.paramMap.get('code') ?? '';
    const num = this.route.snapshot.paramMap.get('numero');
    this.numero = num ? parseInt(num, 10) : 0;
    const params = this.route.snapshot.queryParamMap;
    const operation = params.get('operation');
    if (operation) { this.ouvrir(operation); }
    this.charger(params.get('ajouter') === 'operation' ? () => this.nouvelleOperation() : undefined);
  }

  basculer(code: string): void {
    const s = new Set(this.ouvertes());
    if (!s.delete(code)) { s.add(code); }
    this.ouvertes.set(s);
  }

  private ouvrir(code: string): void {
    this.ouvertes.update(s => new Set(s).add(code));
  }

  /** @param ensuite action à faire une fois le contenu chargé, si la version est modifiable */
  private charger(ensuite?: () => void): void {
    this.chargement.set(true);
    forkJoin({
      procedure: this.procedures.consulter(this.code),
      types: this.admin.types(),
      contenu: this.admin.contenu(this.code, this.numero),
      regles: this.referentiel.listerReglesEscalade().pipe(catchError(() => of([]))),
      docs: this.referentiel.listerTypesDocuments().pipe(catchError(() => of([]))),
      agents: this.utilisateurs.lister('AGENT').pipe(catchError(() => of([])))
    }).subscribe({
      next: ({ procedure, types, contenu, regles, docs, agents }) => {
        this.configurable.set(procedure.configurable === true);
        this.libelle.set(procedure.libelle);
        this.types.set(types);
        this.contenu.set(contenu);
        this.reglesEscalade.set(regles);
        this.typesDocuments.set(docs);
        this.agentsDisponibles.set(agents);
        this.chargement.set(false);
        if (ensuite && !this.lectureSeule()) { ensuite(); }
      },
      error: err => {
        this.erreur.set(messageErreur(err, 'Le contenu n\'a pas pu être chargé.'));
        this.chargement.set(false);
      }
    });
  }

  modifierProcedure(ensuite?: () => void): void {
    this.enCours.set(true);
    this.versions.ouvrirBrouillon(this.code).subscribe({
      next: v => {
        this.enCours.set(false);
        this.numero = v.versionNumero;
        this.selection.set(null);
        this.message.set(`Vous modifiez la version ${v.versionNumero}. La version publiée reste en vigueur jusqu'à la publication de celle-ci.`);
        void this.router.navigate(['/admin/procedures', this.code, 'versions', v.versionNumero, 'editeur']);
        this.charger(ensuite);
      },
      error: err => { this.erreur.set(messageErreur(err, 'La nouvelle version n\'a pas pu être ouverte.')); this.enCours.set(false); }
    });
  }

  publier(): void {
    this.enCours.set(true);
    this.erreur.set('');
    this.versions.publier(this.code, this.numero).subscribe({
      next: () => this.router.navigate(['/admin/procedures', this.code, 'versions']),
      error: err => { this.erreur.set(messageErreur(err, 'La publication a échoué.')); this.enCours.set(false); }
    });
  }

  private rafraichir(): void {
    this.admin.contenu(this.code, this.numero).subscribe({
      next: c => {
        this.contenu.set(c);
        this.validerSelection();
      },
      error: err => this.erreur.set(messageErreur(err, 'Le contenu n\'a pas pu être rechargé.'))
    });
  }

  selectionnerOperation(op: OperationContenu): void {
    this.selection.set({ kind: 'operation', id: op.id });
    this.message.set('');
    this.montrerPanneau();
  }

  selectionnerChamp(c: ChampContenu): void {
    this.selection.set({ kind: 'champ', id: c.id });
    this.message.set('');
    this.montrerPanneau();
  }

  /** Sur une version figée, ouvre d'abord la nouvelle version. */
  nouvelleOperation(): void {
    if (this.lectureSeule()) {
      if (this.configurable()) { this.modifierProcedure(() => this.nouvelleOperation()); }
      return;
    }
    this.selection.set({ kind: 'creation-operation' });
    this.montrerPanneau(true);
  }

  /** Sur une version figée, ouvre d'abord la nouvelle version, sur la même opération. */
  nouveauChamp(op: OperationContenu): void {
    if (this.lectureSeule()) {
      if (this.configurable()) {
        this.modifierProcedure(() => {
          const copie = this.operations().find(o => o.code === op.code);
          if (copie) { this.nouveauChamp(copie); }
        });
      }
      return;
    }
    this.ouvrir(op.code);
    this.selection.set({ kind: 'creation-champ', operationId: op.id });
    this.montrerPanneau(true);
  }

  /** Sur petit écran, le panneau est sous la liste : on l'amène à l'écran. */
  private montrerPanneau(saisir = false): void {
    setTimeout(() => {
      const el = this.panneau()?.nativeElement;
      if (!el) { return; }
      if (window.matchMedia('(max-width: 1100px)').matches) { el.scrollIntoView({ block: 'start' }); }
      if (saisir) { el.querySelector<HTMLElement>('input, select')?.focus({ preventScroll: true }); }
    });
  }

  annulerSelection(): void {
    this.selection.set(null);
  }

  private validerSelection(): void {
    const s = this.selection();
    if (!s) { return; }
    if (s.kind === 'operation' && !this.operations().some(o => o.id === s.id)) {
      this.selection.set(null);
    } else if (s.kind === 'champ' && !this.trouverChamp(s.id)) {
      this.selection.set(null);
    }
  }

  private trouverChamp(champId: string): { champ: ChampContenu; operationId: string } | null {
    for (const op of this.operations()) {
      const champ = op.champs.find(c => c.id === champId);
      if (champ) { return { champ, operationId: op.id }; }
    }
    return null;
  }

  readonly peutEntrerOperation = (drag: CdkDrag): boolean => {
    const d = drag.data as DragDonnees | undefined;
    return d?.kind === 'operation';
  };

  donneesOperation(op: OperationContenu): DragDonnees {
    return { kind: 'operation', id: op.id };
  }

  dropOperation(e: CdkDragDrop<OperationContenu[]>): void {
    if (this.lectureSeule() || e.previousIndex === e.currentIndex) { return; }
    const data = e.item.data as DragDonnees | undefined;
    if (data?.kind !== 'operation') { return; }

    const ops = reordonnerOperations(this.operations(), e.previousIndex, e.currentIndex);
    this.majOperations(ops);
    this.admin.reordonnerOperations(this.code, this.numero, ops.map(o => o.id)).subscribe({
      next: serveur => { this.majOperations(serveur); },
      error: err => {
        this.erreur.set(messageErreur(err, 'Le nouvel ordre n\'a pas pu être enregistré.'));
        this.rafraichir();
      }
    });
  }

  dropChamp(e: DropChampEvent): void {
    if (this.lectureSeule()) { return; }
    const { donnees, operationCibleId, courantIndex } = e;

    if (donnees.kind !== 'champ') { return; }

    if (donnees.operationId === operationCibleId) {
      if (e.precedentIndex === e.courantIndex) { return; }
      const ops = reordonnerChamps(this.operations(), operationCibleId, e.precedentIndex, e.courantIndex);
      this.majOperations(ops);
      const ids = (ops.find(o => o.id === operationCibleId)?.champs ?? []).map(c => c.id);
      this.admin.reordonnerChamps(this.code, this.numero, operationCibleId, ids).subscribe({
        next: champs => { this.majOperation(operationCibleId, op => ({ ...op, champs })); },
        error: err => {
          this.erreur.set(messageErreur(err, 'Le nouvel ordre des champs n\'a pas pu être enregistré.'));
          this.rafraichir();
        }
      });
    } else {
      const ops = deplacerChamp(this.operations(), donnees.id, donnees.operationId,
                                operationCibleId, courantIndex);
      this.majOperations(ops);
      this.admin.deplacerChamp(this.code, this.numero, donnees.id,
                               { operationCibleId, position: courantIndex }).subscribe({
        next: contenu => {
          this.contenu.set(contenu);
          this.selection.set({ kind: 'champ', id: donnees.id });
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'Le déplacement n\'a pas pu être enregistré.'));
          this.rafraichir();
        }
      });
    }
  }

  private creerChamp(operationId: string, champ: ChampCreation): void {
    const op = this.operations().find(o => o.id === operationId);
    if (!op) { return; }
    const payload = { ...champ, code: codeDepuisLibelle(champ.libelle, op.champs.map(c => c.code)) };

    this.enCours.set(true);
    this.erreur.set('');
    this.message.set('');
    this.admin.creerChamp(this.code, this.numero, operationId, payload).subscribe({
      next: cree => {
        this.majOperation(operationId, o => ({ ...o, champs: [...o.champs, cree] }));
        this.selection.set({ kind: 'champ', id: cree.id });
        this.message.set('Champ ajouté.');
        this.enCours.set(false);
      },
      error: err => {
        this.erreur.set(messageErreur(err, 'Le champ n\'a pas pu être créé.'));
        this.enCours.set(false);
      }
    });
  }

  enregistrerOperation(e: SauvegardeOperation): void {
    this.enCours.set(true);
    this.erreur.set('');
    this.message.set('');
    if (e.id === null) {
      this.admin.creerOperation(this.code, this.numero, e.payload).subscribe({
        next: op => {
          this.majOperations([...this.operations(), op]);
          this.ouvrir(op.code);
          this.selection.set({ kind: 'operation', id: op.id });
          this.message.set('Opération créée.');
          this.enCours.set(false);
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'L\'opération n\'a pas pu être créée.'));
          this.enCours.set(false);
        }
      });
    } else {
      this.admin.modifierOperation(this.code, this.numero, e.id, e.payload).subscribe({
        next: op => {
          this.majOperation(op.id, () => op);
          this.message.set('Opération enregistrée.');
          this.enCours.set(false);
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'L\'opération n\'a pas pu être enregistrée.'));
          this.enCours.set(false);
        }
      });
    }
  }

  enregistrerChamp(e: SauvegardeChamp): void {
    if (e.id === null) {
      this.creerChamp(e.operationId, e.payload);
    } else {
      this.enCours.set(true);
      this.erreur.set('');
      this.message.set('');
      this.admin.modifierChamp(this.code, this.numero, e.id, e.payload).subscribe({
        next: c => {
          this.majOperation(e.operationId, op => ({
            ...op,
            champs: op.champs.map(x => x.id === c.id ? c : x)
          }));
          this.message.set('Champ enregistré.');
          this.enCours.set(false);
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'Le champ n\'a pas pu être enregistré.'));
          this.enCours.set(false);
        }
      });
    }
  }

  supprimerSelection(): void {
    const s = this.selection();
    if (!s || this.lectureSeule()) { return; }

    if (s.kind === 'operation') {
      if (!confirm('Supprimer cette opération et tous ses champs ?')) { return; }
      this.enCours.set(true);
      this.admin.supprimerOperation(this.code, this.numero, s.id).subscribe({
        next: () => {
          this.selection.set(null);
          this.message.set('Opération supprimée.');
          this.enCours.set(false);
          this.rafraichir();
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'L\'opération n\'a pas pu être supprimée.'));
          this.enCours.set(false);
        }
      });
    } else if (s.kind === 'champ') {
      if (!confirm('Supprimer ce champ ?')) { return; }
      this.enCours.set(true);
      this.admin.supprimerChamp(this.code, this.numero, s.id).subscribe({
        next: () => {
          this.selection.set(null);
          this.message.set('Champ supprimé.');
          this.enCours.set(false);
          this.rafraichir();
        },
        error: err => {
          this.erreur.set(messageErreur(err, 'Le champ n\'a pas pu être supprimé.'));
          this.enCours.set(false);
        }
      });
    }
  }

  private majContenu(maj: (c: ContenuVersion) => ContenuVersion): void {
    const c = this.contenu();
    if (c) { this.contenu.set(maj(c)); }
  }

  private majOperations(ops: OperationContenu[]): void {
    this.majContenu(c => ({ ...c, operations: ops }));
  }

  private majOperation(operationId: string, fn: (op: OperationContenu) => OperationContenu): void {
    this.majOperations(this.operations().map(o => o.id === operationId ? fn(o) : o));
  }


  // ---------------------------------------------------------------- intervenants + documents

  /** Possible aussi sur une version publiée : le serveur l'applique à toutes les versions. */
  remplacerIntervenants(op: OperationContenu, utilisateurIds: string[]): void {
    if (!this.configurable()) { return; }
    this.enCours.set(true);
    this.erreur.set('');
    this.message.set('');
    this.admin.remplacerIntervenants(this.code, this.numero, op.id, utilisateurIds)
      .subscribe({
        next: intervenants => {
          this.majOperation(op.id, o => ({ ...o, intervenants }));
          this.message.set(utilisateurIds.length > op.intervenants.length
            ? `Agent associé à « ${op.libelle} ».` : `Agent retiré de « ${op.libelle} ».`);
          this.enCours.set(false);
        },
        error: err => {
          this.erreur.set(messageErreur(err, "Les agents n'ont pas pu être enregistrés."));
          this.enCours.set(false);
          this.rafraichir();
        }
      });
  }

  remplacerDocumentsExiges(operationId: string, typeDocumentIds: string[]): void {
    if (this.lectureSeule()) { return; }
    this.enCours.set(true);
    this.erreur.set('');
    this.admin.remplacerDocumentsExiges(this.code, this.numero, operationId, typeDocumentIds)
      .subscribe({
        next: documentsExiges => {
          this.majOperation(operationId, op => ({ ...op, documentsExiges }));
          this.enCours.set(false);
        },
        error: err => {
          this.erreur.set(messageErreur(err, "Les documents exigés n'ont pas pu être enregistrés."));
          this.enCours.set(false);
          this.rafraichir();
        }
      });
  }

  onRemplacerDocumentsExiges(e: { operationId: string; typeDocumentIds: string[] }): void {
    this.remplacerDocumentsExiges(e.operationId, e.typeDocumentIds);
  }

  labelStatut(): string {
    switch (this.contenu()?.statut) {
      case 'BROUILLON':  return 'Brouillon';
      case 'EN_VIGUEUR': return 'En vigueur';
      case 'REMPLACEE':  return 'Archivée';
      default:           return this.contenu()?.statut ?? '';
    }
  }

  badgeStatut(): string {
    switch (this.contenu()?.statut) {
      case 'EN_VIGUEUR': return 'badge badge-success';
      case 'BROUILLON':  return 'badge badge-info';
      case 'REMPLACEE':  return 'badge badge-neutral';
      default:           return 'badge badge-neutral';
    }
  }
}
