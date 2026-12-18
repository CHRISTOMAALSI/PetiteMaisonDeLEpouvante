package com.petitemaison.troc.model;

/**
 * Catégories des annonces. Mêmes codes que les centres d'intérêt du service notifications.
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
