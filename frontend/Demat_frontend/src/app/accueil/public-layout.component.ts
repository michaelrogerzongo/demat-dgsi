import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/services/auth.service';

/** En-tête et pied des pages ouvertes à tous, sans connexion. */
@Component({
  selector: 'app-public-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styles: [`
    :host { display: flex; flex-direction: column; min-height: 100vh; }
    header { background: var(--surface); border-bottom: 1px solid var(--line); }
    .bar { max-width: 1160px; margin: 0 auto; padding: 10px 28px; display: flex; align-items: center; gap: 12px 24px; flex-wrap: wrap; }
    .brand { display: flex; align-items: center; gap: 12px; color: var(--ink); }
    .brand:hover { text-decoration: none; }
    /* Le fichier du logo a de larges marges : on l'agrandit dans un cadre rond. */
    .logo { width: 46px; height: 46px; border-radius: 50%; background: #fff; overflow: hidden; flex: none; }
    .logo img { display: block; width: 100%; height: 100%; transform: scale(2.2); }
    .brand strong { display: block; line-height: 1.2; white-space: nowrap; }
    .brand span { font-size: .76rem; color: var(--muted); white-space: nowrap; }
    nav { display: flex; align-items: center; gap: 4px; margin-left: auto; }
    nav a { color: var(--ink); font-size: .92rem; font-weight: 500; padding: 10px 14px; border-radius: var(--r-sm); }
    nav a:hover { text-decoration: none; background: var(--sunken); }
    nav a.active { color: var(--primary); background: var(--primary-soft); font-weight: 600; }
    main { flex: 1; }
    footer { border-top: 1px solid var(--line); background: var(--surface); color: var(--muted); font-size: .85rem; }
    footer div { max-width: 1160px; margin: 0 auto; padding: 18px 28px; }
    @media (max-width: 720px) {
      .bar { padding: 10px 16px; }
      .bar .btn { margin-left: auto; }
      nav { order: 3; flex-basis: 100%; margin: 0; }
      nav a { padding: 8px 10px; }
      .brand span { display: none; }
      footer div { padding: 16px; }
    }
  `],
  template: `
    <header>
      <div class="bar">
        <a class="brand" routerLink="/">
          <div class="logo"><img src="/logo-dgsi.png" alt="" /></div>
          <div><strong>Démat DGSI</strong><span>Démarches en ligne</span></div>
        </a>
        <nav aria-label="Navigation principale">
          <a routerLink="/" routerLinkActive="active" ariaCurrentWhenActive="page" [routerLinkActiveOptions]="{ exact: true }">Démarches</a>
          <a routerLink="/suivi" routerLinkActive="active" ariaCurrentWhenActive="page">Suivre un dossier</a>
        </nav>
        @if (auth.connecte()) {
          <a class="btn btn-primary" routerLink="/dashboard">Mon espace</a>
        } @else {
          <button class="btn btn-primary" type="button" (click)="auth.login()">Se connecter</button>
        }
      </div>
    </header>
    <main><router-outlet (activate)="enHaut()" /></main>
    <footer><div>Démat DGSI, Burkina Faso</div></footer>
  `
})
export class PublicLayoutComponent {
  auth = inject(AuthService);

  enHaut(): void {
    window.scrollTo(0, 0);
  }
}
