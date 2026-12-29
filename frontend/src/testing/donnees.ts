import { HttpErrorResponse } from '@angular/common/http';
import { throwError } from 'rxjs';

import {
  Annonce,
  Categorie,
  Commande,
  Conversation,
  MessageConversation,
  Page,
  Produit,
} from '../app/shared/modeles';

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
    imageId: null,
    ...modif,
  };
}

export function unProduit(modif: Partial<Produit> = {}): Produit {
  return {
    id: 'p1',
    nom: 'Figurine exclusive Chucky',
    description: 'Édition limitée numérotée, 30 cm',
    categorie: 'FIGURINES',
    prixCentimes: 14990,
    stock: 8,
    exclusif: true,
    limiteParClient: 2,
    imageId: 'i1',
    ...modif,
  };
}

export function uneCommande(modif: Partial<Commande> = {}): Commande {
  return {
    id: 'c1',
    produitId: 'p1',
    quantite: 2,
    statut: 'CONFIRMEE',
    nomProduit: 'Figurine exclusive Chucky',
    prixUnitaireCentimes: 14990,
    montantCentimes: 29980,
    motifRefus: null,
    dateCreation: '2026-12-28T10:00:00Z',
    dateMiseAJour: '2026-12-28T10:00:02Z',
    ...modif,
  };
}

export function uneConversation(modif: Partial<Conversation> = {}): Conversation {
  return {
    id: 'c1',
    annonceId: 'a1',
    annonceTitre: 'Figurine de Nosferatu',
    annonceCategorie: 'FIGURINES',
    annonceImageId: null,
    ouverte: true,
    jeSuisAuteur: false,
    correspondant: 'lucie',
    apercu: 'Toujours disponible ?',
    dateDernierMessage: '2026-12-29T18:00:00Z',
    nonLus: 0,
    ...modif,
  };
}

export function unMessage(modif: Partial<MessageConversation> = {}): MessageConversation {
  return {
    id: 'm1',
    auteur: 'victor',
    deMoi: true,
    texte: 'Toujours disponible ?',
    dateEnvoi: '2026-12-29T18:00:00Z',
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
