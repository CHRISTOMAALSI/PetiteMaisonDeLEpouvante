/** Modèles échangés avec l'API (via la gateway), alignés sur les réponses des services. */

export type TypeAnnonce = 'ECHANGE' | 'DON';

export interface Categorie {
  code: string;
  libelle: string;
}

export interface Annonce {
  id: string;
  titre: string;
  description: string;
  categorie: string;
  type: TypeAnnonce;
  recherche: string | null;
  auteur: string;
  datePublication: string;
}

export type StatutAnnonce = 'PUBLIEE' | 'CLOTUREE' | 'RETIREE';

/** Annonce vue par son auteur (US12) : statut, et motif si la modération l'a retirée */
export interface MonAnnonce {
  id: string;
  titre: string;
  categorie: string;
  type: TypeAnnonce;
  statut: StatutAnnonce;
  datePublication: string;
  dateCloture: string | null;
  dateRetrait: string | null;
  motifRetrait: string | null;
}

export interface NouvelleAnnonce {
  titre: string;
  description: string;
  categorie: string;
  type: TypeAnnonce;
  recherche: string | null;
}

export interface Page<T> {
  contenu: T[];
  page: number;
  taille: number;
  totalElements: number;
  totalPages: number;
}

export interface Notification {
  id: string;
  annonceId: string;
  titre: string;
  categorie: string;
  /** Chemin de l'annonce dans le front, par exemple /annonces/42 */
  lien: string;
  lue: boolean;
  date: string;
}

export interface MesNotifications extends Page<Notification> {
  nonLues: number;
}
