package com.petitemaison.troc.exception;

import java.util.UUID;

/**
 * Conversation inexistante, ou à laquelle le membre ne participe pas : même réponse dans les deux cas,
 * pour ne pas révéler qu'une conversation existe.
 */
public class ConversationIntrouvableException extends RuntimeException {

    public ConversationIntrouvableException(UUID id) {
        super("Conversation introuvable : " + id);
    }
}
