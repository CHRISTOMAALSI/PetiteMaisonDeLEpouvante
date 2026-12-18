package com.petitemaison.notifications.exception;

import java.util.UUID;

/** Notification inexistante, ou destinée à un autre membre (même réponse : rien n'est révélé). */
public class NotificationIntrouvableException extends RuntimeException {

    public NotificationIntrouvableException(UUID id) {
        super("Notification introuvable : " + id);
    }
}
