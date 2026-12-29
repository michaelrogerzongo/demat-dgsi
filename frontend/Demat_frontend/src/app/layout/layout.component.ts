import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/services/auth.service';
import { FileAttenteService } from '../core/services/file-attente.service';
import { MesNotificationsService } from '../core/services/mes-notifications.service';
import { ProfilService } from '../core/services/profil.service';

interface Lien { url: string; libelle: string; icone: string; exact?: boolean; compteur?: 'dossiers' | 'notifications'; }
interface Groupe { titre: string; liens: Lien[]; }

const TABLEAU: Lien = { url: '/dashboard', libelle: 'Tableau de bord', icone: 'M3 3h7v9H3zM14 3h7v5h-7zM14 12h7v9h-7zM3 16h7v5H3z' };
const CATALOGUE: Lien = { url: '/catalogue', libelle: 'Procédures publiées', icone: 'M4 5a2 2 0 0 1 2-2h13v18H6a2 2 0 0 1-2-2zM4 17h15M8 7h7' };
const MES_DOSSIERS: Lien = { url: '/dossiers', libelle: 'Mes dossiers', exact: true, icone: 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z' };
const FILE: Lien = { url: '/agent/queue', libelle: 'Mes dossiers', compteur: 'dossiers', icone: 'M4 13l2-8h12l2 8v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1zM4 13h5l1 2h4l1-2h5' };
const PROCEDURES: Lien = { url: '/admin/procedures', libelle: 'Procédures', icone: 'M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01' };
const ORGANISATIONS: Lien = { url: '/admin/organisations', libelle: 'Organisations', icone: 'M4 21V8l8-4 8 4v13M2 21h20M9 21v-6h6v6M9 11h.01M15 11h.01' };
const UTILISATEURS: Lien = { url: '/admin/utilisateurs', libelle: 'Utilisateurs', icone: 'M9 4.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM2.5 20c0-3.5 3-6 6.5-6s6.5 2.5 6.5 6M16 4.5a3.5 3.5 0 0 1 0 7M21.5 20c0-2.5-1.5-4.5-4-5.5' };
const MODELES: Lien = { url: '/admin/modeles-document', libelle: 'Modèles de documents', icone: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6M8 13h8M8 17h5' };
const NOTIFICATIONS: Lien = { url: '/admin/notifications', libelle: 'Notifications', icone: 'M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8zM10 21a2 2 0 0 0 4 0' };
const MES_NOTIFICATIONS: Lien = { ...NOTIFICATIONS, url: '/notifications', compteur: 'notifications' };
const REFERENTIELS: Lien[] = [
  { url: '/admin/referentiels/types-operations', libelle: 'Types d\'opérations', icone: 'M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L2 12V2h10l8.6 8.6a2 2 0 0 1 0 2.8zM7 7h.01' },
  { url: '/admin/referentiels/types-documents', libelle: 'Types de documents', icone: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6' },
  { url: '/admin/referentiels/regles-escalade', libelle: 'Règles d\'escalade', icone: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2' }
];

/** Citoyen : barre en haut, peu de choix. Agents et administrateurs : menu latéral. */
@Component({
  selector: 'app-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styles: [`
    :host { display: block; min-height: 100vh; }
    .shell.pro { display: grid; grid-template-columns: 272px minmax(0, 1fr); min-height: 100vh; }
    .bar { background: var(--barre); color: #fff; display: flex; }
    .pro .bar { flex-direction: column; position: sticky; top: 0; height: 100vh; overflow-y: auto; padding: 18px 12px 14px; }
    .public .bar { align-items: center; gap: 24px; padding: 10px max(28px, calc((100vw - 1224px) / 2)); }
    .brand { display: flex; align-items: center; gap: 12px; color: #fff; padding: 0 6px; }
    .brand:hover { text-decoration: none; }
    /* Le fichier du logo a de larges marges : on l'agrandit dans un cadre rond. */
    .logo { width: 46px; height: 46px; border-radius: 50%; background: #fff; overflow: hidden; flex: none; }
    .logo img { display: block; width: 100%; height: 100%; transform: scale(2.2); }
    .brand strong { display: block; font-weight: 700; line-height: 1.2; white-space: nowrap; }
    .brand span { font-size: .87rem; color: var(--sur-barre); white-space: nowrap; }
    nav { display: flex; gap: 2px; flex: 1; }
    .pro nav { flex-direction: column; padding: 14px 0; }
    .groupe { font-size: .87rem; font-weight: 700; color: var(--sur-barre); padding: 18px 10px 6px; }
    nav a { display: flex; align-items: center; gap: 11px; padding: 10px; border-radius: var(--r-sm); color: #fff; font-size: .95rem; font-weight: 600; }
    nav a:hover { text-decoration: none; background: rgba(255,255,255,.07); color: #fff; }
    nav a.active { background: rgba(255,255,255,.18); color: #fff; font-weight: 750; }
    nav svg { width: 17px; height: 17px; flex: none; }
    .public nav svg { display: none; }
    .public nav a { padding: 10px 14px; }
    .compte { margin-left: auto; background: var(--accent); color: #2b1600; font-size: .87rem; font-weight: 700; padding: 1px 7px; border-radius: 4px; }
    .me { display: flex; align-items: center; gap: 12px; }
    .pro .me { border-top: 1px solid rgba(255,255,255,.14); padding: 14px 6px 0; align-items: flex-start; }
    .me .who { min-width: 0; flex: 1; }
    .me strong { display: block; color: #fff; font-size: .9rem; font-weight: 600; }
    .me span { display: block; font-size: .87rem; color: var(--sur-barre); line-height: 1.4; }
    .bar button { font: inherit; font-size: .88rem; font-weight: 600; min-height: 40px; color: #fff; background: none; border: 1px solid rgba(255,255,255,.35); border-radius: var(--r-sm); padding: 7px 11px; cursor: pointer; white-space: nowrap; }
    .bar button:hover { background: rgba(255,255,255,.1); }
    .bar :focus-visible { outline-color: #fff; }
    .menu { display: none; }
    @media (max-width: 900px) {
      .shell.pro { display: block; }
      .shell .bar { position: sticky; top: 0; z-index: 5; flex-flow: row wrap; align-items: center; height: auto; max-height: 100vh; padding: 10px 16px; gap: 0; }
      .menu { display: block; margin-left: auto; }
      nav, .me { display: none; }
      .open nav { display: flex; flex-direction: column; flex-basis: 100%; padding: 12px 0; }
      .open .me { display: flex; flex-basis: 100%; padding: 14px 6px 4px; border-top: 1px solid rgba(255,255,255,.14); }
    }
  `],
  template: `
    <div class="shell" [class.pro]="auth.isAgent()" [class.public]="!auth.isAgent()">
      <header class="bar" [class.open]="menuOuvert()">
        <a class="brand" routerLink="/dashboard">
          <div class="logo"><img src="/logo-dgsi.png" alt="" /></div>
          <div><strong>Démat DGSI</strong><span>Démarches en ligne</span></div>
        </a>
        <button class="menu" type="button" (click)="menuOuvert.set(!menuOuvert())" [attr.aria-expanded]="menuOuvert()">Menu</button>
        <nav aria-label="Navigation principale">
          @for (g of groupes(); track g.titre) {
            @if (g.titre) { <div class="groupe">{{ g.titre }}</div> }
            @for (l of g.liens; track l.url) {
              <a [routerLink]="l.url" routerLinkActive="active" ariaCurrentWhenActive="page"
                 [routerLinkActiveOptions]="{ exact: !!l.exact }">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path [attr.d]="l.icone" /></svg>
                {{ l.libelle }}
                @if (compte(l); as n) { <span class="compte" aria-hidden="true">{{ n }}</span> }
              </a>
            }
          }
        </nav>
        <div class="me">
          <div class="who">
            <strong>{{ profil.moi()?.nom ?? auth.displayName() }}</strong>
            @for (p of profil.libelles(); track p) { <span>{{ p }}</span> }
            @empty { <span>{{ auth.roleLabel() }}</span> }
          </div>
          <button type="button" (click)="auth.logout()">Quitter</button>
        </div>
      </header>
      <main>
        @if (profil.compteDesactive()) {
          <div class="page"><div class="alert alert-error" role="alert">
            Votre compte est désactivé. Contactez l'administrateur de votre organisation.
          </div></div>
        } @else {
          <router-outlet />
        }
      </main>
    </div>
  `
})
export class LayoutComponent {
  auth = inject(AuthService);
  profil = inject(ProfilService);
  private file = inject(FileAttenteService);
  private notifications = inject(MesNotificationsService);

  menuOuvert = signal(false);
  aTraiter = signal(0);

  /** Les menus du rapport Deliacte, chapitre 2.1 : un par rôle, réunis si la personne en a plusieurs. */
  groupes = computed<Groupe[]>(() => {
    if (!this.auth.isAgent()) {
      return [{ titre: '', liens: [{ ...TABLEAU, libelle: 'Accueil' }, MES_DOSSIERS, { ...CATALOGUE, libelle: 'Démarches' }, MES_NOTIFICATIONS] }];
    }
    const superAdmin = this.auth.isSuperAdmin();
    const admin = this.profil.adminOrganisation();
    const manager = this.profil.manager();
    const traite = manager || this.profil.aProfil('INTERVENANT') || this.aTraiter() > 0;

    const g: Groupe[] = [{ titre: '', liens: traite ? [TABLEAU, FILE] : [TABLEAU] }];
    const gestion: Lien[] = [];
    if (superAdmin) gestion.push(ORGANISATIONS);
    if (admin || manager) gestion.push(PROCEDURES);
    if (admin || manager) gestion.push(MODELES);
    if (superAdmin || admin) gestion.push(UTILISATEURS);
    if (gestion.length) g.push({ titre: 'Gestion', liens: gestion });
    if (superAdmin) g.push({ titre: 'Paramètres', liens: [...REFERENTIELS, NOTIFICATIONS] });
    g.push({ titre: 'Consultation', liens: [CATALOGUE] });
    return g;
  });

  constructor() {
    this.profil.charger().subscribe();
    this.compter();
    inject(Router).events.subscribe(e => {
      if (e instanceof NavigationEnd) {
        this.menuOuvert.set(false);
        this.compter();
      }
    });
  }

  compte(l: Lien): number {
    return l.compteur === 'dossiers' ? this.aTraiter() : l.compteur === 'notifications' ? this.notifications.nonLues() : 0;
  }

  private compter(): void {
    if (!this.auth.isAgent()) { this.notifications.compter(); return; }
    this.file.lister().subscribe({ next: l => this.aTraiter.set(l?.length ?? 0), error: () => {} });
  }
}
