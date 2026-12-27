import { rechercher } from './recherche';
import { ProcedureDto } from '../core/models/catalogue.model';

const p = (libelle: string, organisationNom: string | null = null, active = true) =>
  ({ libelle, description: null, organisationNom, active }) as ProcedureDto;
const liste = [p('Certificat de résidence', 'DGSI'), p('Demande de stage', 'DGEP'), p('Ancienne', null, false)];
const noms = (q: string) => rechercher(liste, q).map(x => x.libelle);

describe('rechercher', () => {
  it('montre toutes les démarches actives sans saisie', () => {
    expect(noms('  ')).toEqual(['Certificat de résidence', 'Demande de stage']);
  });

  it('ignore les accents, les majuscules et l\'ordre des mots', () => {
    expect(noms('RESIDENCE certificat')).toEqual(['Certificat de résidence']);
    expect(noms('dgep')).toEqual(['Demande de stage']);
    expect(noms('passeport')).toEqual([]);
  });
});
