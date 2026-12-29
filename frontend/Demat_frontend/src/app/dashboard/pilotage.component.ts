import { Component, computed, input } from '@angular/core';
import { Pilotage, anciennete } from '../core/models/tableau-de-bord.model';
import { BarresChargeComponent } from './barres-charge.component';
import { ChiffreComponent } from './chiffre.component';
import { GraphiqueEtatsComponent } from './graphique-etats.component';
import { GraphiqueJoursComponent } from './graphique-jours.component';

/** Suivi des dossiers pour l'administrateur d'organisation et le manager. */
@Component({
  selector: 'app-pilotage',
  imports: [BarresChargeComponent, ChiffreComponent, GraphiqueEtatsComponent, GraphiqueJoursComponent],
  template: `
    <div class="figures section">
      <app-chiffre class="card" icone="dossier" ton="bleu" [valeur]="p().total.enCours" libelle="Dossiers en cours" />
      <app-chiffre class="card" icone="retard" [ton]="p().total.enRetard ? 'orange' : 'gris'" [valeur]="p().total.enRetard" libelle="Dont en retard" />
      <app-chiffre class="card" icone="accepte" ton="vert" [valeur]="p().total.acceptes" libelle="Acceptés" />
      <app-chiffre class="card" icone="refuse" [ton]="p().total.refuses ? 'rouge' : 'gris'" [valeur]="p().total.refuses" libelle="Refusés" />
    </div>

    <div class="deux">
      <app-graphique-jours titre="Dossiers déposés" [jours]="p().depots" singulier="dossier déposé" pluriel="dossiers déposés" />
      <app-graphique-etats [dossiers]="p().total" />
    </div>

    @if (manager()) {
      <div class="deux">
        <div class="card section">
          <div class="card-head"><h2>Où les dossiers attendent</h2></div>
          @if (etapes().length) { <app-barres-charge [lignes]="etapes()" /> }
          @else { <div class="empty"><h3>Aucun dossier en attente</h3><p>Les étapes où des dossiers attendent une décision apparaîtront ici.</p></div> }
        </div>
        <div class="card section">
          <div class="card-head"><h2>Charge des agents</h2></div>
          @if (agents().length) { <app-barres-charge [lignes]="agents()" /> }
          @else { <div class="empty"><h3>Aucun agent associé</h3><p>Associez des agents aux opérations de vos procédures.</p></div> }
        </div>
      </div>
    }

    <div class="card section">
      <div class="card-head"><h2>Dossiers par procédure</h2></div>
      <div class="table-wrap"><table class="table">
        <thead><tr><th>Procédure</th><th>Répartition</th><th class="right">En cours</th><th class="right">En retard</th><th class="right">Acceptés</th><th class="right">Refusés</th></tr></thead>
        <tbody>
          @for (l of p().procedures; track l.code) {
            <tr>
              <td><strong>{{ l.libelle }}</strong><div class="faint">{{ l.code }}</div></td>
              <td class="repartition"><app-graphique-etats [dossiers]="l.dossiers" [mince]="true" /></td>
              <td class="right mono">{{ l.dossiers.enCours }}</td>
              <td class="right mono">{{ l.dossiers.enRetard }}</td>
              <td class="right mono">{{ l.dossiers.acceptes }}</td>
              <td class="right mono">{{ l.dossiers.refuses }}</td>
            </tr>
          }
        </tbody>
      </table></div>
    </div>
  `,
  styles: `.repartition { width: 26%; }`
})
export class PilotageComponent {
  p = input.required<Pilotage>();
  /** Les étapes et la charge des agents concernent seulement le manager. */
  manager = input(false);

  etapes = computed(() => this.p().etapes.map(e => ({
    libelle: e.operationLibelle,
    detail: `${e.procedureLibelle} · le plus ancien\u00a0: ${anciennete(e.joursPlusAncien).toLowerCase()}`,
    nombre: e.enAttente, enRetard: e.enRetard
  })));
  agents = computed(() => this.p().agents.map(a => ({ libelle: a.nom ?? '—', nombre: a.enCharge, enRetard: a.enRetard })));
}
