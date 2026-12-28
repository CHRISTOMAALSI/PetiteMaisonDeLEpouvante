package com.petitemaison.catalogue.evenement;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement reçu du service commandes (topic « commandes.commandes ») : une commande attend
 * la réservation de son stock (saga, ADR 002).
 */
public record CommandeCreee(
        UUID evenementId,
        UUID commandeId,
        UUID produitId,
        int quantite,
        String clientId,
        Instant date
) {

    public static final String TOPIC = "commandes.commandes";

    /** Champs indispensables pour décider de la réservation. */
    public boolean estComplet() {
        return evenementId != null && commandeId != null && produitId != null
                && quantite >= 1 && quantite <= 10 && clientId != null && !clientId.isBlank();
    }
}
