package com.petitemaison.commandes.evenement;

import com.petitemaison.commandes.model.Commande;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié sur le topic « commandes.commandes » à chaque nouvelle commande (CA8.4).
 * Le service catalogue y répond en réservant le stock (saga, ADR 002).
 *
 * @param evenementId identifiant unique de l'événement : permet au consommateur d'ignorer un doublon
 * @param clientId    identifiant interne du client, pour appliquer la limite par client.
 *                    Ne circule qu'entre services, jamais dans l'API publique.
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

    public static CommandeCreee depuis(Commande commande) {
        return new CommandeCreee(UUID.randomUUID(), commande.getId(), commande.getProduitId(),
                commande.getQuantite(), commande.getClientId(), commande.getDateCreation());
    }
}
