/** Modèles échangés avec l'API (via la gateway), alignés sur les réponses des services. */

export type TypeAnnonce = 'ECHANGE' | 'DON';

/** Photo d'un produit ou d'une annonce : 5 Mo au plus (ADR 003), JPEG, PNG ou WebP. Le serveur revérifie le contenu réel. */
export const TAILLE_PHOTO_MAX = 5 * 1024 * 1024;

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
  /** Photo facultative (US13), téléchargée à part */
  imageId: string | null;
}

export type StatutAnnonce = 'PUBLIEE' | 'CLOTUREE' | 'RETIREE';

/** Conversation privée avec l'auteur d'une annonce, ou avec un membre intéressé (US15) */
export interface Conversation {
  id: string;
  annonceId: string;
  annonceTitre: string;
  annonceCategorie: string;
  /** Photo de l'annonce, tant qu'elle est publiée */
  annonceImageId: string | null;
  /** Fausse quand l'annonce est clôturée ou retirée : on n'y répond plus */
  ouverte: boolean;
  jeSuisAuteur: boolean;
  /** Pseudo de l'autre membre */
  correspondant: string;
  apercu: string;
  dateDernierMessage: string;
  nonLus: number;
}

export interface MessageConversation {
  id: string;
  auteur: string;
  deMoi: boolean;
  texte: string;
  dateEnvoi: string;
}

export interface ConversationDetail {
  conversation: Conversation;
  /** Du plus ancien au plus récent */
  messages: MessageConversation[];
}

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

/** Produit de la boutique (US6). Prix en centimes, pour éviter les erreurs d'arrondi. */
export interface Produit {
  id: string;
  nom: string;
  description: string;
  categorie: string;
  prixCentimes: number;
  stock: number;
  exclusif: boolean;
  limiteParClient: number;
  imageId: string | null;
}

/** Produit créé par un gestionnaire (US7) */
export interface NouveauProduit {
  nom: string;
  description: string;
  categorie: string;
  prixCentimes: number;
  stock: number;
  exclusif: boolean;
  limiteParClient: number;
}

export type StatutCommande = 'EN_ATTENTE' | 'CONFIRMEE' | 'REFUSEE';

export type MotifRefus = 'RUPTURE' | 'PRODUIT_INCONNU' | 'LIMITE_PAR_CLIENT';

/** Commande du membre (US8, US10) : nom et prix connus une fois confirmée par le catalogue */
export interface Commande {
  id: string;
  produitId: string;
  quantite: number;
  statut: StatutCommande;
  nomProduit: string | null;
  prixUnitaireCentimes: number | null;
  montantCentimes: number | null;
  motifRefus: MotifRefus | null;
  dateCreation: string;
  dateMiseAJour: string;
}
