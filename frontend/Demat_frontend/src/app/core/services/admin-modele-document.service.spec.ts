import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminModeleDocumentService } from './admin-modele-document.service';
import { environment } from '../../../environments/environment';

describe('AdminModeleDocumentService (atelier)', () => {
  let service: AdminModeleDocumentService;
  let http: HttpTestingController;
  const api = `${environment.apiUrl}/admin/modeles-document`;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AdminModeleDocumentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('ouvre une session d édition dans le mode demandé', () => {
    service.edition('m1', 'lecture').subscribe();
    const req = http.expectOne(r => r.url === `${api}/m1/edition`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('mode')).toBe('lecture');
    req.flush({});
  });

  it('demande les variables et l analyse avec ou sans procédure', () => {
    service.variables('m1', 'CERT').subscribe();
    expect(http.expectOne(r => r.url === `${api}/m1/variables`).request.params.get('procedure')).toBe('CERT');
    service.analyse('m1').subscribe();
    expect(http.expectOne(r => r.url === `${api}/m1/analyse`).request.params.has('procedure')).toBe(false);
    http.match(() => true).forEach(r => r.flush([]));
  });

  it('crée un modèle vide, une copie ou un import, sans envoyer ce qui ne sert pas', () => {
    const fichier = new File(['x'], 'modele.docx');
    service.creer({ organisationId: 'o1', nom: 'Attestation', source: 'VIDE', modeleSourceId: 'm9', fichier }).subscribe();
    let corps = http.expectOne(`${api}/creer`).request.body as FormData;
    expect(corps.get('source')).toBe('VIDE');
    expect(corps.get('nom')).toBe('Attestation');
    expect(corps.has('modeleSourceId')).toBe(false);
    expect(corps.has('file')).toBe(false);

    service.creer({ organisationId: 'o1', nom: '', source: 'COPIE', modeleSourceId: 'm9' }).subscribe();
    corps = http.expectOne(`${api}/creer`).request.body as FormData;
    expect(corps.get('modeleSourceId')).toBe('m9');

    service.creer({ organisationId: 'o1', nom: '', source: 'IMPORT', fichier }).subscribe();
    corps = http.expectOne(`${api}/creer`).request.body as FormData;
    expect((corps.get('file') as File).name).toBe('modele.docx');
    http.match(() => true).forEach(r => r.flush({}));
  });

  it('verrouille et déverrouille l édition', () => {
    service.verrouiller('m1', true).subscribe();
    expect(http.expectOne(`${api}/m1/verrouiller`).request.method).toBe('POST');
    service.verrouiller('m1', false).subscribe();
    expect(http.expectOne(`${api}/m1/deverrouiller`).request.method).toBe('POST');
    http.match(() => true).forEach(r => r.flush(null));
  });
});
