import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminUtilisateurService } from '../core/services/admin-utilisateur.service';
import { AdminOrganisationService } from '../core/services/admin-organisation.service';
import { AuthService } from '../core/services/auth.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { AffectationVue, UtilisateurVue } from '../core/models/utilisateur.model';
import { OrganisationVue } from '../core/models/organisation.model';
import { estManagerSur } from './managers';

type RoleOrganisation = 'ADMIN_ORGANISATION' | 'INTERVENANT';
const PROFIL_MANAGER = '00000000-0000-0000-0000-000000000003';
const PROFILS: Record<RoleOrganisation, string> = {
  ADMIN_ORGANISATION: '00000000-0000-0000-0000-000000000002',
  INTERVENANT: '00000000-0000-0000-0000-000000000004'
};

const LIBELLES: Record<RoleOrganisation, string> = {
  ADMIN_ORGANISATION: 'Administrateur d\'organisation',
  INTERVENANT: 'Agent simple'
};

/** Nomination en cascade (rapport 4.3) : le super administrateur place un agent ou un administrateur dans une organisation, l'administrateur des procédures. */
@Component({
  selector: 'app-utilisateur-detail',
  imports: [FormsModule, RouterLink],
  styles: [`
    .choix { padding: 0; margin: 0 0 20px; }
    .choix label { display: flex; gap: 12px; align-items: flex-start; padding: 12px 22px; border-top: 1px solid var(--line); cursor: pointer; }
    .choix label:has(input:checked) { background: var(--primary-soft); }
    .choix input { margin-top: 4px; accent-color: var(--primary); width: 16px; height: 16px; }
    .choix strong, .choix small { display: block; }
    .choix strong { font-weight: 600; }
    .deux { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 16px; }
    .choix small { color: var(--muted); font-size: .84rem; }
  `],
  template: `
    <div class="page">
      <a class="back" routerLink="/admin/utilisateurs">← Utilisateurs</a>

      @if (utilisateur(); as u) {
        <div class="page-head">
          <div>
            <h1>{{ u.nom }}</h1>
            <p>{{ u.email ?? 'Pas d\\'e-mail' }} · {{ u.typeUtilisateur === 'AGENT' ? 'Agent' : 'Citoyen' }}</p>
          </div>
          <span [class]="u.actif ? 'badge badge-success' : 'badge badge-danger'">{{ u.actif ? 'Compte actif' : 'Compte désactivé' }}</span>
        </div>

        @if (message()) { <div class="alert alert-info section" role="status">{{ message() }}</div> }
        @if (erreurAction()) { <div class="alert alert-error section" role="alert">{{ erreurAction() }}</div> }

        <div class="split">
          <div>
            <div class="card section">
              <div class="card-head"><h2>Rôles attribués</h2></div>
              @if (u.typeUtilisateur === 'CITOYEN') {
                <div class="empty">
                  <h3>Un citoyen ne reçoit pas de rôle de gestion</h3>
                  <p>Donnez-lui d'abord le rôle agent dans Keycloak, puis demandez-lui de se reconnecter.</p>
                </div>
              } @else {
                @if (roles().length) {
                  <div class="table-wrap">
                    <table class="table">
                      <thead><tr><th>Organisation</th><th>Rôle</th><th class="right">Action</th></tr></thead>
                      <tbody>
                        @for (a of roles(); track a.id) {
                          <tr>
                            <td><strong>{{ a.organisationNom }}</strong></td>
                            <td>{{ libelleRole(a) }}</td>
                            <td class="right">
                              @if (retirable(a)) {
                                <button class="btn btn-danger btn-sm" type="button" [attr.aria-label]="'Retirer le rôle ' + libelleRole(a) + ' dans ' + a.organisationNom"
                                        [disabled]="enCours() !== ''" (click)="retirer(a)">Retirer</button>
                              } @else if (auth.isSuperAdmin() && a.profilCode === 'RESPONSABLE_PROCEDURE') {
                                <span class="faint">Géré par l'administrateur de l'organisation</span>
                              }
                            </td>
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                } @else {
                  <div class="empty"><h3>Aucun rôle attribué</h3>
                    <p>{{ auth.isSuperAdmin() ? 'Choisissez une organisation et un rôle ci-dessous.' : 'Un manager peut l\\'affecter à une opération depuis la configuration de sa procédure.' }}</p></div>
                }
              }
            </div>

            @if (u.typeUtilisateur === 'AGENT' && u.actif) {
              @if (auth.isSuperAdmin()) {
                <section class="card card-pad stack section">
                  <div>
                    <h2>Attribuer un rôle</h2>
                    <p class="muted">Choisissez l'organisation, puis le rôle. Une personne a un seul de ces rôles par organisation.</p>
                  </div>
                  @if (organisations().length) {
                    <div class="deux">
                      <div class="field">
                        <label for="r-org">Organisation</label>
                        <select id="r-org" class="input" [(ngModel)]="organisationChoisie" [disabled]="enCours() !== ''">
                          <option value="">Choisir une organisation…</option>
                          @for (o of organisations(); track o.id) { <option [value]="o.id">{{ o.nom }}{{ o.parentNom ? ' (' + o.parentNom + ')' : '' }}</option> }
                        </select>
                      </div>
                      <div class="field">
                        <label for="r-role">Rôle</label>
                        <select id="r-role" class="input" [(ngModel)]="roleChoisi" [disabled]="enCours() !== ''">
                          <option value="">Choisir un rôle…</option>
                          <option value="INTERVENANT">Agent simple</option>
                          <option value="ADMIN_ORGANISATION">Administrateur d'organisation</option>
                        </select>
                      </div>
                    </div>
                    @switch (roleChoisi()) {
                      @case ('INTERVENANT') { <p class="muted">Les managers de l'organisation pourront l'associer à leurs opérations.</p> }
                      @case ('ADMIN_ORGANISATION') { <p class="muted">Il gérera l'organisation et les services qui lui sont rattachés.</p> }
                    }
                    @if (avertissement()) { <div class="alert alert-info" role="status">{{ avertissement() }}</div> }
                    <div><button class="btn btn-primary" type="button" [disabled]="!attribuable()" (click)="attribuer()">Attribuer le rôle</button></div>
                  } @else { <p class="muted">Créez d'abord une <a routerLink="/admin/organisations/nouvelle">organisation</a>.</p> }
                </section>
              } @else {
                <fieldset class="card choix section" [disabled]="enCours() !== ''">
                  <div class="card-pad">
                    <h2>Manager de procédure</h2>
                    <p class="muted">Donnez-lui le rôle, même sans procédure : vous pourrez ensuite le choisir comme manager en créant une procédure. Un clic enregistre.</p>
                  </div>
                  @for (o of organisations(); track o.id) {
                    <label><input type="checkbox" [checked]="estManager(o.id)" (change)="basculerManager(o, $event)" />
                      <span><strong>Manager de procédure : {{ o.nom }}</strong>@if (o.parentNom) { <small>{{ o.parentNom }}</small> }</span></label>
                  }
                </fieldset>
                @if (managerQuelquePart()) {
                <fieldset class="card choix section" [disabled]="enCours() !== ''">
                  <div class="card-pad">
                    <h2>Procédures confiées</h2>
                    <p class="muted">Cochez les procédures qu'il gère. Tout décocher ne lui retire pas le rôle de manager.</p>
                  </div>
                  @for (p of proceduresPossibles(); track p.id) {
                    <label><input type="checkbox" [checked]="p.responsableId === u.id" (change)="basculerProcedure(p, $event)" />
                      <span><strong>{{ p.libelle }}</strong>
                        <small>{{ p.responsableId === u.id ? p.organisationNom : p.responsableNom ? 'Manager actuel : ' + p.responsableNom : 'Sans manager' }}</small></span></label>
                  } @empty { <div class="empty">Pas encore de procédure. Il pourra être choisi à la création de la première.</div> }
                </fieldset>
                }
              }
            }
          </div>
          <aside class="card card-pad">
            <dl class="facts">
              <div><dt>Téléphone</dt><dd>{{ u.telephone ?? '—' }}</dd></div>
              <div><dt>CNIB</dt><dd>{{ u.numeroCnib ?? '—' }}</dd></div>
              <div><dt>Date de naissance</dt><dd>{{ u.dateNaissance ?? '—' }}</dd></div>
              <div><dt>Identifiant</dt><dd class="mono faint" style="white-space:normal">{{ u.id }}</dd></div>
            </dl>
          </aside>
        </div>
      } @else if (erreurAction()) {
        <div class="alert alert-error" role="alert">{{ erreurAction() }}</div>
      } @else {
        <div class="empty">Chargement…</div>
      }
    </div>
  `
})
export class UtilisateurDetailComponent implements OnInit {
  private admin = inject(AdminUtilisateurService);
  private adminOrg = inject(AdminOrganisationService);
  private route = inject(ActivatedRoute);
  private adminProcedures = inject(AdminProcedureService);
  auth = inject(AuthService);

  utilisateur = signal<UtilisateurVue | null>(null);
  /** Rôles actifs, une ligne par organisation et par rôle. */
  roles = computed(() => (this.utilisateur()?.affectations ?? []).filter(a => a.active)
    .sort((a, b) => a.organisationNom.localeCompare(b.organisationNom) || a.profilNom.localeCompare(b.profilNom)));
  organisationChoisie = signal('');
  roleChoisi = signal<RoleOrganisation | ''>('');
  /** Le rôle déjà donné dans l'organisation choisie, que le nouveau remplacera. */
  private roleActuel = computed(() => this.role(this.organisationChoisie()));
  attribuable = computed(() => !this.enCours() && !!this.organisationChoisie() && !!this.roleChoisi()
    && this.roleActuel() !== this.roleChoisi());
  avertissement = computed(() => {
    const actuel = this.roleActuel();
    if (!this.organisationChoisie() || !this.roleChoisi() || !actuel) return '';
    return actuel === this.roleChoisi() ? 'Cette personne a déjà ce rôle dans cette organisation.'
      : `Ce rôle remplacera son rôle actuel dans cette organisation : ${LIBELLES[actuel]}.`;
  });
  organisations = signal<OrganisationVue[]>([]);
  procedures = signal<ProcedureDto[]>([]);
  message = signal('');
  erreurAction = signal('');
  enCours = signal('');

  private utilisateurId = '';

  ngOnInit(): void {
    this.utilisateurId = this.route.snapshot.paramMap.get('id') ?? '';
    this.adminOrg.arborescence().subscribe({
      next: list => {
        const plat: OrganisationVue[] = [];
        const collecter = (orgs: OrganisationVue[]) => {
          for (const o of orgs) {
            if (o.active) plat.push(o);
            if (o.enfants?.length) collecter(o.enfants);
          }
        };
        collecter(list ?? []);
        this.organisations.set(plat);
      }
    });
    this.charger();
  }

  charger(): void {
    this.adminProcedures.lister().subscribe({
      next: l => this.procedures.set((l ?? []).filter(p => p.administrable && p.organisationId)),
      error: () => {}
    });
    this.admin.consulter(this.utilisateurId).subscribe({
      next: u => this.utilisateur.set(u),
      error: e => this.erreurAction.set(messageErreur(e, 'Impossible de charger l\'utilisateur.'))
    });
  }

  role(organisationId: string): RoleOrganisation | '' {
    return this.affectation(organisationId, 'ADMIN_ORGANISATION') ? 'ADMIN_ORGANISATION'
      : this.affectation(organisationId, 'INTERVENANT') ? 'INTERVENANT' : '';
  }

  estManager(organisationId: string): boolean {
    return !!this.affectation(organisationId, 'RESPONSABLE_PROCEDURE');
  }

  managerQuelquePart = computed(() => this.utilisateur()?.affectations
    .some(a => a.active && a.profilCode === 'RESPONSABLE_PROCEDURE') ?? false);

  /** Les procédures des organisations où il est manager, services rattachés compris. */
  proceduresPossibles = computed(() => this.procedures().filter(p => p.responsableId === this.utilisateur()?.id
    || estManagerSur(this.utilisateur(), p.organisationId!, this.organisations())));

  basculerManager(o: OrganisationVue, e: Event): void {
    const a = this.affectation(o.id, 'RESPONSABLE_PROCEDURE');
    this.executer(a ? this.admin.revoquerAffectation(a.id)
      : this.admin.creerAffectation({ utilisateurId: this.utilisateurId, organisationId: o.id, profilId: PROFIL_MANAGER }),
      a ? `N'est plus manager de procédure à ${o.nom}.` : `Est maintenant manager de procédure à ${o.nom}.`, e);
  }

  private affectation(organisationId: string, role: RoleOrganisation | 'RESPONSABLE_PROCEDURE'): AffectationVue | undefined {
    return this.utilisateur()?.affectations.find(a =>
      a.active && a.profilCode === role && a.organisationId === organisationId);
  }

  libelleRole(a: AffectationVue): string {
    return LIBELLES[a.profilCode as RoleOrganisation] ?? a.profilNom;
  }

  /** Un seul rôle par organisation : le serveur remplace l'ancien par le nouveau. */
  attribuer(): void {
    const o = this.organisations().find(x => x.id === this.organisationChoisie());
    const role = this.roleChoisi();
    if (!o || !role) return;
    this.executer(this.admin.creerAffectation({ utilisateurId: this.utilisateurId, organisationId: o.id, profilId: PROFILS[role] }),
      `Rôle « ${LIBELLES[role]} » attribué dans ${o.nom}.`, undefined, () => {
        this.organisationChoisie.set('');
        this.roleChoisi.set('');
      });
  }

  basculerProcedure(p: ProcedureDto, e: Event): void {
    const retrait = p.responsableId === this.utilisateurId;
    this.executer(this.adminProcedures.remplacerOrganisationResponsable(p.code, {
      organisationId: p.organisationId!, responsableId: retrait ? null : this.utilisateurId
    }), retrait ? `N'est plus manager de « ${p.libelle} ».` : `Manager de « ${p.libelle} ».`, e);
  }

  /** Le super administrateur retire les rôles qu'il donne ; l'administrateur, celui d'agent (celui de manager se décoche). */
  retirable(a: AffectationVue): boolean {
    if (this.auth.isSuperAdmin()) return a.profilCode in PROFILS;
    return a.profilCode === 'INTERVENANT' && this.organisations().some(o => o.id === a.organisationId);
  }

  retirer(a: AffectationVue): void {
    this.executer(this.admin.revoquerAffectation(a.id), `Rôle « ${this.libelleRole(a)} » retiré dans ${a.organisationNom}.`);
  }

  private executer(appel: Observable<unknown>, succes: string, e?: Event, apres?: () => void): void {
    this.enCours.set('oui');
    this.erreurAction.set('');
    this.message.set('');
    appel.subscribe({
      next: () => { this.message.set(succes); this.enCours.set(''); apres?.(); this.charger(); },
      error: err => {
        // Refus du serveur : la case reprend son état d'avant le clic.
        const case_ = e?.target as HTMLInputElement | undefined;
        if (case_) case_.checked = !case_.checked;
        this.erreurAction.set(messageErreur(err, 'Le changement n\'a pas pu être enregistré.'));
        this.enCours.set('');
      }
    });
  }
}
