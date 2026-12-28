package com.petitemaison.catalogue.dto;

import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;

import java.util.UUID;

/**
 * Produit tel que vu par tous (CA6.1, CA6.3). L'image est désignée par son identifiant :
 * elle se télécharge à part, sur GET /catalogue/images/{imageId} (null si le produit n'en a pas).
 */
public record ProduitResponse(
        UUID id,
        String nom,
        String description,
        Categorie categorie,
        int prixCentimes,
        int stock,
        boolean exclusif,
        int limiteParClient,
        UUID imageId
) {

    public static ProduitResponse depuis(Produit produit) {
        return new ProduitResponse(produit.getId(), produit.getNom(), produit.getDescription(),
                produit.getCategorie(), produit.getPrixCentimes(), produit.getStock(), produit.isExclusif(),
                produit.getLimiteParClient(), produit.getImageId());
    }
}
