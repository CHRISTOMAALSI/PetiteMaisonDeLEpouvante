package com.petitemaison.notifications.dto;

import com.petitemaison.notifications.model.Categorie;
import com.petitemaison.notifications.model.Notification;

import java.time.Instant;
import java.util.UUID;

/**
 * Notification telle que vue par son destinataire (CA5.1) : titre de l'annonce et lien vers
 * elle dans le front. L'identifiant du membre n'est pas renvoyé : c'est forcément lui.
 */
public record NotificationResponse(
        UUID id,
        UUID annonceId,
        String titre,
        Categorie categorie,
        String lien,
        boolean lue,
        Instant date
) {

    public static NotificationResponse depuis(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getAnnonceId(), notification.getTitre(),
                notification.getCategorie(), "/annonces/" + notification.getAnnonceId(), notification.isLue(),
                notification.getDateCreation());
    }
}
