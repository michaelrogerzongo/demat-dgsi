import { Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DatePipe } from '@angular/common';
import { CatalogueService } from '../core/services/catalogue.service';
import { ChampDto, OperationDto, ProcedureDto, ProcedureVersionDto } from '../core/models/catalogue.model';

const TYPE_OPERATION: Record<string, string> = {
  SAISIE: 'Saisie', VALIDATION: 'Validation', INSTRUCTION: 'Instruction', DECISION: 'Décision',
  DELIVRANCE: 'Délivrance', CLOTURE: 'Clôture', NOTIFICATION: 'Notification', EXTERNE: 'Étape externe'
};

const TYPE_CHAMP_LABEL: Record<string, string> = {
  TEXTE: 'Texte', NOMBRE: 'Nombre', DATE: 'Date', BOOLEAN: 'Oui / Non',
  LISTE: 'Liste déroulante', CASES: 'Cases à cocher', FICHIER: 'Fichier', MONTANT: 'Montant', EMAIL: 'E-mail', TELEPHONE: 'Téléphone'
};

@Component({
  selector: 'app-procedure-detail',
  imports: [RouterLink, DatePipe],
  template: `
    <div class="page">
      <a class="back" [routerLink]="estPublic ? '/' : '/catalogue'">← Démarches</a>

      @if (erreur()) {
        <div class="alert alert-error">Cette démarche est introuvable ou le serveur ne répond pas.</div>
      } @else if (procedure(); as p) {
        <div class="page-head">
          <div>
            <h1>{{ p.libelle }}</h1>
            <p>{{ p.description }}</p>
          </div>
          <a class="btn btn-primary" routerLink="/dossiers/nouveau" [queryParams]="{ procedure: p.code }">{{ estPublic ? 'Faire la demande' : 'Commencer cette démarche' }}</a>
        </div>

        <div class="split">
        <div>
        @if (champsSaisie().length > 0) {
          <div class="card" style="margin-bottom:24px">
            <div class="card-head"><h2>Ce que vous devez fournir</h2></div>
            <div class="card-pad">
              <p class="muted" style="margin-top:0">Préparez ces informations avant de commencer :</p>
              <table class="table">
                <thead><tr><th>Information</th><th>Type</th><th>Obligatoire</th></tr></thead>
                <tbody>
                  @for (c of champsSaisie(); track c.id) {
                    <tr>
                      <td>
                        <strong>{{ c.libelle }}</strong>
                        @if (c.description) { <div class="muted" style="font-size: .87rem">{{ c.description }}</div> }
                      </td>
                      <td>{{ typeChampLabel(c.typeChamp) }}</td>
                      <td>
                        @if (c.estObligatoire) {
                          <span class="badge badge-warning">Oui</span>
                        } @else {
                          <span class="badge badge-neutral">Non</span>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }

        @if (piecesAJoindre().length > 0) {
          <div class="card" style="margin-bottom:24px">
            <div class="card-head"><h2>Pièces à joindre</h2></div>
            <div class="card-pad">
              <p class="muted" style="margin-top:0">Scannez ou photographiez ces documents avant de commencer :</p>
              <ul style="list-style:none;padding:0;margin:0">
                @for (c of piecesAJoindre(); track c.id) {
                  <li style="padding:8px 0;border-bottom:1px solid var(--line)">
                    <strong>{{ c.libelle }}</strong>
                    @if (c.estObligatoire) { <span class="badge badge-warning" style="margin-left:8px">Obligatoire</span> }
                    @if (c.aideContextuelle) { <div class="muted" style="font-size: .87rem">{{ c.aideContextuelle }}</div> }
                  </li>
                }
              </ul>
            </div>
          </div>
        }

        <div class="card">
          <div class="card-head"><h2>Étapes du traitement</h2></div>
          @if (operations().length === 0) {
            <div class="empty">Les étapes de cette démarche ne sont pas encore décrites.</div>
          } @else {
            <ol class="list" style="list-style:none;margin:0;padding:0">
              @for (o of operations(); track o.id; let i = $index) {
                <li class="list-row" style="justify-content:flex-start;align-items:flex-start;gap:16px">
                  <span class="mono" style="color:var(--primary);font-weight:650;min-width:22px">{{ i + 1 }}</span>
                  <div>
                    <strong>{{ o.libelle }}</strong>
                    <div class="muted" style="font-size:.88rem">
                      {{ typeLabel(o.typeOperation) }}{{ o.estObligatoire ? '' : ' · facultative' }}
                    </div>
                    @if (o.description) { <div class="muted" style="font-size:.88rem;margin-top:2px">{{ o.description }}</div> }
                  </div>
                </li>
              }
            </ol>
          }
        </div>
        </div>
        <aside>
        <div class="card card-pad" style="">
          <dl class="facts">
            <div><dt>Code</dt><dd class="mono">{{ p.code }}</dd></div>
            <div><dt>Version en vigueur</dt><dd>{{ versionActive() ? 'Version ' + versionActive()!.versionNumero : '—' }}</dd></div>
            <div><dt>En vigueur depuis</dt><dd>{{ versionActive()?.dateDebutValidite ? (versionActive()!.dateDebutValidite | date:'dd/MM/yyyy') : '—' }}</dd></div>
            <div><dt>Nombre d'étapes</dt><dd>{{ operations().length }}</dd></div>
          </dl>
        </div>

        </aside>
        </div>
      } @else {
        <div class="empty">Chargement…</div>
      }
    </div>
  `
})
export class ProcedureDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private catalogue = inject(CatalogueService);

  /** Ouverte depuis l'accueil, sans connexion. */
  estPublic = this.route.snapshot.data['public'] === true;

  procedure = signal<ProcedureDto | null>(null);
  versions = signal<ProcedureVersionDto[]>([]);
  operations = signal<OperationDto[]>([]);
  tousChamps = signal<ChampDto[]>([]);
  erreur = signal(false);

  ngOnInit(): void {
    this.route.paramMap.subscribe(params => {
      const code = params.get('code');
      if (code) this.charger(code);
    });
  }

  versionActive(): ProcedureVersionDto | null {
    const actives = this.versions().filter(v => v.active);
    return actives.length ? actives[actives.length - 1] : null;
  }

  operationSaisie(): OperationDto | null {
    return this.operations().find(o => o.typeOperation === 'SAISIE') ?? null;
  }

  champsSaisie(): ChampDto[] {
    const op = this.operationSaisie();
    if (!op) return [];
    return this.tousChamps()
      .filter(c => c.operationId === op.id && c.typeChamp !== 'FICHIER' && c.active)
      .sort((a, b) => a.ordre - b.ordre);
  }

  piecesAJoindre(): ChampDto[] {
    const op = this.operationSaisie();
    if (!op) return [];
    return this.tousChamps()
      .filter(c => c.operationId === op.id && c.typeChamp === 'FICHIER' && c.active)
      .sort((a, b) => a.ordre - b.ordre);
  }

  typeLabel(t: string): string {
    return TYPE_OPERATION[t] ?? t;
  }

  typeChampLabel(t: string): string {
    return TYPE_CHAMP_LABEL[t] ?? t;
  }

  private charger(code: string): void {
    this.erreur.set(false);
    this.catalogue.getProcedure(code).subscribe({
      next: p => this.procedure.set(p),
      error: () => this.erreur.set(true)
    });
    this.catalogue.getVersions(code).subscribe({
      next: versions => {
        this.versions.set(versions ?? []);
        const v = this.versionActive();
        if (v) {
          this.catalogue.getOperations(code, v.versionNumero).subscribe({
            next: ops => this.operations.set((ops ?? []).filter(o => o.active)),
            error: () => this.operations.set([])
          });
          this.catalogue.getChamps(code, v.versionNumero).subscribe({
            next: champs => this.tousChamps.set(champs ?? []),
            error: () => this.tousChamps.set([])
          });
        }
      },
      error: () => this.versions.set([])
    });
  }
}
