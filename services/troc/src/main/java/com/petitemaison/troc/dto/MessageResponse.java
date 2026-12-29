package com.petitemaison.troc.dto;

import com.petitemaison.troc.model.Conversation;
import com.petitemaison.troc.model.Message;

import java.time.Instant;
import java.util.UUID;

/** Message vu par un participant : le pseudo de son auteur, jamais son identifiant interne. */
public record MessageResponse(
        UUID id,
        String auteur,
        boolean deMoi,
        String texte,
        Instant dateEnvoi
) {

    public static MessageResponse depuis(Message message, Conversation conversation, String membreId) {
        return new MessageResponse(message.getId(), conversation.pseudoDe(message.getAuteurId()),
                message.getAuteurId().equals(membreId), message.getTexte(), message.getDateEnvoi());
    }
}
