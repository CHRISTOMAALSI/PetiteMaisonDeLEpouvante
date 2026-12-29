package com.petitemaison.troc.exception;

import java.util.UUID;

/** Annonce (ou photo d'annonce) inexistante, ou retirée (invisible pour le public). */
public class AnnonceIntrouvableException extends RuntimeException {

    public AnnonceIntrouvableException(UUID id) {
        this("Annonce", id);
    }

    public AnnonceIntrouvableException(String quoi, UUID id) {
        super(quoi + " introuvable : " + id);
    }
}
