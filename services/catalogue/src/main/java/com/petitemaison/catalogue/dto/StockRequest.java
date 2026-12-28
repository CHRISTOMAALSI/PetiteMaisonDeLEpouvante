package com.petitemaison.catalogue.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Nouveau stock d'un produit (CA7.3). */
public record StockRequest(
        @NotNull(message = "Le stock est obligatoire")
        @Min(value = 0, message = "Le stock ne peut pas être négatif")
        @Max(value = 1_000_000, message = "Le stock ne peut pas dépasser 1 000 000")
        Integer stock
) {
}
