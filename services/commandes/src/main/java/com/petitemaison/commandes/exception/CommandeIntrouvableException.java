package com.petitemaison.commandes.exception;

import java.util.UUID;

/** Commande inexistante, ou appartenant à un autre membre (404 dans les deux cas : CA10.2). */
public class CommandeIntrouvableException extends RuntimeException {

    public CommandeIntrouvableException(UUID id) {
        super("Commande introuvable : " + id);
    }
}
