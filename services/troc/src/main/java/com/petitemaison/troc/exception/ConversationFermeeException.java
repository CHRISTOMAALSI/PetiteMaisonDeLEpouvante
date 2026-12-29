package com.petitemaison.troc.exception;

import java.util.UUID;

/** Réponse dans une conversation dont l'annonce est clôturée ou retirée. */
public class ConversationFermeeException extends RuntimeException {

    public ConversationFermeeException(UUID id) {
        super("L'annonce n'est plus disponible : la conversation " + id + " est fermée");
    }
}
