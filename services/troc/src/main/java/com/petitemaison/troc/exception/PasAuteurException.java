package com.petitemaison.troc.exception;

import java.util.UUID;

/** Un membre agit sur une annonce dont il n'est pas l'auteur. */
public class PasAuteurException extends RuntimeException {

    public PasAuteurException(UUID id) {
        super("Seul l'auteur peut clôturer l'annonce " + id);
    }
}
