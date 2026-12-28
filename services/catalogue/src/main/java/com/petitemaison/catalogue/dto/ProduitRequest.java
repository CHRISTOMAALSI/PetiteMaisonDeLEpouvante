package com.petitemaison.catalogue.dto;

import com.petitemaison.catalogue.model.Categorie;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Nouveau produit, envoyé par un gestionnaire (CA7.1, CA7.2). */
public record ProduitRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 3, max = 100, message = "Le nom doit faire entre 3 et 100 caractères")
        String nom,

        @NotBlank(message = "La description est obligatoire")
        @Size(min = 10, max = 2000, message = "La description doit faire entre 10 et 2 000 caractères")
        String description,

        @NotNull(message = "La catégorie est obligatoire")
        Categorie categorie,

        @NotNull(message = "Le prix est obligatoire")
        @Min(value = 1, message = "Le prix doit être d'au moins 1 centime")
        @Max(value = 1_000_000, message = "Le prix ne peut pas dépasser 10 000 €")
        Integer prixCentimes,

        @NotNull(message = "Le stock est obligatoire")
        @Min(value = 0, message = "Le stock ne peut pas être négatif")
        @Max(value = 1_000_000, message = "Le stock ne peut pas dépasser 1 000 000")
        Integer stock,

        boolean exclusif,

        @NotNull(message = "La limite par client est obligatoire")
        @Min(value = 1, message = "La limite par client doit être comprise entre 1 et 10")
        @Max(value = 10, message = "La limite par client doit être comprise entre 1 et 10")
        Integer limiteParClient
) {
}
