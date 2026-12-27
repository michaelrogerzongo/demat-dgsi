import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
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
  /** Édition verrouillée : le modèle s'ouvre en lecture seule pour tout le monde. */
  verrouille?: boolean;
  verrouillePar?: string | null;
  verrouilleLe?: string | null;
  numeroVersion?: number;
  dateModification?: string;
  modifiePar?: string | null;
}

export type ModeEdition = 'edition' | 'lecture';

/** Ce qu'il faut pour ouvrir le modèle dans l'iframe Collabora. */
export interface SessionEdition {
  urlEditeur: string;
  /** Seuls les messages venant de cette origine sont acceptés. */
  origineEditeur: string;
  jeton: string;
  expireA: number;
  /** Le mode réel : « lecture » si le modèle ne peut pas être modifié, avec la raison. */
  mode: ModeEdition;
  raison: string | null;
}

export interface VariableModele { code: string; libelle: string; }
export interface GroupeVariables { categorie: string; variables: VariableModele[]; }
/** Les codes écrits dans le modèle : connus, ou inconnus (ils ne seront pas remplis). */
export interface AnalyseModele { connues: VariableModele[]; inconnues: string[]; }

export type SourceModele = 'VIDE' | 'COPIE' | 'IMPORT';
export interface CreationModele {
  organisationId: string;
  nom: string;
  source: SourceModele;
  modeleSourceId?: string | null;
  fichier?: File | null;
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

  // ------------------------------------------------------------ atelier des modèles

  edition(id: string, mode: ModeEdition): Observable<SessionEdition> {
    return this.api.get<SessionEdition>(`${this.base}/${id}/edition`, new HttpParams().set('mode', mode));
  }

  variables(id: string, procedure?: string | null): Observable<GroupeVariables[]> {
    return this.api.get<GroupeVariables[]>(`${this.base}/${id}/variables`, parametresProcedure(procedure));
  }

  analyse(id: string, procedure?: string | null): Observable<AnalyseModele> {
    return this.api.get<AnalyseModele>(`${this.base}/${id}/analyse`, parametresProcedure(procedure));
  }

  creer(demande: CreationModele): Observable<ModeleDocument> {
    const form = new FormData();
    form.append('organisationId', demande.organisationId);
    form.append('nom', demande.nom);
    form.append('source', demande.source);
    if (demande.source === 'COPIE' && demande.modeleSourceId) form.append('modeleSourceId', demande.modeleSourceId);
    if (demande.source === 'IMPORT' && demande.fichier) form.append('file', demande.fichier);
    return this.api.postMultipart<ModeleDocument>(`${this.base}/creer`, form);
  }

  verrouiller(id: string, verrouille: boolean): Observable<void> {
    return this.api.post<void>(`${this.base}/${id}/${verrouille ? 'verrouiller' : 'deverrouiller'}`, {});
  }

  /** Le problème du fichier choisi, ou une chaîne vide s'il convient. */
  verifier(fichier: File): string {
    if (!fichier.name.toLowerCase().endsWith('.docx')) return 'Choisissez un document Word au format .docx.';
    return fichier.size > TAILLE_MAX ? 'Le modèle dépasse 5 Mo.' : '';
  }
}

function parametresProcedure(procedure?: string | null): HttpParams {
  return procedure ? new HttpParams().set('procedure', procedure) : new HttpParams();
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
