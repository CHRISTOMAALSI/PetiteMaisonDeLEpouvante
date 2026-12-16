package com.petitemaison.troc.dto;

import com.petitemaison.troc.model.Categorie;

/** Une catégorie : son code (pour les filtres) et son libellé (pour l'affichage). */
public record CategorieResponse(Categorie code, String libelle) {

    public static CategorieResponse depuis(Categorie categorie) {
        return new CategorieResponse(categorie, categorie.libelle());
    }
}
