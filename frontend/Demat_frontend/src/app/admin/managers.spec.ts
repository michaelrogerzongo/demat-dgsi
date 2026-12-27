import { estManagerSur } from './managers';
import { OrganisationVue } from '../core/models/organisation.model';
import { UtilisateurVue } from '../core/models/utilisateur.model';

const orgs = [{ id: 'dgsi', parentId: null }, { id: 'service', parentId: 'dgsi' }, { id: 'dgep', parentId: null }] as OrganisationVue[];
const personne = (profilCode: string, organisationId: string, active = true) =>
  ({ affectations: [{ profilCode, organisationId, active }] }) as unknown as UtilisateurVue;

describe('estManagerSur', () => {
  it('couvre son organisation et ses services, pas les autres', () => {
    const u = personne('RESPONSABLE_PROCEDURE', 'dgsi');
    expect(['dgsi', 'service', 'dgep'].map(o => estManagerSur(u, o, orgs))).toEqual([true, true, false]);
  });

  it('écarte les agents simples et les rôles retirés', () => {
    expect(estManagerSur(personne('INTERVENANT', 'dgsi'), 'dgsi', orgs)).toBe(false);
    expect(estManagerSur(personne('RESPONSABLE_PROCEDURE', 'dgsi', false), 'dgsi', orgs)).toBe(false);
  });
});
