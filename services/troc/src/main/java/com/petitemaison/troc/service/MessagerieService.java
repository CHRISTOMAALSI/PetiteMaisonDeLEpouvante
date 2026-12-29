package com.petitemaison.troc.service;

import com.petitemaison.troc.dto.ConversationDetailResponse;
import com.petitemaison.troc.dto.ConversationResponse;
import com.petitemaison.troc.dto.MessageResponse;
import com.petitemaison.troc.exception.AnnonceIntrouvableException;
import com.petitemaison.troc.exception.ContactInterditException;
import com.petitemaison.troc.exception.ConversationFermeeException;
import com.petitemaison.troc.exception.ConversationIntrouvableException;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Conversation;
import com.petitemaison.troc.model.Message;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.repository.AnnonceRepository;
import com.petitemaison.troc.repository.ConversationRepository;
import com.petitemaison.troc.repository.MessageRepository;
import com.petitemaison.troc.repository.NonLus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Messagerie entre un membre intéressé et l'auteur d'une annonce (US15). Le front interroge le service
 * à intervalle régulier : pas de temps réel, le chat WebSocket est prévu en V1 (ADR 004).
 */
@Service
public class MessagerieService {

    /** Bornes des réponses : les conversations les plus récentes, les derniers messages d'un fil. */
    public static final int CONVERSATIONS_MAX = 100;
    public static final int MESSAGES_MAX = 200;

    private final AnnonceRepository annonces;
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final Clock horloge;

    public MessagerieService(AnnonceRepository annonces, ConversationRepository conversations,
                             MessageRepository messages, Clock horloge) {
        this.annonces = annonces;
        this.conversations = conversations;
        this.messages = messages;
        this.horloge = horloge;
    }

    /**
     * CA15.1 et CA15.2 : un membre contacte l'auteur d'une annonce publiée. S'il l'a déjà contacté,
     * le message s'ajoute à la même conversation.
     */
    @Transactional
    public ConversationResponse contacter(UUID annonceId, String membreId, String pseudo, String texte) {
        Annonce annonce = annonces.findByIdAndStatut(annonceId, StatutAnnonce.PUBLIEE)
                .orElseThrow(() -> new AnnonceIntrouvableException(annonceId));
        if (annonce.estDe(membreId)) {
            throw new ContactInterditException(annonceId);
        }
        Instant maintenant = maintenant();
        Conversation conversation = conversations.findByAnnonceIdAndInteresseId(annonceId, membreId)
                .orElseGet(() -> conversations.save(Conversation.ouvrir(annonce, membreId, pseudo, maintenant)));
        messages.save(conversation.ecrire(membreId, texte.strip(), maintenant));
        return ConversationResponse.depuis(conversation, membreId, 0);
    }

    /** CA15.3 : conversations du membre, les plus récentes d'abord, avec leurs messages non lus. */
    @Transactional(readOnly = true)
    public List<ConversationResponse> mesConversations(String membreId) {
        Map<UUID, Long> nonLus = nonLusParConversation(membreId);
        return conversations.duMembre(membreId, PageRequest.of(0, CONVERSATIONS_MAX)).stream()
                .map(c -> ConversationResponse.depuis(c, membreId, nonLus.getOrDefault(c.getId(), 0L)))
                .toList();
    }

    /**
     * CA15.3 et CA15.4 : le fil d'une conversation, pour ses seuls participants. L'ouvrir le marque
     * comme lu jusqu'au dernier message affiché.
     */
    @Transactional
    public ConversationDetailResponse lire(UUID id, String membreId) {
        Conversation conversation = conversationDe(id, membreId);
        List<Message> derniers = messages.findByConversationIdOrderByDateEnvoiDesc(id,
                PageRequest.of(0, MESSAGES_MAX)).reversed();
        if (!derniers.isEmpty()) {
            conversation.marquerLu(membreId, derniers.getLast().getDateEnvoi());
        }
        return new ConversationDetailResponse(ConversationResponse.depuis(conversation, membreId, 0),
                derniers.stream().map(m -> MessageResponse.depuis(m, conversation, membreId)).toList());
    }

    /** CA15.3, CA15.4 et CA15.6 : réponse d'un participant, tant que l'annonce est publiée. */
    @Transactional
    public MessageResponse repondre(UUID id, String membreId, String texte) {
        Conversation conversation = conversationDe(id, membreId);
        if (!conversation.estOuverte()) {
            throw new ConversationFermeeException(id);
        }
        Message message = messages.save(conversation.ecrire(membreId, texte.strip(), maintenant()));
        return MessageResponse.depuis(message, conversation, membreId);
    }

    /** CA15.3 : total des messages non lus, pour la pastille de l'en-tête. */
    @Transactional(readOnly = true)
    public long nonLus(String membreId) {
        return nonLusParConversation(membreId).values().stream().mapToLong(Long::longValue).sum();
    }

    private Conversation conversationDe(UUID id, String membreId) {
        return conversations.trouverAvecAnnonce(id)
                .filter(c -> c.estParticipant(membreId))
                .orElseThrow(() -> new ConversationIntrouvableException(id));
    }

    private Map<UUID, Long> nonLusParConversation(String membreId) {
        return conversations.nonLusParConversation(membreId, Instant.EPOCH).stream()
                .collect(Collectors.toMap(NonLus::conversationId, NonLus::nombre));
    }

    private Instant maintenant() {
        return Instant.now(horloge);
    }
}
