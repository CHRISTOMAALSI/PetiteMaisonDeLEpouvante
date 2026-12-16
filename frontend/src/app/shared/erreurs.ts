import { HttpErrorResponse } from '@angular/common/http';

/** Erreur de l'API (format RFC 9457) traduite pour l'affichage. */
export interface ErreurAffichee {
  /** Message général, à afficher en tête de formulaire ou de page */
  message: string;
  /** Un message par champ en erreur (propriété « erreurs » des réponses 400) */
  champs: Record<string, string>;
}

export function traduireErreur(erreur: unknown): ErreurAffichee {
  if (!(erreur instanceof HttpErrorResponse)) {
    return { message: 'Une erreur inattendue est survenue.', champs: {} };
  }
  const corps = (erreur.error ?? {}) as { detail?: string; erreurs?: Record<string, string> };
  switch (erreur.status) {
    case 0:
      return { message: 'Le service est injoignable. Vérifiez votre connexion et réessayez.', champs: {} };
    case 400:
      return {
        message: 'Certaines informations sont à corriger.',
        champs: corps.erreurs ?? {},
      };
    case 401:
      return { message: 'Votre session a expiré : reconnectez-vous.', champs: {} };
    case 403:
      return { message: "Vous n'avez pas les droits pour cette action.", champs: {} };
    case 404:
      return { message: "Cet élément n'existe pas ou n'est plus disponible.", champs: {} };
    case 429:
      return { message: 'Trop de requêtes : patientez quelques secondes puis réessayez.', champs: {} };
    default:
      return { message: 'Le service a rencontré un problème. Réessayez plus tard.', champs: {} };
  }
}
