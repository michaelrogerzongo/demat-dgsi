import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';
import { ChampDto, OperationDto, ProcedureDto, ProcedureVersionDto } from '../models/catalogue.model';

/** Adresses publiques du backend : /api/catalogue/... (identifiées par le code de procédure). */
@Injectable({ providedIn: 'root' })
export class CatalogueService {
  private api = inject(ApiService);

  getProcedures(): Observable<ProcedureDto[]> {
    return this.api.get<ProcedureDto[]>('/catalogue/procedures');
  }

  getProcedure(code: string): Observable<ProcedureDto> {
    return this.api.get<ProcedureDto>(`/catalogue/procedures/${encodeURIComponent(code)}`);
  }

  getVersions(code: string): Observable<ProcedureVersionDto[]> {
    return this.api.get<ProcedureVersionDto[]>(`/catalogue/procedures/${encodeURIComponent(code)}/versions`);
  }

  getOperations(code: string, version: number): Observable<OperationDto[]> {
    return this.api.get<OperationDto[]>(
      `/catalogue/procedures/${encodeURIComponent(code)}/versions/${version}/operations`);
  }

  getChamps(code: string, version: number): Observable<ChampDto[]> {
    return this.api.get<ChampDto[]>(
      `/catalogue/procedures/${encodeURIComponent(code)}/versions/${version}/champs`);
  }
}
