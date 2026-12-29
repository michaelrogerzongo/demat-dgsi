import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminOrganisationService } from '../core/services/admin-organisation.service';
import { AdminUtilisateurService } from '../core/services/admin-utilisateur.service';
import { messageErreur } from '../core/services/admin-procedure.service';
import { OrganisationVue } from '../core/models/organisation.model';
import { listeDansAdresse, paginer } from '../shared/pagination';
import { PaginationComponent } from '../shared/pagination.component';

@Component({
  selector: 'app-organisations-admin',
  imports: [RouterLink, PaginationComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Organisations</h1>
          <p>Les directions et leurs services. Pour nommer un administrateur, ouvrez sa fiche dans <a routerLink="/admin/utilisateurs">Utilisateurs</a>.</p>
        </div>
        <a class="btn btn-primary" routerLink="/admin/organisations/nouvelle">Nouvelle organisation</a>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreurAction()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreurAction() }}</div> }

      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else if (chargement()) {
          <div class="empty">Chargement…</div>
        } @else if (lignes().length === 0) {
          <div class="empty"><h3>Aucune organisation</h3><p>Créez la première avec « Nouvelle organisation ».</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead>
                <tr><th>Organisation</th><th>Rattachée à</th><th>Administrateurs</th><th>État</th><th class="right">Actions</th></tr>
              </thead>
              <tbody>
                @for (l of page().lignes; track l.o.id) {
                  <tr>
                    <td [style.padding-left.px]="22 + l.niveau * 24">
                      @if (l.niveau > 0) { <span class="faint" aria-hidden="true">↳ </span> }<strong>{{ l.o.nom }}</strong>
                    </td>
                    <td>@if (l.o.parentNom) { {{ l.o.parentNom }} } @else { <span class="faint">—</span> }</td>
                    <td>
                      @for (nom of administrateurs().get(l.o.id) ?? []; track $index) { <div>{{ nom }}</div> }
                      @empty { <span class="faint">{{ administrateursCharges() ? 'À nommer' : '—' }}</span> }
                    </td>
                    <td><span [class]="l.o.active ? 'badge badge-success' : 'badge badge-neutral'">{{ l.o.active ? 'Active' : 'Désactivée' }}</span></td>
                    <td class="right">
                      <div class="row" style="justify-content:flex-end">
                        <a class="btn btn-secondary btn-sm" [routerLink]="['/admin/organisations', l.o.id, 'modifier']" [attr.aria-label]="'Modifier ' + l.o.nom">Modifier</a>
                        <button [class]="l.o.active ? 'btn btn-danger btn-sm' : 'btn btn-secondary btn-sm'" type="button"
                                [disabled]="enCours() === l.o.id" (click)="basculer(l.o)">{{ l.o.active ? 'Désactiver' : 'Activer' }}</button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <app-pagination [position]="page()" nom="organisations" (aller)="liste.aller($event)" />
        }
      </div>
    </div>
  `
})
export class OrganisationsAdminComponent implements OnInit {
  private admin = inject(AdminOrganisationService);
  private adminUser = inject(AdminUtilisateurService);
  arborescence = signal<OrganisationVue[]>([]);
  chargement = signal(true);
  administrateursCharges = signal(false);
  /** Noms des administrateurs actifs, par organisation. */
  administrateurs = signal(new Map<string, string[]>());
  /** L'arbre à plat : chaque service suit l'organisation dont il dépend. */
  lignes = computed(() => {
    const out: { o: OrganisationVue; niveau: number }[] = [];
    const parcourir = (liste: OrganisationVue[], niveau: number) => {
      for (const o of liste) {
        out.push({ o, niveau });
        parcourir(o.enfants ?? [], niveau + 1);
      }
    };
    parcourir(this.arborescence(), 0);
    return out;
  });
  liste = listeDansAdresse();
  page = computed(() => paginer(this.lignes(), this.liste.page()));
  erreur = signal('');
  erreurAction = signal('');
  message = signal('');
  enCours = signal('');

  ngOnInit(): void {
    this.charger();
    this.adminUser.lister('AGENT').subscribe({
      next: users => {
        const noms = new Map<string, string[]>();
        for (const u of users.filter(x => x.actif)) {
          for (const a of u.affectations) {
            if (a.active && a.profilCode === 'ADMIN_ORGANISATION') {
              noms.set(a.organisationId, [...(noms.get(a.organisationId) ?? []), u.nom]);
            }
          }
        }
        this.administrateurs.set(noms);
        this.administrateursCharges.set(true);
      },
      error: () => {}
    });
  }

  charger(): void {
    this.admin.arborescence().subscribe({
      next: data => { this.arborescence.set(data ?? []); this.erreur.set(''); this.chargement.set(false); },
      error: e => { this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.')); this.chargement.set(false); }
    });
  }

  basculer(o: OrganisationVue): void {
    this.enCours.set(o.id);
    this.erreurAction.set('');
    this.message.set('');
    const appel = o.active ? this.admin.desactiver(o.id) : this.admin.activer(o.id);
    appel.subscribe({
      next: () => { this.charger(); this.message.set(o.active ? `${o.nom} est désactivée.` : `${o.nom} est activée.`); this.enCours.set(''); },
      error: e => { this.erreurAction.set(messageErreur(e, 'Le changement n\'a pas pu être enregistré.')); this.enCours.set(''); }
    });
  }
}
