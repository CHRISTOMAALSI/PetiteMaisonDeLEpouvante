package com.petitemaison.catalogue.image;

/** Image prête à être stockée : réencodée, redimensionnée, sans métadonnées. */
public record ImageTraitee(String typeContenu, byte[] contenu) {

    public ImageTraitee {
        contenu = contenu.clone();
    }

    @Override
    public byte[] contenu() {
        return contenu.clone();
    }
}
