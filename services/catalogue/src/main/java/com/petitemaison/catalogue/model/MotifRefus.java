package com.petitemaison.catalogue.model;

/** Raison pour laquelle le catalogue refuse de réserver le stock d'une commande (US9). */
public enum MotifRefus {
    /** Stock insuffisant pour la quantité demandée (CA9.2). */
    RUPTURE,
    /** Le produit commandé n'existe pas (CA9.3). */
    PRODUIT_INCONNU,
    /** Le client dépasserait la quantité maximale autorisée pour ce produit (CA9.4). */
    LIMITE_PAR_CLIENT
}
