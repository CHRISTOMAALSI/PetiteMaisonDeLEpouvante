import { HttpErrorResponse } from '@angular/common/http';
import { throwError } from 'rxjs';

import { Annonce, Categorie, Page } from '../app/shared/modeles';

export const CATEGORIES: Categorie[] = [
  { code: 'FIGURINES', libelle: 'Figurines' },
  { code: 'FILMS', libelle: 'Films' },
];

export function uneAnnonce(modif: Partial<Annonce> = {}): Annonce {
  return {
    id: 'a1',
    titre: 'Figurine de Nosferatu',
    description: 'Figurine en résine, état neuf',
    categorie: 'FIGURINES',
    type: 'ECHANGE',
    recherche: 'Un poster de Suspiria',
    auteur: 'lucie',
    datePublication: '2026-10-31T20:00:00Z',
    ...modif,
  };
}

export function unePage<T>(contenu: T[], modif: Partial<Page<T>> = {}): Page<T> {
  return { contenu, page: 0, taille: 20, totalElements: contenu.length, totalPages: 1, ...modif };
}

/** Réponse d'erreur HTTP simulée */
export function echec(status: number, error: unknown = null) {
  return throwError(() => new HttpErrorResponse({ status, error }));
}
