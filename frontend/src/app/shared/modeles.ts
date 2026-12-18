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
