package com.petitemaison.catalogue.model;

/**
 * Catégories des produits : mêmes codes que les annonces du troc et les centres d'intérêt.
 */
public enum Categorie {

    FIGURINES("Figurines"),
    FILMS("Films (DVD, Blu-ray)"),
    BANDES_DESSINEES("Bandes dessinées"),
    JEUX_DE_SOCIETE("Jeux de société"),
    GOODIES("Goodies"),
    FANZINES("Fanzines");

    private final String libelle;

    Categorie(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
