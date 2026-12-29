import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { ProfilService } from '../core/services/profil.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { listeDansAdresse, paginer } from '../shared/pagination';
import { PaginationComponent } from '../shared/pagination.component';

type Statut = 'BROUILLON' | 'PUBLIEE' | 'ARCHIVEE';
const ONGLETS: { statut: Statut; libelle: string }[] = [
  { statut: 'BROUILLON', libelle: 'Brouillon' },
  { statut: 'PUBLIEE', libelle: 'Publiée' },
  { statut: 'ARCHIVEE', libelle: 'Archivée' }
];

/** Administrateur d'organisation : ses procédures par statut. Manager : celles qu'il configure. */
@Component({
  selector: 'app-procedures-admin',
  imports: [RouterLink, PaginationComponent],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Procédures</h1>
          <p>{{ profil.adminOrganisation() ? 'Créez les procédures de votre organisation et confiez-les à un manager.' : 'Configurez les opérations, affectez les agents et publiez.' }}</p>
        </div>
        @if (profil.adminOrganisation()) { <a class="btn btn-primary" routerLink="/admin/procedures/nouvelle">Nouvelle procédure</a> }
      </div>

      @if (erreurAction()) { <div class="alert alert-error section" role="alert">{{ erreurAction() }}</div> }

      <div class="tabs" role="group" aria-label="Filtrer par statut" style="margin-bottom:12px">
        @for (o of onglets; track o.statut) {
          <button type="button" [attr.aria-pressed]="onglet() === o.statut" (click)="liste.aller(1, { statut: o.statut })">{{ o.libelle }} ({{ compter(o.statut) }})</button>
        }
      </div>

      <div class="card">
        @if (erreur()) {
          <div class="empty"><h3>Liste indisponible</h3><p>{{ erreur() }}</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Procédure</th><th>Organisation</th><th>Manager</th><th class="right">Actions</th></tr></thead>
              <tbody>
                @for (p of page().lignes; track p.id) {
                  <tr>
                    <td>
                      <strong>{{ p.libelle }}</strong><div class="faint mono">{{ p.code }}</div>
                      @if (!p.active) { <span class="badge badge-warning">Retirée du catalogue</span> }
                    </td>
                    <td>{{ p.organisationNom ?? 'Aucune' }}</td>
                    <td>
                      @if (p.responsableNom) { {{ p.responsableNom }} }
                      @else { <span class="badge badge-warning">À nommer</span> }
                    </td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        @if (p.administrable) {
                          <a class="btn btn-secondary btn-sm" [routerLink]="['/admin/procedures', p.code, 'modifier']">Modifier</a>
                          @if (!p.active) { <button class="btn btn-secondary btn-sm" type="button" (click)="remettre(p)">Remettre au catalogue</button> }
                        }
                        <a class="btn btn-sm" [class]="p.configurable ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm'"
                           [routerLink]="['/admin/procedures', p.code, 'versions']">{{ p.configurable ? 'Configurer' : 'Versions' }}</a>
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr><td colspan="4"><div class="empty">Aucune procédure dans cet onglet.</div></td></tr>
                }
              </tbody>
            </table>
          </div>
          <app-pagination [position]="page()" nom="procédures" (aller)="liste.aller($event)" />
        }
      </div>
    </div>
  `
})
export class ProceduresAdminComponent implements OnInit {
  private admin = inject(AdminProcedureService);
  profil = inject(ProfilService);
  onglets = ONGLETS;
  liste = listeDansAdresse();
  procedures = signal<ProcedureDto[]>([]);
  /** L'onglet de l'adresse, sinon le premier qui contient quelque chose. */
  onglet = computed<Statut>(() => ONGLETS.find(o => o.statut === this.liste.lire('statut'))?.statut
    ?? ONGLETS.find(o => this.compter(o.statut) > 0)?.statut ?? 'BROUILLON');
  page = computed(() => paginer(this.procedures().filter(p => p.statut === this.onglet()), this.liste.page()));
  erreur = signal('');
  erreurAction = signal('');

  ngOnInit(): void {
    this.admin.lister().subscribe({
      next: data => this.procedures.set(data ?? []),
      error: e => this.erreur.set(messageErreur(e, 'La liste n\'a pas pu être chargée.'))
    });
  }

  compter(statut: Statut): number {
    return this.procedures().filter(p => p.statut === statut).length;
  }

  remettre(p: ProcedureDto): void {
    this.erreurAction.set('');
    this.admin.activer(p.code).subscribe({
      next: maj => this.procedures.update(l => l.map(x => x.code === maj.code ? maj : x)),
      error: e => this.erreurAction.set(messageErreur(e, 'Le changement n\'a pas pu être enregistré.'))
    });
  }
}
