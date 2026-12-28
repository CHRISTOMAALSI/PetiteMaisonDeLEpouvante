package com.petitemaison.catalogue.image;

/** Fichier refusé : type non accepté, image illisible ou dimensions excessives (400). */
public class ImageInvalideException extends RuntimeException {

    public ImageInvalideException(String message) {
        super(message);
    }
}
