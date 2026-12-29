package com.petitemaison.troc.dto;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.Conversation;

import java.time.Instant;
import java.util.UUID;

/**
 * Conversation vue par l'un de ses deux participants (US15). La photo de l'annonce n'est donnée
 * que tant qu'elle est publiée : ensuite, elle n'est plus servie (CA13.4).
 */
public record ConversationResponse(
        UUID id,
        UUID annonceId,
        String annonceTitre,
        Categorie annonceCategorie,
        UUID annonceImageId,
        boolean ouverte,
        boolean jeSuisAuteur,
        String correspondant,
        String apercu,
        Instant dateDernierMessage,
        long nonLus
) {

    public static ConversationResponse depuis(Conversation conversation, String membreId, long nonLus) {
        Annonce annonce = conversation.getAnnonce();
        return new ConversationResponse(conversation.getId(), annonce.getId(), annonce.getTitre(),
                annonce.getCategorie(), conversation.estOuverte() ? annonce.getImageId() : null,
                conversation.estOuverte(), annonce.estDe(membreId), conversation.correspondantDe(membreId),
                conversation.getApercu(), conversation.getDateDernierMessage(), nonLus);
    }
}
