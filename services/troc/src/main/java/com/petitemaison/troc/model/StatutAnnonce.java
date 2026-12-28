package com.petitemaison.troc.model;

public enum StatutAnnonce {
    /** Visible par tous. */
    PUBLIEE,
    /** Retirée par la modération : invisible, conservée pour la traçabilité. */
    RETIREE,
    /** Clôturée par son auteur (l'objet a trouvé preneur) : invisible pour le public. */
    CLOTUREE
}
