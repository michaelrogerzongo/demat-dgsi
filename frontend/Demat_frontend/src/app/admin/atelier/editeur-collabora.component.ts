import { Component, ElementRef, OnDestroy, input, output, signal, viewChild } from '@angular/core';
import { SessionEdition } from '../../core/services/admin-modele-document.service';
import { lireMessage, messageEnregistrement, messageInsertion, message } from './collabora';

export type EtatEditeur = 'vide' | 'chargement' | 'pret' | 'erreur';

/**
 * Collabora Online dans une iframe, et le dialogue avec lui par postMessage.
 * Le document s'ouvre par un formulaire POST : le jeton WOPI ne passe jamais dans l'adresse.
 */
@Component({
  selector: 'app-editeur-collabora',
  styles: [`
    /* Toute la hauteur que la page lui donne. */
    :host { display: block; height: 100%; }
    .cadre { position: relative; height: 100%; min-height: 560px; border: 1px solid var(--line); border-radius: var(--r-md); overflow: hidden; background: var(--sunken); }
    iframe { display: block; width: 100%; height: 100%; min-height: 560px; border: 0; background: var(--surface); }
    .voile { position: absolute; inset: 0; display: grid; place-items: center; padding: 24px; text-align: center; background: rgba(247, 250, 247, .92); color: var(--muted); }
    .voile.erreur { color: var(--danger); }
    .depot { position: absolute; inset: 0; display: grid; place-items: center; padding: 24px; text-align: center;
             background: rgba(226, 241, 226, .72); border: 2px dashed var(--primary); border-radius: var(--r-md); color: var(--primary-hover); font-weight: 600; }
    .depot.survol { background: rgba(226, 241, 226, .92); }
  `],
  template: `
    <form #formulaire method="post" target="cadre-collabora" [attr.action]="session()?.urlEditeur" hidden>
      <input type="hidden" name="access_token" [value]="session()?.jeton ?? ''" />
      <input type="hidden" name="access_token_ttl" [value]="session()?.expireA ?? ''" />
    </form>

    <div class="cadre">
      <iframe #cadre name="cadre-collabora" title="Éditeur du modèle" allow="clipboard-read; clipboard-write; fullscreen"></iframe>

      @if (etat() === 'vide') {
        <div class="voile" role="status">Choisissez un modèle pour l'ouvrir.</div>
      }
      @if (etat() === 'chargement') {
        <div class="voile" role="status">Ouverture du document…</div>
      }
      @if (etat() === 'erreur') {
        <div class="voile erreur" role="alert">{{ erreur() }}</div>
      }
      @if (glisserActif() && peutInserer()) {
        <div class="depot" [class.survol]="survol()"
             (dragenter)="survol.set(true)" (dragleave)="survol.set(false)"
             (dragover)="$event.preventDefault()" (drop)="deposer($event)">
          <p>Déposez la variable : elle sera insérée à la position du curseur dans le document.</p>
        </div>
      }
    </div>
  `
})
export class EditeurCollaboraComponent implements OnDestroy {
  readonly session = input<SessionEdition | null>(null);
  readonly glisserActif = input(false);

  readonly etatChange = output<EtatEditeur>();
  /** Réponse de Collabora après « Enregistrer » : vrai si le fichier est bien enregistré. */
  readonly enregistre = output<boolean>();
  readonly modifie = output<boolean>();

  readonly etat = signal<EtatEditeur>('vide');
  readonly erreur = signal('');
  readonly survol = signal(false);

  private readonly formulaire = viewChild.required<ElementRef<HTMLFormElement>>('formulaire');
  private readonly cadre = viewChild.required<ElementRef<HTMLIFrameElement>>('cadre');
  private delai?: ReturnType<typeof setTimeout>;
  private readonly ecouteur = (e: MessageEvent) => this.recevoir(e);

  constructor() {
    window.addEventListener('message', this.ecouteur);
  }

  ngOnDestroy(): void {
    window.removeEventListener('message', this.ecouteur);
    clearTimeout(this.delai);
  }

  /** Charge la session courante dans l'iframe (après avoir mis à jour l'entrée « session »). */
  ouvrir(): void {
    this.changerEtat('chargement');
    // Laisse Angular mettre à jour l'action et les champs du formulaire avant l'envoi.
    setTimeout(() => {
      if (!this.session()) { this.changerEtat('vide'); return; }
      this.formulaire().nativeElement.submit();
      clearTimeout(this.delai);
      this.delai = setTimeout(() => {
        if (this.etat() === 'chargement') {
          this.signalerErreur('L\'éditeur ne répond pas. Vérifiez que le service Collabora est démarré, puis rouvrez le modèle.');
        }
      }, 45000);
    });
  }

  fermer(): void {
    clearTimeout(this.delai);
    this.changerEtat('vide');
  }

  peutInserer(): boolean {
    return this.etat() === 'pret' && this.session()?.mode === 'edition';
  }

  /** Insère le texte à la position du curseur. */
  inserer(texte: string): void {
    if (this.peutInserer()) this.envoyer(messageInsertion(texte));
  }

  enregistrer(): void {
    if (this.peutInserer()) this.envoyer(messageEnregistrement());
  }

  deposer(e: DragEvent): void {
    e.preventDefault();
    this.survol.set(false);
    const texte = e.dataTransfer?.getData('text/plain');
    if (texte) this.inserer(texte);
  }

  private recevoir(e: MessageEvent): void {
    const s = this.session();
    // Seulement les messages de l'iframe Collabora, depuis son origine exacte.
    if (!s || e.origin !== s.origineEditeur || e.source !== this.cadre().nativeElement.contentWindow) return;
    const msg = lireMessage(e.data);
    if (!msg) return;
    const v = msg.Values ?? {};
    switch (msg.MessageId) {
      case 'App_LoadingStatus':
        if (v['Status'] === 'Frame_Ready') this.envoyer(message('Host_PostmessageReady'));
        if (v['Status'] === 'Document_Loaded') {
          clearTimeout(this.delai);
          this.changerEtat('pret');
        }
        if (v['Status'] === 'Failed') this.signalerErreur('Collabora n\'a pas pu ouvrir le document.');
        break;
      case 'Doc_ModifiedStatus':
        this.modifie.emit(v['Modified'] === true);
        break;
      case 'Action_Save_Resp':
        this.enregistre.emit(v['success'] === true);
        break;
    }
  }

  private envoyer(contenu: string): void {
    const s = this.session();
    const fenetre = this.cadre().nativeElement.contentWindow;
    if (s && fenetre) fenetre.postMessage(contenu, s.origineEditeur);
  }

  private changerEtat(etat: EtatEditeur): void {
    this.etat.set(etat);
    this.etatChange.emit(etat);
  }

  private signalerErreur(texte: string): void {
    this.erreur.set(texte);
    this.changerEtat('erreur');
  }
}
