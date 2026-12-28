package com.petitemaison.catalogue.evenement;

import com.petitemaison.catalogue.model.MotifRefus;

import java.time.Instant;
import java.util.UUID;

/**
 * Réponse de la saga publiée sur « catalogue.stock » : le stock n'est pas réservé.
 *
 * @param type toujours « StockRefuse » : distingue les deux réponses publiées sur le même topic
 */
public record StockRefuse(
        String type,
        UUID evenementId,
        UUID commandeId,
        MotifRefus motif,
        Instant date
) {

    public static final String TYPE = "StockRefuse";

    public static StockRefuse de(UUID commandeId, MotifRefus motif, Instant maintenant) {
        return new StockRefuse(TYPE, UUID.randomUUID(), commandeId, motif, maintenant);
    }
}
