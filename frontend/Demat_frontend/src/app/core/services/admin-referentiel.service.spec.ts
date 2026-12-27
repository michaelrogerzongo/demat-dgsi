import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminReferentielService } from './admin-referentiel.service';
import { environment } from '../../../environments/environment';

describe('AdminReferentielService', () => {
  let service: AdminReferentielService;
  let http: HttpTestingController;
  const api = environment.apiUrl;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AdminReferentielService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  // ---- types d'opérations

  it('liste les types d\'opérations', () => {
    service.listerTypesOperations().subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-operations`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('crée un type d\'opération', () => {
    service.creerTypeOperation({ code: 'CREATION', nom: 'Création' }).subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-operations`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ code: 'CREATION', nom: 'Création' });
    req.flush({});
  });

  it('modifie un type d\'opération', () => {
    service.modifierTypeOperation('SAISIE', { nom: 'Saisie actualisée', active: false }).subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-operations/SAISIE`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ nom: 'Saisie actualisée', active: false });
    req.flush({});
  });

  // ---- types de documents

  it('liste les types de documents', () => {
    service.listerTypesDocuments().subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-documents`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('crée un type de document', () => {
    service.creerTypeDocument({
      nom: 'Acte de naissance', formats: ['pdf', 'jpg'], tailleMaxMo: 5
    }).subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-documents`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      nom: 'Acte de naissance', formats: ['pdf', 'jpg'], tailleMaxMo: 5
    });
    req.flush({});
  });

  it('supprime un type de document', () => {
    service.supprimerTypeDocument('abc-123').subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/types-documents/abc-123`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  // ---- règles d'escalade

  it('liste les règles d\'escalade', () => {
    service.listerReglesEscalade().subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/regles-escalade`);
    expect(req.request.method).toBe('GET');
    req.flush([]);
  });

  it('crée une règle d\'escalade', () => {
    service.creerRegleEscalade({
      nom: 'Alerte 1 jour', delaiDeclenchementJours: 1,
      action: 'ALERTE', destinataire: 'RESPONSABLE_PROCEDURE'
    }).subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/regles-escalade`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.delaiDeclenchementJours).toBe(1);
    expect(req.request.body.action).toBe('ALERTE');
    req.flush({});
  });

  it('supprime une règle d\'escalade', () => {
    service.supprimerRegleEscalade('regle-1').subscribe();
    const req = http.expectOne(`${api}/admin/referentiels/regles-escalade/regle-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });
});
