import { OrganisationVue } from '../core/models/organisation.model';
import { UtilisateurVue } from '../core/models/utilisateur.model';

/** Vrai s'il a le rôle de manager dans cette organisation ou dans l'une de celles dont elle dépend. */
export function estManagerSur(u: UtilisateurVue | null, organisationId: string, organisations: readonly OrganisationVue[]): boolean {
  const manage = new Set((u?.affectations ?? [])
    .filter(a => a.active && a.profilCode === 'RESPONSABLE_PROCEDURE').map(a => a.organisationId));
  const vues = new Set<string>();
  let id: string | null = organisationId;
  while (id && !vues.has(id)) {
    if (manage.has(id)) { return true; }
    vues.add(id);
    id = organisations.find(o => o.id === id)?.parentId ?? null;
  }
  return false;
}
