package com.petitemaison.commandes.model;

/** Raison d'un refus, donnée par le catalogue (événement StockRefuse). */
public enum MotifRefus {
    /** Stock insuffisant. */
    RUPTURE,
    /** Le produit commandé n'existe pas. */
    PRODUIT_INCONNU,
    /** Le client a déjà atteint la quantité maximale autorisée pour ce produit. */
    LIMITE_PAR_CLIENT
}
