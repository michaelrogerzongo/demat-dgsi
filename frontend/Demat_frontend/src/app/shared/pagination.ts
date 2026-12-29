import { computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';

export const PAR_PAGE = 10;

/** Où l'on se trouve dans une liste découpée en pages. */
export interface Position { numero: number; pages: number; de: number; a: number; total: number; }

/** Une page de la liste. Un numéro hors limites est ramené à la page la plus proche. */
export function paginer<T>(liste: readonly T[], page: number, parPage = PAR_PAGE): Position & { lignes: T[] } {
  const pages = Math.max(1, Math.ceil(liste.length / parPage));
  const numero = Math.min(Math.max(1, Math.trunc(page) || 1), pages);
  const debut = (numero - 1) * parPage;
  const lignes = liste.slice(debut, debut + parPage);
  return { lignes, numero, pages, de: lignes.length ? debut + 1 : 0, a: debut + lignes.length, total: liste.length };
}

/**
 * Page et filtres gardés dans l'adresse : le bouton Retour ramène au même endroit de la liste.
 * À appeler à la création du composant.
 */
export function listeDansAdresse() {
  const route = inject(ActivatedRoute);
  const router = inject(Router);
  const params = toSignal(route.queryParamMap);
  return {
    lire: (nom: string) => params()?.get(nom) ?? '',
    page: computed(() => Math.max(1, Math.trunc(Number(params()?.get('page'))) || 1)),
    /** Un filtre vide est retiré de l'adresse, comme la page 1. */
    aller: (page: number, filtres: Record<string, string> = {}) => router.navigate([], {
      relativeTo: route,
      queryParamsHandling: 'merge',
      queryParams: {
        ...Object.fromEntries(Object.entries(filtres).map(([nom, valeur]) => [nom, valeur || null])),
        page: page > 1 ? page : null
      }
    })
  };
}
