package com.petitemaison.catalogue.dto;

import com.petitemaison.catalogue.model.Categorie;

/** Une catégorie : son code (pour les filtres) et son libellé (pour l'affichage). */
public record CategorieResponse(Categorie code, String libelle) {

    public static CategorieResponse depuis(Categorie categorie) {
        return new CategorieResponse(categorie, categorie.libelle());
    }
}
