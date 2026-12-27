import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminEditeurService } from './admin-editeur.service';
import { environment } from '../../../environments/environment';

describe('AdminEditeurService', () => {
  let service: AdminEditeurService;
  let http: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AdminEditeurService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('récupère les types', () => {
    service.types().subscribe();
    const req = http.expectOne(`${api}/admin/editeur/types`);
    expect(req.request.method).toBe('GET');
    req.flush({ typesChamp: [], typesOperation: [] });
  });

  it('lit le contenu d une version', () => {
    service.contenu('CASIER_JUD', 1).subscribe();
    const req = http.expectOne(`${api}/admin/procedures/CASIER_JUD/versions/1/contenu`);
    expect(req.request.method).toBe('GET');
    req.flush({});
  });

  it('crée une opération', () => {
    service.creerOperation('CASIER_JUD', 1, {
      code: 'DEPOT', libelle: 'Dépôt', description: null,
      typeOperation: 'SAISIE', estObligatoire: true, delaiJours: null,
      regleEscaladeId: null
    }).subscribe();
    const req = http.expectOne(`${api}/admin/procedures/CASIER_JUD/versions/1/operations`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.code).toBe('DEPOT');
    req.flush({});
  });

  it('réordonne les opérations avec la liste complète des identifiants', () => {
    service.reordonnerOperations('CASIER_JUD', 1, ['a', 'b']).subscribe();
    const req = http.expectOne(`${api}/admin/procedures/CASIER_JUD/versions/1/operations/ordre`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ ids: ['a', 'b'] });
    req.flush([]);
  });

  it('déplace un champ', () => {
    service.deplacerChamp('CASIER_JUD', 1, 'c1', { operationCibleId: 'o2', position: 0 }).subscribe();
    const req = http.expectOne(`${api}/admin/procedures/CASIER_JUD/versions/1/champs/c1/deplacement`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ operationCibleId: 'o2', position: 0 });
    req.flush({});
  });

  it('supprime un champ', () => {
    service.supprimerChamp('CASIER_JUD', 1, 'c1').subscribe();
    const req = http.expectOne(`${api}/admin/procedures/CASIER_JUD/versions/1/champs/c1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
