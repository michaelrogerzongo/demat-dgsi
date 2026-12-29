import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminUtilisateurService } from '../core/services/admin-utilisateur.service';
import { AuthService } from '../core/services/auth.service';
import { messageErreur } from '../core/services/admin-procedure.service';
import { UtilisateurVue } from '../core/models/utilisateur.model';
import { listeDansAdresse, paginer } from '../shared/pagination';
import { PaginationComponent } from '../shared/pagination.component';

@Component({
  selector: 'app-utilisateurs-admin',
  imports: [RouterLink, PaginationComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Utilisateurs</h1>
          <p>{{ auth.isSuperAdmin() ? 'Ouvrez une fiche pour nommer un administrateur d\\'organisation.' : 'Les agents de votre organisation. Ouvrez une fiche pour nommer un manager de procédure.' }}</p>
        </div>
      </div>

      @if (auth.isSuperAdmin()) {
      <div class="tabs" role="group" aria-label="Filtrer les utilisateurs" style="margin-bottom:12px">
        <button type="button" [attr.aria-pressed]="filtre() === ''" (click)="liste.aller(1, { type: '' })">Tous</button>
        <button type="button" [attr.aria-pressed]="filtre() === 'AGENT'" (click)="liste.aller(1, { type: 'AGENT' })">Agents</button>
        <button type="button" [attr.aria-pressed]="filtre() === 'CITOYEN'" (click)="liste.aller(1, { type: 'CITOYEN' })">Citoyens</button>
      </div>
      }

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr>
                  <th>Nom</th>
                  <th>E-mail</th>
                  <th>Type</th>
                  <th>État</th>
                  <th>Rôles</th>
                  <th class="right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (u of page().lignes; track u.id) {
                  <tr>
                    <td>{{ u.nom }}</td>
                    <td>{{ u.email ?? '—' }}</td>
                    <td>
                      <span class="badge" [class]="u.typeUtilisateur === 'AGENT' ? 'badge badge-info' : 'badge badge-neutral'">
                        {{ u.typeUtilisateur === 'AGENT' ? 'Agent' : 'Citoyen' }}
                      </span>
                    </td>
                    <td>
                      <span class="badge" [class]="u.actif ? 'badge badge-success' : 'badge badge-neutral'">
                        {{ u.actif ? 'Actif' : 'Désactivé' }}
                      </span>
                    </td>
                    <td>
                      @for (a of u.affectations; track a.id) {
                        @if (a.active) { <div>{{ a.profilNom }} <span class="faint">{{ a.organisationNom }}</span></div> }
                      }
                    </td>
                    <td class="right">
                      <div class="row" style="justify-content:flex-end">
                        <a class="btn btn-secondary btn-sm" [routerLink]="['/admin/utilisateurs', u.id]">Fiche</a>
                        @if (gerable(u)) {
                        <button class="btn btn-sm"
                                [class]="u.actif ? 'btn btn-danger btn-sm' : 'btn btn-secondary btn-sm'"
                                type="button" [disabled]="enCours() === u.id" (click)="basculer(u)">
                          {{ u.actif ? 'Désactiver' : 'Activer' }}
                        </button>
                        }
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="6"><div class="empty">{{ auth.isSuperAdmin() ? 'Aucun utilisateur.' : 'Aucun agent dans votre organisation. Le super administrateur peut en ajouter un.' }}</div></td></tr>
                }
              </tbody>
            </table>
          </div>
          <app-pagination [position]="page()" nom="utilisateurs" (aller)="liste.aller($event)" />
        }
      </div>
    </div>
  `
})
export class UtilisateursAdminComponent implements OnInit {
  private admin = inject(AdminUtilisateurService);
  auth = inject(AuthService);
  utilisateurs = signal<UtilisateurVue[]>([]);
  liste = listeDansAdresse();
  filtre = computed(() => {
    const type = this.liste.lire('type');
    return type === 'AGENT' || type === 'CITOYEN' ? type : '';
  });
  page = computed(() => paginer(
    this.utilisateurs()
      .filter(u => !this.filtre() || u.typeUtilisateur === this.filtre())
      .sort((a, b) => a.nom.localeCompare(b.nom, 'fr') || a.id.localeCompare(b.id)),
    this.liste.page()));
  erreur = signal('');
  erreurAction = signal('');
  message = signal('');
  enCours = signal('');

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.admin.lister().subscribe({
      next: data => { this.utilisateurs.set(data ?? []); this.erreur.set(''); },
      error: e => this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.'))
    });
  }

  /** Même règle que le serveur : pas soi-même, et pour un administrateur, les agents de son organisation. */
  gerable(u: UtilisateurVue): boolean {
    if (u.id === this.auth.user()?.id) return false;
    const actives = u.affectations.filter(a => a.active);
    return this.auth.isSuperAdmin() || (actives.length > 0 && actives.every(a => a.profilCode !== 'ADMIN_ORGANISATION'));
  }

  basculer(u: UtilisateurVue): void {
    this.enCours.set(u.id);
    this.erreurAction.set('');
    this.message.set('');
    const appel = u.actif ? this.admin.desactiver(u.id) : this.admin.activer(u.id);
    appel.subscribe({
      next: () => { this.charger(); this.message.set(u.actif ? `${u.nom} est désactivé.` : `${u.nom} est activé.`); this.enCours.set(''); },
      error: e => { this.erreurAction.set(messageErreur(e, 'Le changement n\'a pas pu être enregistré.')); this.enCours.set(''); }
    });
  }
}
