package com.petitemaison.catalogue.image;

/**
 * Image prête à être stockée : réencodée, redimensionnée, sans métadonnées.
 *
 * Classe plutôt que record : un record comparerait le tableau d'octets par son adresse
 * (equals, hashCode), pas par son contenu. Ces objets ne sont jamais comparés : pas d'equals.
 * Copies défensives : le contenu ne peut pas être modifié de l'extérieur.
 */
public final class ImageTraitee {

    private final String typeContenu;
    private final byte[] contenu;

    public ImageTraitee(String typeContenu, byte[] contenu) {
        this.typeContenu = typeContenu;
        this.contenu = contenu.clone();
    }

    public String typeContenu() {
        return typeContenu;
    }

    public byte[] contenu() {
        return contenu.clone();
    }
}
