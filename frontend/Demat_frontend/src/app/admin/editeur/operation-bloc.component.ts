import { Component, computed, input, output } from '@angular/core';
import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList } from '@angular/cdk/drag-drop';
import {
  ChampContenu,
  DragDonnees,
  DropChampEvent,
  OperationContenu,
  Selection
} from '../../core/models/editeur.model';
import { UtilisateurVue } from '../../core/models/utilisateur.model';
import { lireOptions } from './editeur-logique';

@Component({
  selector: 'app-operation-bloc',
  imports: [CdkDrag, CdkDragHandle, CdkDropList],
  host: { role: 'rowgroup' },
  template: `
    <div class="ligne" role="row" cdkDragHandle [class.active]="estSelectionnee()" (click)="basculer.emit(operation())">
      <span class="mono ordre" role="cell">{{ operation().ordre }}</span>
      <span class="titre" role="cell">
        <button type="button" class="ouvrir" [attr.aria-expanded]="ouverte()"
                (click)="$event.stopPropagation(); basculer.emit(operation())">
          <span class="fleche" aria-hidden="true" [class.tournee]="ouverte()">›</span>{{ operation().libelle }}
        </button>
        @if (!operation().active) { <span class="badge badge-neutral">Inactive</span> }
      </span>
      <span class="large" role="cell">{{ libelleTypeOperation() }}</span>
      <span class="mono" role="cell">{{ operation().champs.length }}</span>
      <span class="mono large" role="cell" [class.manque]="operation().intervenants.length === 0 && operation().typeOperation !== 'SAISIE'" [title]="titleIntervenants()">{{ operation().intervenants.length }}</span>
      <span class="large" role="cell">{{ operation().delaiJours === null ? '—' : operation().delaiJours + ' j' }}</span>
      <span class="droite" role="cell">
        <button type="button" class="btn btn-secondary btn-sm"
                (click)="$event.stopPropagation(); selectionnerOperation.emit(operation())">
          {{ lectureSeule() ? 'Détails' : 'Modifier' }}
        </button>
      </span>
    </div>

    @if (ouverte()) {
      <div class="detail">
        <section class="agents" [attr.aria-label]="'Agents intervenants de ' + operation().libelle">
          <h3>Agents intervenants</h3>
          <p class="faint">{{ operation().typeOperation === 'SAISIE' ? 'Cette opération est remplie par le citoyen : un agent n\\'est pas nécessaire.' : 'Seuls ces agents peuvent traiter les dossiers à cette étape. Le changement vaut aussi pour les dossiers en cours.' }}</p>
          @if (operation().intervenants.length > 0) {
            <ul class="agents-liste">
              @for (i of operation().intervenants; track i.id) {
                <li>{{ i.utilisateurNom }}
                  @if (peutAjouter()) {
                    <button type="button" class="retirer" [attr.aria-label]="'Retirer ' + i.utilisateurNom" title="Retirer" (click)="retirerAgent(i.utilisateurId)">×</button>
                  }
                </li>
              }
            </ul>
          } @else if (operation().typeOperation !== 'SAISIE') {
            <p class="manque">Aucun agent : personne ne pourra traiter les dossiers à cette étape.</p>
          }
          @if (peutAjouter()) {
            @if (disponibles().length > 0) {
              <div class="associer">
                <select #choix class="input" [attr.aria-label]="'Agent à associer à ' + operation().libelle">
                  <option value="">Choisir un agent…</option>
                  @for (u of disponibles(); track u.id) {
                    <option [value]="u.id">{{ u.nom }}{{ u.email ? ' (' + u.email + ')' : '' }}</option>
                  }
                </select>
                <button type="button" class="btn btn-primary btn-sm" (click)="associerAgent(choix.value); choix.value = ''">Associer</button>
              </div>
            } @else {
              <p class="faint">Aucun autre agent dans votre organisation. Le super administrateur peut en ajouter un.</p>
            }
          }
        </section>
        <div class="detail-tete">
          <h3>Champs de « {{ operation().libelle }} »</h3>
          @if (peutAjouter()) {
            <button type="button" class="btn btn-primary btn-sm" (click)="ajouterChamp.emit(operation())">+ Ajouter un champ</button>
          }
        </div>
        <div class="champs" role="table" [attr.aria-label]="'Champs de ' + operation().libelle">
          <div class="champ entete" role="row">
            <span role="columnheader">Champ</span><span role="columnheader">Type</span><span role="columnheader">Obligatoire</span><span></span>
          </div>
          <div cdkDropList class="champs-liste" role="rowgroup" [cdkDropListData]="operation().id"
               [cdkDropListEnterPredicate]="peutEntrer" (cdkDropListDropped)="surDepot($event)">
            @for (c of operation().champs; track c.id) {
              <div class="champ" role="row" cdkDrag
                   [cdkDragData]="donneesChamp(c)" [cdkDragDisabled]="lectureSeule()"
                   [class.active]="estChampSelectionne(c)" (click)="selectionnerChamp.emit(c)">
                <span class="champ-libelle" role="cell">
                  <strong>{{ c.libelle }}</strong>
                  @if (valeurs(c); as v) { <span class="champ-valeurs faint" [title]="v">{{ v }}</span> }
                </span>
                <span role="cell">{{ libelleTypeChamp(c.typeChamp) }}</span>
                <span role="cell">{{ c.estObligatoire ? 'Oui' : 'Non' }}</span>
                <span class="droite" role="cell">
                  <button type="button" class="btn btn-secondary btn-sm"
                          [attr.aria-label]="(lectureSeule() ? 'Voir ' : 'Modifier ') + c.libelle"
                          (click)="$event.stopPropagation(); selectionnerChamp.emit(c)">{{ lectureSeule() ? 'Voir' : 'Modifier' }}</button>
                </span>
              </div>
            } @empty {
              <div class="vide faint">Aucun champ dans cette opération.</div>
            }
          </div>
        </div>
      </div>
    }
  `,
  styles: [`
    :host { display: block; background: var(--surface); border-bottom: 1px solid var(--line); }
    :host:last-child { border-bottom: 0; }
    .ligne { display: grid; grid-template-columns: var(--colonnes-operations); gap: 12px; align-items: center; padding: 12px 18px; cursor: pointer; font-size: .92rem; }
    .ligne:hover { background: var(--sunken); }
    .ligne.active, .champ.active { background: var(--primary-soft); }
    .ordre { color: var(--primary); font-weight: 650; }
    .titre { display: flex; align-items: center; gap: 8px; min-width: 0; }
    .ouvrir { display: flex; align-items: center; gap: 8px; min-width: 0; padding: 0; border: 0; background: none; color: var(--ink); font: inherit; font-weight: 600; text-align: left; cursor: pointer; }
    .fleche { color: var(--primary); font-size: 1.25rem; line-height: 1; transition: transform .15s; }
    .tournee { transform: rotate(90deg); }
    .droite { text-align: right; }
    .detail { background: var(--sunken); border-top: 1px solid var(--line); padding: 14px 18px 18px; }
    .agents { margin-bottom: 18px; }
    .agents h3 { margin: 0 0 2px; font-size: .95rem; }
    .agents p { margin: 0 0 10px; }
    .manque { color: var(--danger); font-size: .88rem; font-weight: 550; }
    .agents-liste { display: flex; flex-wrap: wrap; gap: 8px; list-style: none; margin: 0 0 10px; padding: 0; }
    .agents-liste li { display: flex; align-items: center; gap: 6px; padding: 5px 6px 5px 12px; background: var(--primary-soft); border-radius: 999px; font-size: .88rem; font-weight: 550; }
    .retirer { width: 24px; height: 24px; border: 0; border-radius: 50%; background: none; color: var(--ink); font-size: 1.1rem; line-height: 1; cursor: pointer; }
    .retirer:hover { background: var(--surface); color: var(--danger); }
    .associer { display: flex; gap: 8px; align-items: center; max-width: 520px; }
    .associer .input { flex: 1; min-width: 0; }
    .detail-tete { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-bottom: 10px; }
    .detail-tete h3 { margin: 0; font-size: .95rem; }
    .champs { background: var(--surface); border: 1px solid var(--line); border-radius: var(--r-sm); overflow: hidden; }
    .champ { display: grid; grid-template-columns: minmax(0, 1fr) minmax(90px, 150px) 84px 82px; gap: 12px; align-items: center; padding: 10px 14px; border-bottom: 1px solid var(--line); background: var(--surface); font-size: .88rem; cursor: pointer; }
    .champ:last-child { border-bottom: 0; }
    .champ:not(.entete):not(.active):hover { background: var(--sunken); }
    .entete { color: var(--muted); font-size: .87rem; font-weight: 600; cursor: default; padding-block: 8px; border-bottom: 1px solid var(--line) !important; }
    .champs-liste { min-height: 40px; }
    .champ-libelle { min-width: 0; }
    .champ-valeurs { display: block; font-size: .87rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .vide { padding: 16px; text-align: center; }
    @container operations (max-width: 620px) {
      .large { display: none; }
      .champ { grid-template-columns: minmax(0, 1fr) 92px 82px; }
      .champ > :nth-child(3) { display: none; }
    }
  `]
})
export class OperationBlocComponent {
  operation = input.required<OperationContenu>();
  selection = input<Selection | null>(null);
  libellesTypes = input<Record<string, string>>({});
  lectureSeule = input(false);
  /** Les champs de l'opération sont affichés sous sa ligne. */
  ouverte = input(false);
  /** Vrai aussi sur une version figée : l'éditeur ouvre alors la version suivante. */
  peutAjouter = input(false);

  /** Agents que le manager peut associer. */
  agents = input<UtilisateurVue[]>([]);
  readonly disponibles = computed(() => {
    const pris = new Set(this.operation().intervenants.map(i => i.utilisateurId));
    return this.agents().filter(u => u.actif && !pris.has(u.id)
      && !u.affectations.some(a => a.active && a.profilCode === 'ADMIN_ORGANISATION'));
  });

  basculer = output<OperationContenu>();
  changerAgents = output<string[]>();

  selectionnerOperation = output<OperationContenu>();
  selectionnerChamp = output<ChampContenu>();
  deposerChamp = output<DropChampEvent>();
  ajouterChamp = output<OperationContenu>();

  readonly peutEntrer = (drag: CdkDrag): boolean => {
    const d = drag.data as DragDonnees | undefined;
    return d?.kind === 'champ';
  };

  estSelectionnee(): boolean {
    const s = this.selection();
    return s?.kind === 'operation' && s.id === this.operation().id;
  }

  estChampSelectionne(c: ChampContenu): boolean {
    const s = this.selection();
    return s?.kind === 'champ' && s.id === c.id;
  }

  /** Valeurs proposées d'une liste ou de cases à cocher. */
  valeurs(c: ChampContenu): string {
    return lireOptions(c.optionsJson).join(' · ');
  }

  libelleTypeOperation(): string {
    const code = this.operation().typeOperation;
    return this.libellesTypes()[code] ?? code;
  }

  libelleTypeChamp(code: string): string {
    return this.libellesTypes()[code] ?? code;
  }

  private agentIds(): string[] {
    return this.operation().intervenants.map(i => i.utilisateurId).filter((x): x is string => !!x);
  }

  associerAgent(id: string): void {
    if (id) { this.changerAgents.emit([...this.agentIds(), id]); }
  }

  retirerAgent(id: string | null): void {
    this.changerAgents.emit(this.agentIds().filter(x => x !== id));
  }

  titleIntervenants(): string {
    const noms = this.operation().intervenants.map(i => i.utilisateurNom).filter(x => !!x);
    return noms.length ? "Agents affectés : " + noms.join(', ') : '';
  }

  donneesChamp(c: ChampContenu): DragDonnees {
    return { kind: 'champ', id: c.id, operationId: this.operation().id };
  }

  surDepot(e: CdkDragDrop<string>): void {
    const d = e.item.data as DragDonnees | undefined;
    if (!d) {
      return;
    }
    this.deposerChamp.emit({
      donnees: d,
      operationCibleId: this.operation().id,
      precedentIndex: e.previousIndex,
      courantIndex: e.currentIndex
    });
  }
}
