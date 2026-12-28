package com.petitemaison.commandes.evenement;

import com.petitemaison.commandes.model.MotifRefus;

import java.time.Instant;
import java.util.UUID;

/**
 * Réponse du catalogue lue sur « catalogue.stock » (saga, ADR 002) : StockReserve ou StockRefuse,
 * distingués par le champ type. Les champs propres à l'autre type sont absents (null).
 *
 * @param nomProduit           StockReserve : nom du produit, fixé par le catalogue
 * @param prixUnitaireCentimes StockReserve : prix unitaire, fixé par le catalogue
 * @param motif                StockRefuse : raison du refus
 */
public record ReponseStock(
        String type,
        UUID evenementId,
        UUID commandeId,
        String nomProduit,
        Integer prixUnitaireCentimes,
        Integer quantite,
        MotifRefus motif,
        Instant date
) {

    public static final String TOPIC = "catalogue.stock";
    public static final String STOCK_RESERVE = "StockReserve";
    public static final String STOCK_REFUSE = "StockRefuse";

    public boolean estReserve() {
        return STOCK_RESERVE.equals(type);
    }

    /** Champs indispensables selon le type de réponse. */
    public boolean estComplet() {
        if (evenementId == null || commandeId == null) {
            return false;
        }
        if (estReserve()) {
            return nomProduit != null && !nomProduit.isBlank()
                    && prixUnitaireCentimes != null && prixUnitaireCentimes >= 1;
        }
        return STOCK_REFUSE.equals(type) && motif != null;
    }
}
