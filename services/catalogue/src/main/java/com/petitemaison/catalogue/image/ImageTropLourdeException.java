package com.petitemaison.catalogue.image;

/** Fichier plus lourd que la limite autorisée (413). */
public class ImageTropLourdeException extends RuntimeException {

    public ImageTropLourdeException(long tailleMax) {
        super("L'image dépasse la taille maximale de " + tailleMax / (1024 * 1024) + " Mo");
    }
}
