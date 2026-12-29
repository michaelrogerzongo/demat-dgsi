import { ChampValeurDto, HistoriqueOperationDto } from '../core/models/dossier.model';
import { lisible } from '../shared/disposition';

export interface GroupeValeurs { id: string; titre: string; valeurs: ChampValeurDto[] }

/** Range les réponses par opération, dans l'ordre du circuit, puis dans l'ordre choisi par le manager. */
export function grouperValeurs(valeurs: readonly ChampValeurDto[], historique: readonly HistoriqueOperationDto[]): GroupeValeurs[] {
  const rang = (id: string) => {
    const i = historique.findIndex(h => h.operationId === id);
    return i < 0 ? Infinity : historique[i].operationOrdre ?? i;
  };
  const groupes = new Map<string, ChampValeurDto[]>();
  for (const v of valeurs) groupes.set(v.operationId, [...(groupes.get(v.operationId) ?? []), v]);
  return [...groupes]
    .map(([id, liste]) => {
      const op = historique.find(h => h.operationId === id);
      return {
        id,
        titre: lisible(op?.operationLibelle ?? op?.operationCode ?? 'Autres informations'),
        valeurs: liste.sort((a, b) => (a.champOrdre ?? Infinity) - (b.champOrdre ?? Infinity) || 0)
      };
    })
    .sort((a, b) => { const x = rang(a.id), y = rang(b.id); return x === y ? 0 : x - y; });
}
