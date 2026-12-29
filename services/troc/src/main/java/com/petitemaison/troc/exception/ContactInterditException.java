package com.petitemaison.troc.exception;

import java.util.UUID;

/** L'auteur d'une annonce tente de se contacter lui-même. */
public class ContactInterditException extends RuntimeException {

    public ContactInterditException(UUID annonceId) {
        super("Vous ne pouvez pas vous contacter vous-même au sujet de votre annonce " + annonceId);
    }
}
