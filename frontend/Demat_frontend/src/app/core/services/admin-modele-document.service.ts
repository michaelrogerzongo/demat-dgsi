import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiService } from './api.service';

/** Un modèle Word de document à délivrer, dans la liste d'une organisation. */
export interface ModeleDocument {
  id: string;
  nom: string;
  fichierNom: string;
  organisationId: string;
  organisationNom: string;
  dateCreation: string;
  nombreProcedures: number;
}

const TAILLE_MAX = 5 * 1024 * 1024;

@Injectable({ providedIn: 'root' })
export class AdminModeleDocumentService {
  private api = inject(ApiService);
  private base = '/admin/modeles-document';

  lister(): Observable<ModeleDocument[]> {
    return this.api.get<ModeleDocument[]>(this.base);
  }

  ajouter(organisationId: string, fichier: File, nom = ''): Observable<ModeleDocument> {
    const form = new FormData();
    form.append('organisationId', organisationId);
    form.append('nom', nom);
    form.append('file', fichier);
    return this.api.postMultipart<ModeleDocument>(this.base, form);
  }

  supprimer(id: string): Observable<void> {
    return this.api.delete<void>(`${this.base}/${id}`);
  }

  fichier(id: string): Observable<Blob> {
    return this.api.getBlob(`${this.base}/${id}/fichier`);
  }

  apercu(id: string): Observable<Blob> {
    return this.api.getBlob(`${this.base}/${id}/apercu`);
  }

  /** Le problème du fichier choisi, ou une chaîne vide s'il convient. */
  verifier(fichier: File): string {
    if (!fichier.name.toLowerCase().endsWith('.docx')) return 'Choisissez un document Word au format .docx.';
    return fichier.size > TAILLE_MAX ? 'Le modèle dépasse 5 Mo.' : '';
  }
}

export function telecharger(blob: Blob, nom: string): void {
  const url = URL.createObjectURL(blob);
  const lien = document.createElement('a');
  lien.href = url;
  lien.download = nom;
  document.body.appendChild(lien);
  lien.click();
  lien.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
