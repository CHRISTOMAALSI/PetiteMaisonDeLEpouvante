package com.petitemaison.commandes.dto;

import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.model.MotifRefus;
import com.petitemaison.commandes.model.StatutCommande;

import java.time.Instant;
import java.util.UUID;

/** Commande vue par son client (CA10.1). Son identifiant interne de client n'est jamais renvoyé. */
public record CommandeResponse(
        UUID id,
        UUID produitId,
        int quantite,
        StatutCommande statut,
        String nomProduit,
        Integer prixUnitaireCentimes,
        Integer montantCentimes,
        MotifRefus motifRefus,
        Instant dateCreation,
        Instant dateMiseAJour
) {

    public static CommandeResponse depuis(Commande commande) {
        return new CommandeResponse(commande.getId(), commande.getProduitId(), commande.getQuantite(),
                commande.getStatut(), commande.getNomProduit(), commande.getPrixUnitaireCentimes(),
                commande.getMontantCentimes(), commande.getMotifRefus(), commande.getDateCreation(),
                commande.getDateMiseAJour());
    }
}
