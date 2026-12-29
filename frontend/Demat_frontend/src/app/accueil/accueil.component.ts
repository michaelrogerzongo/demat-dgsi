import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CatalogueService } from '../core/services/catalogue.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { rechercher } from './recherche';
import { numeroDossier } from '../suivi/numero';

/** Page d'accueil publique : les procédures publiées, sans connexion. */
@Component({
  selector: 'app-accueil',
  imports: [RouterLink],
  styles: [`
    .hero { position: relative; isolation: isolate; overflow: hidden; background: #003a12; color: #fff; }
    /* Monument des Héros nationaux, Ouagadougou. Photo CC0, Wikimedia Commons, « DSC 0597-10 ». */
    .hero img { position: absolute; z-index: -2; top: 0; right: 0; width: 68%; height: 100%; object-fit: cover; object-position: 43% 50%; }
    .hero::before { content: ''; position: absolute; z-index: -1; inset: 0; background: linear-gradient(90deg, #003a12 32%, rgba(0,58,18,.82) 48%, rgba(0,58,18,.3) 70%, rgba(0,58,18,.18)); }
    .hero > div { max-width: 1280px; margin: 0 auto; padding: 84px 28px 88px; }
    .hero h1 { font-size: clamp(2rem, 4.4vw, 3.1rem); line-height: 1.12; max-width: 14ch; }
    .hero p { color: #dcecdd; font-size: 1.08rem; max-width: 46ch; margin: 16px 0 30px; }
    .hero form { display: flex; max-width: 560px; background: #fff; border-radius: var(--r-md); padding: 6px; }
    .hero form:focus-within { box-shadow: 0 0 0 3px var(--accent); }
    .hero .input { flex: 1; min-width: 0; border: 0; box-shadow: none; padding: 12px 14px; font-size: 1rem; }
    .titre { display: flex; align-items: baseline; justify-content: space-between; gap: 16px; margin-bottom: 18px; }
    .titre h2, .etapes h2, .suivi h2 { font-size: 1.5rem; }
    .tile h3 { font-size: 1.08rem; font-weight: 650; }
    .etapes { margin-top: 56px; }
    .etapes ol { list-style: none; margin: 18px 0 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 24px 32px; }
    .etapes li { border-top: 3px solid var(--primary); padding-top: 14px; }
    .etapes li p { color: var(--muted); margin-top: 4px; }
    .suivi { margin-top: 48px; display: flex; align-items: center; justify-content: space-between; gap: 16px 24px; flex-wrap: wrap; }
    .suivi form { display: flex; gap: 8px; flex: 0 1 340px; }
    .suivi p { color: var(--muted); margin-top: 4px; }
    @media (max-width: 820px) {
      .hero img { width: 100%; }
      .hero::before { background: linear-gradient(180deg, rgba(0,58,18,.72), rgba(0,58,18,.9)); }
      .hero > div { padding: 44px 16px 40px; }
    }
  `],
  template: `
    <section class="hero">
      <img src="/images/monument-heros-nationaux.webp" alt="" />
      <div>
      <h1>Vos démarches administratives en ligne</h1>
      <p>Consultez librement les démarches et les pièces à préparer. La connexion n'est demandée qu'au moment de faire votre demande.</p>
      <form role="search" (submit)="$event.preventDefault(); resultats.scrollIntoView({ behavior: 'smooth' })">
        <input id="q" class="input" type="search" placeholder="Nom de la démarche" autocomplete="off" aria-label="Rechercher une démarche"
               [value]="recherche()" (input)="recherche.set($any($event.target).value)" />
        <button class="btn btn-primary" type="submit">Rechercher</button>
      </form>
    </div></section>

    <div class="page">
      <section #resultats aria-labelledby="titre-demarches">
        <div class="titre">
          <h2 id="titre-demarches">Démarches disponibles</h2>
          <span class="faint" role="status">{{ compte() }}</span>
        </div>

        @if (chargement()) {
          <div class="card empty">Chargement des démarches…</div>
        } @else if (erreur()) {
          <div class="card empty">
            <h3>Les démarches n'ont pas pu être chargées</h3>
            <p>Le serveur ne répond pas. Réessayez dans un instant.</p>
            <button class="btn btn-secondary" type="button" (click)="charger()">Réessayer</button>
          </div>
        } @else {
          <div class="tiles tiles-large">
            @for (p of trouvees(); track p.id) {
              <article class="card tile">
                @if (p.organisationNom) { <span class="faint">{{ p.organisationNom }}</span> }
                <h3>{{ p.libelle }}</h3>
                @if (p.description) { <p>{{ p.description }}</p> }
                <div class="tile-foot">
                  <a [routerLink]="['/demarches', p.code]" [attr.aria-label]="'Pièces et étapes : ' + p.libelle">Pièces et étapes</a>
                  <a class="btn btn-primary btn-sm" routerLink="/dossiers/nouveau" [queryParams]="{ procedure: p.code }"
                     [attr.aria-label]="'Faire la demande : ' + p.libelle">Faire la demande</a>
                </div>
              </article>
            }
          </div>
          @if (trouvees().length === 0) {
            <div class="card empty">
              @if (recherche().trim()) {
                <h3>Aucune démarche ne correspond à « {{ recherche().trim() }} »</h3>
                <button class="btn btn-secondary" type="button" (click)="recherche.set('')">Voir toutes les démarches</button>
              } @else {
                <h3>Aucune démarche n'est publiée pour le moment</h3>
              }
            </div>
          }
        }
      </section>

      <section class="etapes" aria-labelledby="titre-etapes">
        <h2 id="titre-etapes">Comment faire une demande</h2>
        <ol>
          <li><h3>1. Choisissez votre démarche</h3><p>Vérifiez les informations et les pièces à préparer.</p></li>
          <li><h3>2. Connectez-vous et remplissez</h3><p>Le formulaire de la démarche s'ouvre juste après la connexion.</p></li>
          <li><h3>3. Suivez votre dossier</h3><p>Vous voyez l'avancement à chaque étape du traitement.</p></li>
        </ol>
      </section>

      <section class="card card-pad suivi" aria-labelledby="titre-suivi">
        <div>
          <h2 id="titre-suivi">Vous avez déjà fait une demande ?</h2>
          <p>Saisissez son numéro pour voir où elle en est, sans vous connecter.</p>
        </div>
        <form (submit)="$event.preventDefault(); suivre(numero.value)">
          <input #numero class="input mono" type="text" placeholder="D-0050" aria-label="Numéro du dossier" autocomplete="off" />
          <button class="btn btn-primary" type="submit">Suivre</button>
        </form>
      </section>
    </div>
  `
})
export class AccueilComponent implements OnInit {
  private catalogue = inject(CatalogueService);
  private router = inject(Router);

  procedures = signal<ProcedureDto[]>([]);
  recherche = signal('');
  chargement = signal(true);
  erreur = signal(false);
  trouvees = computed(() => rechercher(this.procedures(), this.recherche()));
  compte = computed(() => {
    const n = this.trouvees().length;
    return this.chargement() || this.erreur() || n === 0 ? '' : n === 1 ? '1 démarche' : `${n} démarches`;
  });

  ngOnInit(): void {
    this.charger();
  }

  suivre(saisie: string): void {
    const numero = numeroDossier(saisie);
    this.router.navigate(numero ? ['/suivi', numero] : ['/suivi']);
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(false);
    this.catalogue.getProcedures().subscribe({
      next: data => { this.procedures.set(data ?? []); this.chargement.set(false); },
      error: () => { this.erreur.set(true); this.chargement.set(false); }
    });
  }
}
