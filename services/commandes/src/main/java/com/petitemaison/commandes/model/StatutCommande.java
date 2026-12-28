package com.petitemaison.commandes.model;

public enum StatutCommande {
    /** Enregistrée, en attente de la réponse du catalogue (saga en cours). */
    EN_ATTENTE,
    /** Stock réservé et paiement simulé accepté. */
    CONFIRMEE,
    /** Refusée par le catalogue : voir le motif. */
    REFUSEE
}
