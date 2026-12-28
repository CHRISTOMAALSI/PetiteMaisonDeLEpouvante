package com.petitemaison.commandes.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Commande envoyée par le client (CA8.1, CA8.2) : le produit et la quantité, rien d'autre.
 * Ni prix ni client : le prix vient du catalogue, le client du jeton.
 */
public record CommandeRequest(
        @NotNull(message = "Le produit est obligatoire")
        UUID produitId,

        @NotNull(message = "La quantité est obligatoire")
        @Min(value = 1, message = "La quantité doit être comprise entre 1 et 10")
        @Max(value = 10, message = "La quantité doit être comprise entre 1 et 10")
        Integer quantite
) {
}
