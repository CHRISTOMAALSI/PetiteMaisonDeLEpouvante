package com.petitemaison.troc.exception;

import java.util.UUID;

/** Annonce inexistante, ou retirée (invisible pour le public). */
public class AnnonceIntrouvableException extends RuntimeException {

    public AnnonceIntrouvableException(UUID id) {
        super("Annonce introuvable : " + id);
    }
}
