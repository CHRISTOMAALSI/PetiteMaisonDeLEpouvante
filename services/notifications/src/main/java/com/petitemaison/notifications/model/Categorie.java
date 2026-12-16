package com.petitemaison.notifications.model;

/**
 * Catégories des annonces, mêmes codes que dans le service troc.
 * Volontairement dupliquées (pas de librairie partagée qui lierait les déploiements des
 * deux services) : une catégorie inconnue reçue de troc est journalisée et ignorée.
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
