import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { numeroDossier } from './numero';

interface DossierSuiviPublic {
  reference: string;
  statut: string;
  dateDepot: string | null;
  dateDerniereModification: string | null;
  agentInstructeurNom: string | null;
  derniereDecision: string | null;
  dernierCommentaire: string | null;
  dateDerniereDecision: string | null;
  /** Faux quand seul le numéro a été donné. */
  codeVerifie: boolean;
}

@Component({
  selector: 'app-suivi-public',
  imports: [DatePipe, FormsModule],
  template: `
    <div class="page page-narrow">
      <div class="page-head"><div>
        <h1>Suivi de votre demande</h1>
        <p>Saisissez votre numéro de dossier pour voir où en est votre demande.</p>
      </div></div>

      <form class="card card-pad stack section" (ngSubmit)="consulter()">
        <div class="field">
          <label for="ref">Numéro du dossier</label>
          <input id="ref" class="input mono" type="text" [(ngModel)]="referenceInput" name="reference" placeholder="D-0050" autocomplete="off" />
        </div>
        <button class="btn btn-primary" type="submit" [disabled]="chargement()">{{ chargement() ? 'Recherche…' : 'Voir où en est mon dossier' }}</button>
      </form>

      @if (erreur()) { <div class="alert alert-error section" role="alert">{{ erreur() }}</div> }

      @if (dossier(); as d) {
        <div class="card card-pad stack section">
          <div><span class="faint mono">{{ d.reference }}</span><h2>{{ labelStatut(d.statut) }}</h2></div>
          <dl class="facts">
            @if (d.dateDepot) { <div><dt>Déposé le</dt><dd>{{ d.dateDepot | date:'dd/MM/yyyy HH:mm' }}</dd></div> }
            @if (d.dateDerniereModification) { <div><dt>Dernière mise à jour</dt><dd>{{ d.dateDerniereModification | date:'dd/MM/yyyy HH:mm' }}</dd></div> }
            @if (d.agentInstructeurNom) { <div><dt>Agent</dt><dd>{{ d.agentInstructeurNom }}</dd></div> }
          </dl>
          @if (d.dernierCommentaire) {
            <div class="panel">
              <div class="faint">Message de l'agent{{ d.dateDerniereDecision ? ' · ' + (d.dateDerniereDecision | date:'dd/MM/yyyy HH:mm') : '' }}</div>
              <div style="white-space:pre-wrap">{{ d.dernierCommentaire }}</div>
            </div>
          }
          @if (d.statut === 'EN_ATTENTE_COMPLEMENT' && !d.codeVerifie) { <div class="alert alert-warning">L'agent attend un complément de votre part. Saisissez votre code de suivi ci-dessous pour lire son message et y répondre.</div> }
          @if (d.statut === 'ACCEPTE') { <div class="alert alert-info">Votre demande a été acceptée. Vous pouvez contacter le service pour récupérer votre acte.</div> }
          @if (d.statut === 'REFUSE') { <div class="alert alert-error">Votre demande a été refusée.{{ d.dernierCommentaire ? ' Motif : ' + d.dernierCommentaire : '' }}</div> }
          @if (d.statut === 'ANNULE') { <div class="alert alert-info">Vous avez retiré cette demande.</div> }
          @if (d.statut === 'SOUMIS' || d.statut === 'EN_COURS') { <div class="alert alert-info">Votre dossier est en cours de traitement. Revenez plus tard pour consulter son avancement.</div> }
        </div>

        @if (!d.codeVerifie) {
          <form class="card card-pad stack section" (ngSubmit)="ouvrirDetail()">
            <div>
              <h2>Voir le détail</h2>
              <p class="muted">Le message de l'agent, votre réponse et le retrait de la demande sont protégés par votre code de suivi.</p>
            </div>
            @if (erreurCode()) { <div class="alert alert-error" role="alert">{{ erreurCode() }}</div> }
            <div class="field">
              <label for="code">Code de suivi</label>
              <input id="code" class="input mono" type="text" [(ngModel)]="codeInput" name="code" placeholder="XXXX-XXXX" autocomplete="off" />
              <div class="hint">Il est dans l'e-mail reçu après votre demande. Sans ce code, connectez-vous pour voir votre dossier.</div>
            </div>
            <button class="btn btn-secondary" type="submit" [disabled]="chargement()">Ouvrir le détail</button>
          </form>
        }

        @if (d.codeVerifie && d.statut === 'EN_ATTENTE_COMPLEMENT') {
          <div class="card card-pad stack section">
            <h2>Répondre au complément demandé</h2>
            @if (erreurReponse()) { <div class="alert alert-error" role="alert">{{ erreurReponse() }}</div> }
            @if (succesReponse()) { <div class="alert alert-info" role="status">Votre réponse a bien été enregistrée. Le dossier est de nouveau en cours de traitement.</div> }
            <div class="field">
              <label for="reponse">Votre réponse</label>
              <textarea id="reponse" class="input" [(ngModel)]="commentaireReponse" name="reponse" rows="4"></textarea>
              <div class="hint">Décrivez le complément fourni, par exemple : scan complet joint par e-mail.</div>
            </div>
            <button class="btn btn-primary" type="button" (click)="repondre()" [disabled]="reponseEnCours()">{{ reponseEnCours() ? 'Envoi…' : 'Envoyer ma réponse' }}</button>
          </div>
        }

        @if (d.codeVerifie && (d.statut === 'SOUMIS' || d.statut === 'EN_ATTENTE_COMPLEMENT')) {
          <div class="card card-pad stack section">
            <h2>Retirer ma demande</h2>
            <p class="muted">Vous pouvez retirer votre demande tant qu'elle n'a pas été acceptée. Pour changer d'avis, il faudra en refaire une.</p>
            @if (erreurAnnulation()) { <div class="alert alert-error" role="alert">{{ erreurAnnulation() }}</div> }
            <div class="field">
              <label for="motifAnnul">Motif (optionnel)</label>
              <textarea id="motifAnnul" class="input" [(ngModel)]="motifAnnulation" name="motifAnnulation" rows="2"></textarea>
            </div>
            <button class="btn btn-danger" type="button" (click)="annuler()" [disabled]="annulationEnCours()">{{ annulationEnCours() ? 'Retrait…' : 'Retirer ma demande' }}</button>
          </div>
        }
      }
    </div>
  `
})
export class SuiviPublicComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private http = inject(HttpClient);

  referenceInput = '';
  codeInput = '';
  reference = signal('');
  codeSuivi = signal('');
  chargement = signal(false);
  erreur = signal('');
  erreurCode = signal('');
  dossier = signal<DossierSuiviPublic | null>(null);
  reponseEnCours = signal(false);
  commentaireReponse = '';
  erreurReponse = signal('');
  succesReponse = signal(false);
  motifAnnulation = '';
  annulationEnCours = signal(false);
  erreurAnnulation = signal('');

  ngOnInit(): void {
    this.route.paramMap.subscribe(p => {
      this.referenceInput = p.get('reference') ?? '';
      this.codeInput = this.route.snapshot.queryParamMap.get('code') ?? '';
      if (this.referenceInput) this.rechercher();
    });
  }

  /** Le numéro seul : un code saisi pour un autre dossier n'est pas repris. */
  consulter(): void {
    this.succesReponse.set(false);
    this.codeInput = '';
    this.rechercher();
  }

  ouvrirDetail(): void {
    if (!this.codeInput.trim()) {
      this.erreurCode.set('Saisissez votre code de suivi.');
      return;
    }
    this.referenceInput = this.reference();
    this.rechercher();
  }

  rechercher(): void {
    const ref = numeroDossier(this.referenceInput);
    const code = this.codeInput.trim();
    this.erreur.set('');
    this.erreurCode.set('');
    if (!ref) {
      this.erreur.set('Saisissez votre numéro de dossier.');
      return;
    }
    const dejaAffiche = this.dossier()?.reference === ref;
    if (!dejaAffiche) this.dossier.set(null);
    this.referenceInput = ref;
    this.reference.set(ref);
    this.codeSuivi.set(code);
    this.chargement.set(true);
    this.http.get<DossierSuiviPublic>(`${environment.apiUrl}/public/dossiers/${encodeURIComponent(ref)}`,
      { params: code ? { codeSuivi: code } : {} }
    ).subscribe({
      next: d => { this.chargement.set(false); this.dossier.set(d); },
      error: e => {
        this.chargement.set(false);
        if (code && dejaAffiche) {
          this.erreurCode.set('Ce code ne correspond pas à ce dossier. Vérifiez-le dans votre e-mail.');
        } else {
          this.dossier.set(null);
          this.erreur.set(e?.error?.message ?? 'Le dossier n\'a pas pu être consulté. Réessayez dans un instant.');
        }
      }
    });
  }

  repondre(): void {
    const d = this.dossier();
    if (!d) return;
    const commentaire = this.commentaireReponse.trim();
    if (!commentaire) {
      this.erreurReponse.set('Décrivez votre réponse.');
      return;
    }
    this.reponseEnCours.set(true);
    this.erreurReponse.set('');
    this.http.post(
      `${environment.apiUrl}/public/dossiers/${encodeURIComponent(d.reference)}/repondre-complement`,
      { codeSuivi: this.codeSuivi(), commentaire }
    ).subscribe({
      next: () => {
        this.reponseEnCours.set(false);
        this.succesReponse.set(true);
        this.commentaireReponse = '';
        this.rechercher();
      },
      error: e => {
        this.reponseEnCours.set(false);
        this.erreurReponse.set(e?.error?.message ?? 'La réponse n\'a pas pu être enregistrée.');
      }
    });
  }

  annuler(): void {
    const d = this.dossier();
    if (!d) return;
    if (!confirm('Confirmer le retrait de votre demande ?')) return;
    this.annulationEnCours.set(true);
    this.erreurAnnulation.set('');
    this.http.post(
      `${environment.apiUrl}/public/dossiers/${encodeURIComponent(d.reference)}/annuler`,
      { codeSuivi: this.codeSuivi(), motif: this.motifAnnulation.trim() || undefined }
    ).subscribe({
      next: () => {
        this.annulationEnCours.set(false);
        this.motifAnnulation = '';
        this.rechercher();
      },
      error: (e) => {
        this.annulationEnCours.set(false);
        this.erreurAnnulation.set(e?.error?.message ?? 'Le retrait n\'a pas pu etre enregistre.');
      }
    });
  }

  labelStatut(statut: string): string {
    const labels: Record<string, string> = {
      'BROUILLON': 'Brouillon',
      'SOUMIS': 'Soumis',
      'EN_COURS': 'En cours de traitement',
      'EN_ATTENTE_COMPLEMENT': 'En attente de complément',
      'ACCEPTE': 'Accepté',
      'REFUSE': 'Refusé',
      'ANNULE': 'Annulé'
    };
    return labels[statut] ?? statut;
  }
}
