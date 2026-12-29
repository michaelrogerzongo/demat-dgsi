import { Component, computed, inject, OnInit, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormControl, FormGroup, FormsModule, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin, Observable, of, switchMap } from 'rxjs';
import { AuthService } from '../core/services/auth.service';
import { CatalogueService } from '../core/services/catalogue.service';
import { DossierService } from '../core/services/dossier.service';
import {
  ActeDelivreDto,
  ChampValeurDto,
  DecisionOperation,
  DossierDto,
  DroitsDossier,
  HistoriqueOperationDto,
  ObservationDto
} from '../core/models/dossier.model';
import { ChampDto } from '../core/models/catalogue.model';
import { parcoursDossier } from '../core/etat';
import { CasesACocherComponent } from '../shared/cases-a-cocher.component';
import { EtatBadgeComponent } from '../shared/etat-badge.component';
import { CorrectionComplementComponent } from './correction-complement.component';

interface ActionDossier {
  cible: string;
  de: string[];
  par: 'USAGER' | 'AGENT';
  libelle: string;
  style: 'primary' | 'secondary' | 'danger';
  motifObligatoire?: boolean;
  methode: 'transitionner' | 'prendreEnCharge' | 'decider' | 'delivrerActe';
  decision?: DecisionOperation;
}

const ACTIONS: ActionDossier[] = [
  { cible: 'SOUMIS', de: ['BROUILLON'], par: 'USAGER', libelle: 'Déposer ma demande', style: 'primary', methode: 'transitionner' },
  { cible: 'EN_COURS', de: ['EN_ATTENTE_COMPLEMENT'], par: 'USAGER', libelle: 'Envoyer mon complément', style: 'primary', methode: 'transitionner' },
  { cible: 'ANNULE', de: ['SOUMIS', 'EN_ATTENTE_COMPLEMENT'], par: 'USAGER', libelle: 'Retirer ma demande', style: 'danger', methode: 'transitionner' },
  { cible: 'EN_COURS', de: ['SOUMIS'], par: 'AGENT', libelle: 'Prendre en charge', style: 'primary', methode: 'prendreEnCharge' },
  { cible: 'ACCEPTE', de: ['EN_COURS'], par: 'AGENT', libelle: 'Valider l\'opération', style: 'primary', methode: 'decider', decision: 'VALIDE' },
  { cible: 'EN_ATTENTE_COMPLEMENT', de: ['EN_COURS'], par: 'AGENT', libelle: 'Demander un complément', style: 'secondary', motifObligatoire: true, methode: 'decider', decision: 'COMPLEMENT_DEMANDE' },
  { cible: 'REFUSE', de: ['EN_COURS'], par: 'AGENT', libelle: 'Refuser la demande', style: 'danger', motifObligatoire: true, methode: 'decider', decision: 'REFUSE' },
  { cible: 'ACCEPTE', de: ['ACCEPTE'], par: 'AGENT', libelle: 'Délivrer l\'acte', style: 'primary', methode: 'delivrerActe' }
];

@Component({
  selector: 'app-dossier-detail',
  imports: [DatePipe, FormsModule, ReactiveFormsModule, RouterLink, EtatBadgeComponent, CasesACocherComponent, CorrectionComplementComponent],
  template: `
    <div class="page">
      <a class="back" [routerLink]="auth.isAgent() && enAgent ? '/agent/queue' : '/dossiers'">
        ← Mes dossiers
      </a>

      @if (indisponible()) {
        <div class="alert alert-error">Ce dossier ne peut pas être affiché. Vérifiez la référence ou réessayez dans un instant.</div>
      } @else if (dossier(); as d) {
        <div class="page-head">
          <div>
            <h1>{{ libelleProcedure() || d.procedureCode || 'Dossier' }}</h1>
            <p class="faint mono">
              {{ d.reference }}@if (d.revision != null) { · rév. {{ d.revision }} }@if (operationCourante(); as op) { · {{ op.operationLibelle ?? op.operationCode }} }
            </p>
          </div>
          <app-etat [statut]="d.statut" />
        </div>

        <div class="card card-pad section">
          <div class="track" aria-label="Avancement du dossier">
            @for (e of parcours(); track e.code) {
              <div class="track-step" [class.done]="e.fait" [class.current]="e.courant" [attr.aria-current]="e.courant ? 'step' : null">{{ e.libelle }}</div>
            }
          </div>
          @if (d.statut === 'EN_ATTENTE_COMPLEMENT') { 
            <div class="alert alert-warning" style="margin-top:16px">
              <strong>Un complément est demandé pour poursuivre le traitement.</strong>
              @if (demandeComplement(); as m) { <div style="margin-top:6px;white-space:pre-line">Message de l'agent : {{ m }}</div> }
              @if (proprietaire()) { <div style="margin-top:6px">Corrigez vos informations{{ champsFichier().length ? ' et remplacez les documents incorrects' : '' }}, puis cliquez sur « Envoyer mon complément ».</div> }
            </div>
          }
          @if (d.statut === 'REFUSE') { <div class="alert alert-error" style="margin-top:16px">Demande refusée{{ d.motifRejet ? ' : ' + d.motifRejet : '.' }}</div> }
          @if (d.statut !== 'REFUSE' && proprietaire() && acteValide(); as a) {
            <div class="alert alert-info row-wrap" role="status" style="margin-top:16px;justify-content:space-between;align-items:center">
              <span><strong>Votre document est prêt.</strong> {{ a.libelle }}</span>
              <button class="btn btn-primary" type="button" (click)="telechargerPdf(a.reference)">Télécharger mon document</button>
            </div>
          }
          @if (acteALaFin()) { <p class="muted" style="margin:16px 0 0">Quand la dernière opération sera validée, l'acte sera créé et remis au citoyen automatiquement.</p> }
          @if (d.statut === 'ANNULE') { <div class="alert alert-info" style="margin-top:16px">Cette demande a été retirée.</div> }
        </div>

        <div class="split">
          <div>
        @if (peutTraiter() && champsOperation().length > 0 && d.statut === 'EN_COURS') {
          <div class="card card-pad section">
            <h2>Saisir l'opération{{ operationCourante()?.operationLibelle ? ' : ' + operationCourante()!.operationLibelle : '' }}</h2>
            <p class="faint" style="margin:-8px 0 14px">Renseignez les champs de l'opération en cours avant de décider.</p>
            @if (erreurOperation()) { <div class="alert alert-error">{{ erreurOperation() }}</div> }
            @if (succesOperation()) { <div class="alert alert-info">{{ succesOperation() }}</div> }
            <div [formGroup]="operationGroup" class="stack">
              @for (c of champsOperation(); track c.id) {
                <div class="field">
                  <label [for]="'op-' + c.code">
                    {{ c.libelle }}
                    @if (c.estObligatoire) { <span class="req" title="obligatoire"> *</span> }
                  </label>

                  @switch (c.typeChamp) {
                    @case ('TEXTE') { <input [id]="'op-' + c.code" class="input" type="text" [formControlName]="c.code" /> }
                    @case ('EMAIL') { <input [id]="'op-' + c.code" class="input" type="email" [formControlName]="c.code" /> }
                    @case ('TELEPHONE') { <input [id]="'op-' + c.code" class="input" type="tel" [formControlName]="c.code" /> }
                    @case ('DATE') { <input [id]="'op-' + c.code" class="input" type="date" [formControlName]="c.code" /> }
                    @case ('NOMBRE') { <input [id]="'op-' + c.code" class="input" type="number" [formControlName]="c.code" /> }
                    @case ('MONTANT') { <input [id]="'op-' + c.code" class="input" type="number" step="0.01" [formControlName]="c.code" /> }
                    @case ('BOOLEAN') {
                      <label class="row" style="gap:8px;align-items:center">
                        <input [id]="'op-' + c.code" type="checkbox" [formControlName]="c.code" />
                        <span>Cocher si applicable</span>
                      </label>
                    }
                    @case ('CASES') {
                      <app-cases-a-cocher [id]="'op-' + c.code" [options]="parseOptions(c.optionsJson)" [etiquette]="c.libelle" [formControlName]="c.code" />
                    }
                    @case ('LISTE') {
                      <select [id]="'op-' + c.code" class="input" [formControlName]="c.code">
                        <option value="">— Choisir —</option>
                        @for (opt of parseOptions(c.optionsJson); track opt) {
                          <option [value]="opt">{{ opt }}</option>
                        }
                      </select>
                    }
                    @default { <input [id]="'op-' + c.code" class="input" type="text" [formControlName]="c.code" /> }
                  }

                  @if (c.aideContextuelle) { <div class="hint">{{ c.aideContextuelle }}</div> }
                  @if (estInvalideOperation(c.code)) {
                    <div class="error">
                      @if (operationGroup.get(c.code)?.errors?.['required']) { Ce champ est obligatoire. }
                      @else if (operationGroup.get(c.code)?.errors?.['pattern']) {
                        {{ c.validationMessage ?? 'Format invalide.' }}
                      }
                    </div>
                  }
                </div>
              }
            </div>
            <button type="button" class="btn btn-secondary btn-sm" style="margin-top:12px"
                    [disabled]="enregistrementEnCours()" (click)="enregistrerOperation()">
              @if (enregistrementEnCours()) { Enregistrement… } @else { Enregistrer }
            </button>
          </div>
        }

        @if (correctionOuverte() && champsSaisie().length > 0) {
          <app-correction-complement [champs]="champsSaisie()" [valeurs]="d.champValeurs ?? []" />
        }

        @if (valeursAffichees().length > 0) {
          <div class="card card-pad section">
            <h2>Informations saisies</h2>
            <dl class="facts">
              @for (v of valeursAffichees(); track v.id) {
                <div>
                  <dt>{{ v.champLibelle ?? v.champCode ?? '—' }}</dt>
                  <dd>{{ formaterValeur(v) }}</dd>
                </div>
              }
            </dl>
          </div>
        }

        @if (champsFichier().length > 0) {
          <div class="card card-pad section">
            <h2>{{ peutJoindre() ? 'Documents à fournir' : 'Documents' }}</h2>
            @if (d.statut === 'REFUSE') { <p class="muted">Demande refusée : les fichiers ne peuvent plus être téléchargés.</p> }
            @if (erreurFichier()) { <div class="alert alert-error">{{ erreurFichier() }}</div> }
            <div class="stack">
              @for (c of champsFichier(); track c.id) {
                <div class="field">
                  <label>
                    {{ c.libelle }}
                    @if (c.estObligatoire) { <span class="req" title="obligatoire"> *</span> }
                  </label>
                  @if (c.aideContextuelle) { <div class="hint">{{ c.aideContextuelle }}</div> }

                  @if (fichierPourChamp(c.code); as fv) {
                    <div class="file-row">
                      <span>{{ fv.fichierNom }} <span class="faint">({{ taille(fv.fichierTaille) }})</span></span>
                      @if (d.statut !== 'REFUSE') {
                        <button class="btn btn-secondary btn-sm" type="button" (click)="telechargerFichier(fv.id, fv.fichierNom ?? 'fichier')">
                          Télécharger
                        </button>
                      }
                      @if (peutJoindre()) {
                        <label class="btn btn-secondary btn-sm" style="cursor:pointer;margin:0">
                          Remplacer
                          <input type="file" class="fichier" (change)="onFichierSelectionne(c, $event)"
                                 [disabled]="fichierEnCours() === c.code" />
                        </label>
                      }
                    </div>
                  } @else if (!peutJoindre()) {
                    <span class="faint">Non fourni</span>
                  } @else {
                    <label class="btn btn-secondary btn-sm" style="cursor:pointer;align-self:flex-start">
                      @if (fichierEnCours() === c.code) { Envoi… }
                      @else { Choisir un fichier }
                      <input type="file" class="fichier" (change)="onFichierSelectionne(c, $event)"
                             [disabled]="fichierEnCours() === c.code" />
                    </label>
                  }
                </div>
              }
            </div>
          </div>
        }

        @if (actes().length) {
          <div class="card card-pad section">
            <h2>Actes délivrés</h2>
            <div class="stack">
              @for (a of actes(); track a.id) {
                <div class="file-row">
                  <span><strong>{{ a.libelle }}</strong><br /><span class="faint mono">{{ a.reference }} · {{ a.dateDelivrance | date:'dd/MM/yyyy' }}</span></span>
                  <span [class]="badgeActe(a.statut)" style="flex:none;min-width:0">{{ labelActe(a.statut) }}</span>
                  @if (d.statut !== 'REFUSE') {
                    <button class="btn btn-secondary btn-sm" type="button" (click)="telechargerPdf(a.reference)">Télécharger le PDF</button>
                  }
                  @if (a.statut === 'VALIDE' && droits().delivrer && acteAAnnuler() !== a.id) {
                    <button class="btn btn-danger btn-sm" type="button" (click)="ouvrirAnnulation(a.id)">Annuler l'acte</button>
                  }
                </div>
                @if (a.motifRevocation) { <p class="muted">Motif : {{ a.motifRevocation }}</p> }
                @if (acteAAnnuler() === a.id) {
                  <div class="field">
                    <label for="motif-acte">Pourquoi annuler cet acte ?</label>
                    <textarea id="motif-acte" class="input" maxlength="2000" [(ngModel)]="motifActe" name="motifActe"></textarea>
                    <div class="hint">Définitif. Le motif sera visible par le citoyen et sur la page de vérification de l'acte.</div>
                    @if (erreurActe()) { <div class="error" role="alert">{{ erreurActe() }}</div> }
                    <div class="row-wrap" style="margin-top:8px">
                      <button class="btn btn-danger btn-sm" type="button" [disabled]="envoi()" (click)="annulerActe(a.id)">Confirmer l'annulation</button>
                      <button class="btn btn-secondary btn-sm" type="button" [disabled]="envoi()" (click)="acteAAnnuler.set(null)">Garder l'acte</button>
                    </div>
                  </div>
                }
              }
            </div>
          </div>
        }

        @if (historique().length > 0) {
          <div class="card card-pad section">
            <h2>Historique des opérations</h2>
            <div class="table-wrap">
              <table class="table">
                <thead>
                  <tr>
                    <th>Opération</th>
                    <th>Arrivée</th>
                    <th>Échéance</th>
                    <th>Agent</th>
                    <th>Décision</th>
                  </tr>
                </thead>
                <tbody>
                  @for (h of historique(); track h.id) {
                    <tr [style.background]="h.courante ? 'var(--primary-soft)' : null">
                      <td>
                        <strong>{{ h.operationLibelle ?? h.operationCode ?? '—' }}</strong>
                        @if (h.courante) {
                          <span class="badge badge-info" style="margin-left:6px">en cours</span>
                        }
                      </td>
                      <td>{{ h.arrivee | date:'dd/MM/yyyy HH:mm' }}</td>
                      <td>
                        @if (h.echeance) {
                          {{ h.echeance | date:'dd/MM/yyyy HH:mm' }}
                        } @else {
                          <span class="faint">—</span>
                        }
                      </td>
                      <td>{{ h.prisEnChargeParNom ?? '—' }}</td>
                      <td>
                        @if (h.decision) {
                          <span class="badge" [class]="badgeDecision(h.decision)">{{ labelDecision(h.decision) }}</span>
                          @if (h.commentaire) {
                            <div class="faint" style="font-size:12px;margin-top:4px">{{ h.commentaire }}</div>
                          }
                        } @else {
                          <span class="faint">—</span>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }

        @if (auth.isAgent()) {
          <div class="card card-pad section">
            <h2>Observations</h2>
            @if (erreurObservation()) { <div class="alert alert-error">{{ erreurObservation() }}</div> }
            <div class="field">
              <label for="obs">Nouvelle observation</label>
              <textarea id="obs" class="input" [(ngModel)]="nouvelleObservation" name="nouvelleObservation"
                        placeholder="Note de travail interne (non visible par le citoyen)"
                        [disabled]="observationEnCours()"></textarea>
              <button type="button" class="btn btn-secondary btn-sm" style="margin-top:8px"
                      [disabled]="observationEnCours()" (click)="ajouterObservation()">
                @if (observationEnCours()) { Enregistrement… } @else { Ajouter }
              </button>
            </div>
            @if (observations().length > 0) {
              <ul style="list-style:none;padding:0;margin:16px 0 0">
                @for (o of observations(); track o.id) {
                  <li class="note">
                    <div style="display:flex;justify-content:space-between;gap:8px;margin-bottom:4px">
                      <strong>{{ o.auteurNom ?? o.auteurId }}</strong>
                      <span class="faint" style="font-size:12px">{{ o.dateCreation | date:'dd/MM/yyyy HH:mm' }}</span>
                    </div>
                    <p style="margin:0">{{ o.contenu }}</p>
                  </li>
                }
              </ul>
            } @else {
              <p class="faint" style="margin-top:12px">Aucune observation pour l'instant.</p>
            }
          </div>
        }

          </div>
          <aside>
            @if (actions().length || explication()) {
              <div class="card card-pad stack section" [class.decision]="actions().length">
                <h2>{{ proprietaire() ? 'Votre demande' : 'Votre décision' }}</h2>
                @if (explication()) { <p class="muted">{{ explication() }}</p> }
                @if (erreur()) { <div class="alert alert-error" role="alert">{{ erreur() }}</div> }
                @if (besoinMotif()) {
                  <div class="field">
                    <label for="motif">Motif ou commentaire</label>
                    <textarea id="motif" class="input" [(ngModel)]="motif" name="motif"></textarea>
                    <div class="hint">Obligatoire pour demander un complément ou refuser.</div>
                  </div>
                }
                @for (a of actions(); track a.libelle) {
                  <button type="button" class="btn" [class]="'btn btn-' + a.style" [disabled]="envoi()" (click)="agir(a)">{{ a.libelle }}</button>
                }
              </div>
            }
            <div class="card card-pad">
              <dl class="facts">
                <div><dt>Demandeur</dt><dd>{{ d.usagerNom ?? '—' }}</dd></div>
                <div><dt>E-mail</dt><dd>{{ d.usagerEmail ?? '—' }}</dd></div>
                <div><dt>Déposé le</dt><dd>{{ d.dateDepot ? (d.dateDepot | date:'dd/MM/yyyy HH:mm') : 'Pas encore déposé' }}</dd></div>
                <div><dt>Agent en charge</dt><dd>{{ operationCourante()?.prisEnChargeParNom ?? d.agentInstructeurNom ?? '—' }}</dd></div>
              </dl>
            </div>
          </aside>
        </div>
      } @else {
        <div class="empty">Chargement du dossier…</div>
      }
    </div>
  `
})
export class DossierDetailComponent implements OnInit {
  auth = inject(AuthService);
  private route = inject(ActivatedRoute);
  private service = inject(DossierService);
  private catalogue = inject(CatalogueService);

  dossier = signal<DossierDto | null>(null);
  actes = signal<ActeDelivreDto[]>([]);
  acteAAnnuler = signal<string | null>(null);
  erreurActe = signal('');
  motifActe = '';
  champsFichier = signal<ChampDto[]>([]);
  champsSaisie = signal<ChampDto[]>([]);
  private correction = viewChild(CorrectionComplementComponent);
  fichierEnCours = signal<string | null>(null);
  erreurFichier = signal('');
  indisponible = signal(false);
  erreur = signal('');
  envoi = signal(false);
  motif = '';
  enAgent = this.route.snapshot.routeConfig?.path?.startsWith('agent/') ?? false;

  historique = signal<HistoriqueOperationDto[]>([]);
  observations = signal<ObservationDto[]>([]);
  observationEnCours = signal(false);
  erreurObservation = signal('');
  nouvelleObservation = '';

  champsOperation = signal<ChampDto[]>([]);
  operationGroup: FormGroup = new FormGroup({});
  enregistrementEnCours = signal(false);
  erreurOperation = signal('');
  succesOperation = signal('');

  libelleProcedure = signal('');
  droits = signal<DroitsDossier>({ traiter: false, delivrer: false, documentPrevu: false, modelePret: false });

  parcours = computed(() => parcoursDossier(this.dossier()?.statut ?? ''));

  operationCourante = computed(() => this.historique().find(h => h.courante) ?? null);

  private prisParUnAutre = computed(() => {
    const agent = this.operationCourante()?.prisEnChargeParId;
    return !!agent && agent !== this.auth.user()?.id;
  });

  proprietaire = computed(() => {
    const d = this.dossier();
    return !!d && d.usagerId === this.auth.user()?.id;
  });

  peutTraiter = computed(() => this.auth.isAgent() && this.droits().traiter && !this.prisParUnAutre());

  /** Le formulaire est rouvert au citoyen tant que l'agent attend son complément. */
  correctionOuverte = computed(() => this.proprietaire() && this.dossier()?.statut === 'EN_ATTENTE_COMPLEMENT');

  /** Les champs en cours de correction ne sont pas répétés en lecture seule. */
  valeursAffichees = computed(() => {
    const valeurs = this.dossier()?.champValeurs ?? [];
    if (!this.correctionOuverte()) return valeurs;
    const corriges = new Set(this.champsSaisie().map(c => c.id));
    return valeurs.filter(v => !corriges.has(v.champId));
  });

  /** Ce que l'agent a écrit en demandant le dernier complément. */
  demandeComplement = computed(() => this.historique()
    .filter(h => h.decision === 'COMPLEMENT_DEMANDE')
    .sort((a, b) => (a.dateDecision ?? '').localeCompare(b.dateDecision ?? ''))
    .pop()?.commentaire ?? '');

  /** Un dossier clos ne reçoit plus de pièce ; le citoyen n'en joint qu'avant le dépôt ou pour un complément. */
  peutJoindre = computed(() => {
    const d = this.dossier();
    if (!d || ['ACCEPTE', 'REFUSE', 'ANNULE'].includes(d.statut)) return false;
    return this.peutTraiter() || (this.proprietaire() && ['BROUILLON', 'EN_ATTENTE_COMPLEMENT'].includes(d.statut));
  });

  /** Dit à l'agent pourquoi il ne peut pas agir, au lieu de laisser un écran muet. */
  explication = computed(() => {
    const d = this.dossier();
    if (!d || this.proprietaire() || this.actions().length) return '';
    if (d.statut === 'ACCEPTE' && this.droits().documentPrevu && !this.actes().some(a => a.statut === 'VALIDE')) {
      return 'Seul le manager de la procédure peut délivrer l\'acte.';
    }
    if (d.statut === 'EN_ATTENTE_COMPLEMENT') return 'Le demandeur doit répondre avant la suite du traitement.';
    if (d.statut !== 'SOUMIS' && d.statut !== 'EN_COURS') return '';
    return this.droits().traiter && this.prisParUnAutre()
      ? `Ce dossier est pris en charge par ${this.operationCourante()?.prisEnChargeParNom ?? 'un autre agent'}.`
      : 'Vous consultez ce dossier : l\'étape en cours ne vous est pas confiée.';
  });

  acteValide = computed(() => this.actes().find(a => a.statut === 'VALIDE'));

  /** Prévient l'agent que sa validation peut remettre l'acte au citoyen. */
  acteALaFin = computed(() => this.peutTraiter() && this.dossier()?.statut === 'EN_COURS' && this.droits().documentPrevu
    && (this.droits().modelePret || this.operationCourante()?.operationType === 'DELIVRANCE'));

  actions = computed(() => {
    const d = this.dossier();
    if (!d) return [];
    const aValide = this.actes().some(a => a.statut === 'VALIDE');
    const u = this.auth.user();
    const estProprietaire = u !== null && u !== undefined && d.usagerId === u.id;
    return ACTIONS.filter(a => {
      if (a.methode === 'delivrerActe' && aValide) return false;
      if (!a.de.includes(d.statut)) return false;
      if (a.methode === 'delivrerActe') return this.auth.isAgent() && this.droits().delivrer && this.droits().documentPrevu;
      return a.par === 'AGENT' ? this.peutTraiter() : estProprietaire;
    });
  });

  besoinMotif = computed(() => this.actions().some(a => a.motifObligatoire));

  ngOnInit(): void {
    this.route.paramMap.subscribe(p => {
      const reference = p.get('reference');
      if (reference) this.charger(reference);
    });
  }

  private charger(reference: string): void {
    this.service.get(reference).subscribe({
      next: d => {
        if (!d) { this.indisponible.set(true); return; }
        this.dossier.set(d);
        this.chargerDroits(reference);
        this.chargerLibelle(d.procedureCode);
        this.chargerActes(d.id);
        this.chargerChampsFichier(d);
        this.chargerHistorique(reference);
        this.chargerObservations(reference);
      },
      error: () => this.indisponible.set(true)
    });
  }

  private chargerDroits(reference: string): void {
    if (!this.auth.isAgent()) return;
    this.service.droits(reference).subscribe({
      next: droits => this.droits.set(droits),
      error: () => this.droits.set({ traiter: false, delivrer: false, documentPrevu: false, modelePret: false })
    });
  }

  private chargerLibelle(code: string | null): void {
    if (!code || this.libelleProcedure()) return;
    this.catalogue.getProcedure(code).subscribe({
      next: p => this.libelleProcedure.set(p?.libelle ?? ''),
      error: () => {}
    });
  }

  taille(octets: number | null): string {
    if (octets === null) return 'taille inconnue';
    return octets < 1_048_576 ? `${Math.max(1, Math.round(octets / 1024))} Ko` : `${(octets / 1_048_576).toFixed(1)} Mo`;
  }

  private chargerActes(dossierId: string): void {
    this.service.listerActes(dossierId).subscribe({
      next: list => this.actes.set(list ?? []),
      error: () => this.actes.set([])
    });
  }

  private chargerChampsFichier(dossier: DossierDto): void {
    if (!dossier.procedureCode || !dossier.procedureVersionId) return;
    this.catalogue.getVersions(dossier.procedureCode).subscribe({
      next: versions => {
        const version = (versions ?? []).find(v => v.id === dossier.procedureVersionId);
        if (!version) return;
        forkJoin({
          champs: this.catalogue.getChamps(dossier.procedureCode!, version.versionNumero),
          operations: this.catalogue.getOperations(dossier.procedureCode!, version.versionNumero)
        }).subscribe({
          next: ({ champs, operations }) => {
            const saisieId = (operations ?? []).find(o => o.typeOperation === 'SAISIE')?.id;
            const fichiers = (champs ?? [])
              .filter(c => c.typeChamp === 'FICHIER' && c.estEnLigne && c.active)
              .sort((a, b) => a.ordre - b.ordre);
            this.champsFichier.set(fichiers);
            this.champsSaisie.set((champs ?? [])
              .filter(c => c.operationId === saisieId && c.typeChamp !== 'FICHIER' && c.estEnLigne && c.active)
              .sort((a, b) => a.ordre - b.ordre));
          }
        });
      }
    });
  }

  private chargerHistorique(reference: string): void {
    this.service.listerHistoriqueOperations(reference).subscribe({
      next: list => {
        this.historique.set(list ?? []);
        this.chargerChampsOperation();
      },
      error: () => {
        this.historique.set([]);
        this.chargerChampsOperation();
      }
    });
  }

  private chargerChampsOperation(): void {
    const d = this.dossier();
    const op = this.operationCourante();
    if (!d || !op || !op.operationId || !d.procedureCode || !d.procedureVersionId) {
      this.champsOperation.set([]);
      this.operationGroup = new FormGroup({});
      return;
    }
    const operationId = op.operationId;
    this.catalogue.getVersions(d.procedureCode).subscribe({
      next: versions => {
        const version = (versions ?? []).find(v => v.id === d.procedureVersionId);
        if (!version) return;
        this.catalogue.getChamps(d.procedureCode!, version.versionNumero).subscribe({
          next: allChamps => {
            const filtres = (allChamps ?? [])
              .filter(c => c.operationId === operationId && c.estVisible && c.active && c.typeChamp !== 'FICHIER')
              .sort((a, b) => a.ordre - b.ordre);
            this.champsOperation.set(filtres);
            this.construireFormulaireOperation(filtres, d, operationId);
          }
        });
      }
    });
  }

  private construireFormulaireOperation(champs: ChampDto[], dossier: DossierDto, operationId: string): void {
    const group: Record<string, FormControl> = {};
    const existantes = new Map<string, string>();
    for (const v of dossier.champValeurs ?? []) {
      if (v.operationId === operationId && v.champCode) {
        existantes.set(v.champCode, this.valeurVersString(v));
      }
    }
    for (const c of champs) {
      const validators: ValidatorFn[] = [];
      if (c.estObligatoire) validators.push(Validators.required);
      if (c.validationRegex && c.typeChamp !== 'CASES') {
        try { validators.push(Validators.pattern(new RegExp(c.validationRegex))); } catch { /* ignore */ }
      }
      const existante = existantes.get(c.code);
      const initial: string | boolean | string[] = c.typeChamp === 'BOOLEAN' ? existante === 'true'
        : c.typeChamp === 'CASES' ? this.parseOptions(existante ?? null) : (existante ?? c.valeurDefaut ?? '');
      group[c.code] = new FormControl(initial, validators);
    }
    this.operationGroup = new FormGroup(group);
  }

  private valeurVersString(v: ChampValeurDto): string {
    switch (v.champType) {
      case 'DATE': return v.valeurDate ?? '';
      case 'BOOLEAN': return v.valeurBoolean ? 'true' : 'false';
      case 'CASES': return v.valeurJson ?? '';
      case 'NOMBRE':
      case 'MONTANT': return v.valeurNombre != null ? String(v.valeurNombre) : '';
      default: return v.valeurText ?? '';
    }
  }

  private collecterValeursOperation(): Record<string, string> {
    const valeurs: Record<string, string> = {};
    const raw = this.operationGroup.getRawValue() as Record<string, unknown>;
    for (const [code, val] of Object.entries(raw)) {
      if (val === null || val === undefined) continue;
      if (typeof val === 'boolean') { valeurs[code] = String(val); continue; }
      // Une liste vide est envoyée aussi : tout décocher efface la réponse
      if (Array.isArray(val)) { valeurs[code] = JSON.stringify(val); continue; }
      const s = String(val).trim();
      if (s !== '') valeurs[code] = s;
    }
    return valeurs;
  }

  parseOptions(json: string | null): string[] {
    if (!json) return [];
    try {
      const parsed = JSON.parse(json);
      return Array.isArray(parsed) ? parsed.map(String) : [];
    } catch { return []; }
  }

  estInvalideOperation(code: string): boolean {
    const c = this.operationGroup.get(code);
    return !!c && c.invalid && (c.touched || c.dirty);
  }

  private chargerObservations(reference: string): void {
    this.service.listerObservations(reference).subscribe({
      next: list => this.observations.set(list ?? []),
      error: () => this.observations.set([])
    });
  }

  fichierPourChamp(champCode: string): ChampValeurDto | null {
    return this.dossier()?.champValeurs?.find(v => v.champCode === champCode) ?? null;
  }

  onFichierSelectionne(champ: ChampDto, event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0];
    if (!fichier) return;
    const dossier = this.dossier();
    if (!dossier) return;

    this.fichierEnCours.set(champ.code);
    this.erreurFichier.set('');
    this.service.uploaderFichier(dossier.id, champ.id, fichier).subscribe({
      next: () => {
        this.fichierEnCours.set(null);
        input.value = '';
        this.charger(dossier.reference);
      },
      error: e => {
        this.fichierEnCours.set(null);
        this.erreurFichier.set(e?.error?.message ?? 'Le fichier n\'a pas pu être uploadé.');
      }
    });
  }

  telechargerFichier(valeurId: string, nom: string): void {
    this.service.telechargerFichier(valeurId).subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nom;
        document.body.appendChild(lien);
        lien.click();
        document.body.removeChild(lien);
        URL.revokeObjectURL(url);
      },
      error: () => this.erreurFichier.set('Le fichier n\'a pas pu être téléchargé.')
    });
  }

  formaterValeur(v: ChampValeurDto): string {
    switch (v.champType) {
      case 'DATE':
        if (!v.valeurDate) return '—';
        return new Date(v.valeurDate).toLocaleDateString('fr-FR');
      case 'BOOLEAN':
        return v.valeurBoolean ? 'Oui' : 'Non';
      case 'NOMBRE':
      case 'MONTANT':
        return v.valeurNombre != null ? String(v.valeurNombre) : '—';
      case 'FICHIER':
        return v.fichierNom ?? '—';
      default:
        return v.valeurText ?? '—';
    }
  }

  labelActe(statut: string): string {
    switch (statut) {
      case 'VALIDE':  return 'Valide';
      case 'REVOQUE': return 'Révoqué';
      case 'ANNULE':  return 'Annulé';
      default:        return statut;
    }
  }

  badgeActe(statut: string): string {
    switch (statut) {
      case 'VALIDE':  return 'badge badge-success';
      case 'REVOQUE': return 'badge badge-danger';
      case 'ANNULE':  return 'badge badge-neutral';
      default:        return 'badge badge-neutral';
    }
  }

  labelDecision(decision: DecisionOperation): string {
    switch (decision) {
      case 'VALIDE':               return 'Validée';
      case 'COMPLEMENT_DEMANDE':   return 'Complément demandé';
      case 'REFUSE':               return 'Refusée';
      default:                     return decision;
    }
  }

  badgeDecision(decision: DecisionOperation): string {
    switch (decision) {
      case 'VALIDE':               return 'badge badge-success';
      case 'COMPLEMENT_DEMANDE':   return 'badge badge-warning';
      case 'REFUSE':               return 'badge badge-danger';
      default:                     return 'badge badge-neutral';
    }
  }

  ouvrirAnnulation(id: string): void {
    this.motifActe = '';
    this.erreurActe.set('');
    this.acteAAnnuler.set(id);
  }

  annulerActe(id: string): void {
    const d = this.dossier();
    if (!d) return;
    if (!this.motifActe.trim()) { this.erreurActe.set('Indiquez un motif.'); return; }
    this.envoi.set(true);
    this.service.annulerActe(id, this.motifActe.trim()).subscribe({
      next: () => { this.envoi.set(false); this.acteAAnnuler.set(null); this.charger(d.reference); },
      error: (e: any) => { this.envoi.set(false); this.erreurActe.set(e?.error?.message ?? 'L\'acte n\'a pas pu être annulé.'); }
    });
  }

  telechargerPdf(reference: string): void {
    this.service.getPdfBlob(reference).subscribe({
      next: (blob: Blob) => {
        const url = URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = reference + '.pdf';
        document.body.appendChild(lien);
        lien.click();
        document.body.removeChild(lien);
        URL.revokeObjectURL(url);
      },
      error: () => this.erreur.set('Le PDF n\'a pas pu être téléchargé.')
    });
  }

  enregistrerOperation(): void {
    const d = this.dossier();
    const op = this.operationCourante();
    if (!d || !op || !op.operationId) return;
    if (this.operationGroup.invalid) {
      this.operationGroup.markAllAsTouched();
      return;
    }
    this.enregistrementEnCours.set(true);
    this.erreurOperation.set('');
    this.succesOperation.set('');
    const valeurs = this.collecterValeursOperation();
    this.service.sauvegarderChamps(d.id, op.operationId, valeurs, false).subscribe({
      next: () => {
        this.enregistrementEnCours.set(false);
        this.succesOperation.set('Champs enregistrés.');
        this.charger(d.reference);
      },
      error: (e: any) => {
        this.enregistrementEnCours.set(false);
        this.erreurOperation.set(e?.error?.message ?? 'L\'enregistrement a échoué.');
      }
    });
  }

  agir(action: ActionDossier): void {
    const d = this.dossier();
    const u = this.auth.user();
    if (!d || !u) return;
    if (action.motifObligatoire && !this.motif.trim()) {
      this.erreur.set('Indiquez un motif avant de continuer.');
      return;
    }
    const corrections = this.correctionOuverte() && action.cible === 'EN_COURS' ? this.correction()?.corrections() : undefined;
    if (corrections === null) {
      this.erreur.set('Vérifiez les champs signalés en rouge avant d\'envoyer.');
      return;
    }
    this.erreur.set('');
    this.envoi.set(true);

    const revision = d.revision ?? 0;
    let appel$: Observable<unknown>;

    switch (action.methode) {
      case 'prendreEnCharge':
        appel$ = this.service.prendreEnCharge(d.reference, revision);
        break;
      case 'decider':
        if (!action.decision) { this.envoi.set(false); return; }
        appel$ = this.service.decider(d.reference, revision, action.decision, this.motif.trim() || undefined);
        break;
      case 'delivrerActe':
        appel$ = this.service.delivrerActe({
          dossierId: d.id
        });
        break;
      default:
        appel$ = this.enregistrerCorrections(d.id, corrections).pipe(switchMap(() => this.service.transitionner({
          dossierId: d.id,
          nouveauStatut: action.cible,
          commentaire: this.motif.trim() || undefined
        })));
    }

    appel$.subscribe({
      next: () => {
        this.motif = '';
        this.envoi.set(false);
        this.charger(d.reference);
      },
      error: (e: any) => {
        this.envoi.set(false);
        this.erreur.set(e?.error?.message ?? 'L\'action n\'a pas pu être enregistrée.');
        this.charger(d.reference);
      }
    });
  }

  private enregistrerCorrections(dossierId: string, corrections: Record<string, string> | undefined): Observable<unknown> {
    const operationId = this.champsSaisie()[0]?.operationId;
    if (!operationId || !corrections || Object.keys(corrections).length === 0) return of(null);
    return this.service.sauvegarderChamps(dossierId, operationId, corrections, true);
  }

  ajouterObservation(): void {
    const d = this.dossier();
    if (!d) return;
    const contenu = this.nouvelleObservation.trim();
    if (!contenu) {
      this.erreurObservation.set('Saisissez une observation.');
      return;
    }
    this.observationEnCours.set(true);
    this.erreurObservation.set('');
    this.service.ajouterObservation(d.reference, contenu).subscribe({
      next: () => {
        this.nouvelleObservation = '';
        this.observationEnCours.set(false);
        this.chargerObservations(d.reference);
      },
      error: (e: any) => {
        this.observationEnCours.set(false);
        this.erreurObservation.set(e?.error?.message ?? 'L\'observation n\'a pas pu être enregistrée.');
      }
    });
  }
}
