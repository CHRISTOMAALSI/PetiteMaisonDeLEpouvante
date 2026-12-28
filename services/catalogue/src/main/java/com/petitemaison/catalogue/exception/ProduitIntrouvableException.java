package com.petitemaison.catalogue.exception;

import java.util.UUID;

/** Produit ou image inexistants (404). */
public class ProduitIntrouvableException extends RuntimeException {

    public ProduitIntrouvableException(String quoi, UUID id) {
        super(quoi + " introuvable : " + id);
    }
}
