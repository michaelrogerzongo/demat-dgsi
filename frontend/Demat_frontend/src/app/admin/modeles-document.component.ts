import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { switchMap } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminModeleDocumentService, ModeleDocument, telecharger } from '../core/services/admin-modele-document.service';
import { ProcedureDto } from '../core/models/catalogue.model';
import { AdminProcedureService, messageErreur } from '../core/services/admin-procedure.service';
import { ProfilService } from '../core/services/profil.service';

/** La liste des modèles Word, à choisir ensuite dans chaque procédure. */
@Component({
  selector: 'app-modeles-document',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
    <div class="page">
      <div class="page-head">
        <div>
          <h1>Modèles de documents</h1>
          <p>Chargez vos modèles Word ici, puis choisissez celui de chaque procédure dans « Procédures », à la rubrique « Document délivré ».</p>
        </div>
        <a class="btn btn-primary" routerLink="/admin/atelier-modeles">Atelier des modèles</a>
      </div>

      @if (message()) { <div class="alert alert-info" role="status" style="margin-bottom:18px">{{ message() }}</div> }
      @if (erreur()) { <div class="alert alert-error" role="alert" style="margin-bottom:18px">{{ erreur() }}</div> }

      @if (organisations().length) {
        <section class="card card-pad stack" style="margin-bottom:22px">
          <h2>Ajouter un modèle</h2>
          <div class="field">
            <label for="m-nom">Nom du modèle</label>
            <input id="m-nom" class="input" maxlength="255" [(ngModel)]="nom" placeholder="Exemple : Certificat de résidence" />
          </div>
          @if (organisations().length > 1) {
            <div class="field">
              <label for="m-org">Organisation</label>
              <select id="m-org" class="input" [(ngModel)]="organisationId">
                @for (o of organisations(); track o.id) { <option [ngValue]="o.id">{{ o.nom }}</option> }
              </select>
            </div>
          }
          <div class="field">
            <label for="m-fichier">Fichier Word (.docx, 5 Mo au maximum)</label>
            <input id="m-fichier" class="input" type="file" accept=".docx" (change)="choisir($event)" />
            <div class="hint">Écrivez dans Word les codes à remplir, par exemple {{ '{demandeur}, {dossier}, {date}' }}. La liste complète est dans chaque procédure, à la rubrique « Document délivré ».</div>
          </div>
          <div class="field">
            <label for="m-procedure">Utiliser pour la procédure</label>
            <select id="m-procedure" class="input" [(ngModel)]="procedure">
              <option value="">Aucune pour l'instant</option>
              @for (p of procedures(); track p.id) { <option [value]="p.code">{{ p.libelle }}</option> }
            </select>
            <div class="hint">Sans procédure, le modèle est gardé dans la liste mais aucun acte ne l'utilise.</div>
          </div>
          <div><button class="btn btn-primary" type="button" [disabled]="envoi() || !fichier()" (click)="ajouter()">{{ envoi() ? 'Vérification du modèle…' : 'Ajouter le modèle' }}</button></div>
        </section>
      }

      <div class="card">
        @if (chargement()) {
          <div class="empty">Chargement…</div>
        } @else if (!modeles().length) {
          <div class="empty"><h3>Aucun modèle</h3><p>Sans modèle Word, les documents utilisent un texte simple.</p></div>
        } @else {
          <div class="table-wrap">
            <table class="table">
              <thead><tr><th>Modèle</th><th>Organisation</th><th>Procédures</th><th>Ajouté le</th><th class="right">Actions</th></tr></thead>
              <tbody>
                @for (m of modeles(); track m.id) {
                  <tr>
                    <td><strong>{{ m.nom }}</strong>@if (m.verrouille) { <span class="badge badge-warning" style="margin-left:6px">Verrouillé</span> }<div class="faint">{{ m.fichierNom }}</div></td>
                    <td>{{ m.organisationNom }}</td>
                    <td>@if (m.nombreProcedures) { <span class="mono">{{ m.nombreProcedures }}</span> } @else { <span class="badge badge-warning">Non utilisé</span> }</td>
                    <td>{{ m.dateCreation | date:'dd/MM/yyyy' }}</td>
                    <td class="right">
                      <div class="row-wrap" style="justify-content:flex-end">
                        <a class="btn btn-primary btn-sm" routerLink="/admin/atelier-modeles" [queryParams]="{ modele: m.id }">Ouvrir dans l'atelier</a>
                        <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === m.id" (click)="apercu(m)">Aperçu PDF</button>
                        <button class="btn btn-secondary btn-sm" type="button" [disabled]="enCours() === m.id" (click)="word(m)">Word</button>
                        @if (aSupprimer() === m.id) {
                          <button class="btn btn-danger btn-sm" type="button" [disabled]="enCours() === m.id" (click)="supprimer(m)">Confirmer</button>
                          <button class="btn btn-secondary btn-sm" type="button" (click)="aSupprimer.set(null)">Garder</button>
                        } @else {
                          <button class="btn btn-danger btn-sm" type="button" (click)="aSupprimer.set(m.id)">Supprimer</button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>
    </div>
  `
})
export class ModelesDocumentComponent implements OnInit {
  private service = inject(AdminModeleDocumentService);
  private profil = inject(ProfilService);
  private adminProcedures = inject(AdminProcedureService);

  /** Mes organisations, comme administrateur ou manager. */
  organisations = computed(() => {
    const uniques = new Map(this.profil.affectations()
      .filter(a => ['ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE'].includes(a.profilCode))
      .map(a => [a.organisationId, a.organisationNom]));
    return [...uniques].map(([id, nom]) => ({ id, nom }));
  });
  organisationId = signal<string | null>(null);
  nom = signal('');
  fichier = signal<File | null>(null);
  procedures = signal<ProcedureDto[]>([]);
  procedure = signal('');
  private champ: HTMLInputElement | null = null;
  modeles = signal<ModeleDocument[]>([]);
  chargement = signal(true);
  envoi = signal(false);
  enCours = signal<string | null>(null);
  aSupprimer = signal<string | null>(null);
  message = signal('');
  erreur = signal('');

  ngOnInit(): void {
    this.organisationId.set(this.organisations()[0]?.id ?? null);
    this.charger();
    this.adminProcedures.lister().subscribe({
      next: l => this.procedures.set((l ?? []).filter(p => p.organisationId && (p.administrable || p.configurable))),
      error: () => {}
    });
  }

  private charger(): void {
    this.service.lister().subscribe({
      next: l => { this.modeles.set(l ?? []); this.chargement.set(false); },
      error: e => { this.chargement.set(false); this.erreur.set(messageErreur(e, 'Les modèles n\'ont pas pu être chargés.')); }
    });
  }

  choisir(event: Event): void {
    this.champ = event.target as HTMLInputElement;
    const f = this.champ.files?.[0] ?? null;
    this.erreur.set(f ? this.service.verifier(f) : '');
    this.fichier.set(this.erreur() ? null : f);
  }

  ajouter(): void {
    const f = this.fichier();
    const organisation = this.organisationId();
    if (!f || !organisation) return;
    this.envoi.set(true);
    this.erreur.set('');
    this.message.set('');
    this.service.ajouter(organisation, f, this.nom()).subscribe({
      next: m => {
        this.envoi.set(false);
        this.nom.set('');
        this.fichier.set(null);
        if (this.champ) this.champ.value = '';
        const p = this.procedures().find(x => x.code === this.procedure());
        this.procedure.set('');
        if (p) { this.utiliser(m, p); return; }
        this.message.set(`Modèle « ${m.nom} » ajouté. Il reste à le choisir dans une procédure.`);
        this.charger();
      },
      error: e => { this.envoi.set(false); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être ajouté.')); }
    });
  }

  /** Relie le nouveau modèle à la procédure, sans toucher au titre ni au texte. */
  private utiliser(m: ModeleDocument, p: ProcedureDto): void {
    this.envoi.set(true);
    this.adminProcedures.modeleActe(p.code).pipe(
      switchMap(a => this.adminProcedures.enregistrerModeleActe(p.code,
        { titre: a.titre ?? '', texte: a.texte ?? '', delivre: true, modeleId: m.id }))
    ).subscribe({
      next: () => { this.envoi.set(false); this.message.set(`Modèle « ${m.nom} » ajouté et utilisé par « ${p.libelle} ».`); this.charger(); },
      error: e => {
        this.envoi.set(false);
        this.erreur.set(`Modèle ajouté, mais pas utilisé par « ${p.libelle} » : ${messageErreur(e, 'le choix n\'a pas pu être enregistré.')}`);
        this.charger();
      }
    });
  }

  apercu(m: ModeleDocument): void {
    this.recuperer(m, this.service.apercu(m.id), `Apercu ${m.nom}.pdf`);
  }

  word(m: ModeleDocument): void {
    this.recuperer(m, this.service.fichier(m.id), m.fichierNom);
  }

  private recuperer(m: ModeleDocument, appel: ReturnType<AdminModeleDocumentService['fichier']>, nom: string): void {
    this.enCours.set(m.id);
    this.erreur.set('');
    appel.subscribe({
      next: b => { this.enCours.set(null); telecharger(b, nom); },
      error: () => { this.enCours.set(null); this.erreur.set('Le fichier n\'a pas pu être téléchargé.'); }
    });
  }

  supprimer(m: ModeleDocument): void {
    this.enCours.set(m.id);
    this.erreur.set('');
    this.message.set('');
    this.service.supprimer(m.id).subscribe({
      next: () => { this.enCours.set(null); this.aSupprimer.set(null); this.message.set(`Modèle « ${m.nom} » supprimé.`); this.charger(); },
      error: e => { this.enCours.set(null); this.aSupprimer.set(null); this.erreur.set(messageErreur(e, 'Le modèle n\'a pas pu être supprimé.')); }
    });
  }
}
