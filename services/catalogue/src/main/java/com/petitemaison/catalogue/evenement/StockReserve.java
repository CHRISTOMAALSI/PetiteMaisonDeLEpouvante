package com.petitemaison.catalogue.evenement;

import java.time.Instant;
import java.util.UUID;

/**
 * Réponse de la saga publiée sur « catalogue.stock » : le stock de la commande est réservé.
 * Le nom et le prix viennent du catalogue, jamais du client (ADR 002).
 *
 * @param type toujours « StockReserve » : distingue les deux réponses publiées sur le même topic
 */
public record StockReserve(
        String type,
        UUID evenementId,
        UUID commandeId,
        String nomProduit,
        int prixUnitaireCentimes,
        int quantite,
        Instant date
) {

    public static final String TYPE = "StockReserve";

    public static StockReserve de(UUID commandeId, String nomProduit, int prixUnitaireCentimes, int quantite,
                                  Instant maintenant) {
        return new StockReserve(TYPE, UUID.randomUUID(), commandeId, nomProduit, prixUnitaireCentimes,
                quantite, maintenant);
    }
}
