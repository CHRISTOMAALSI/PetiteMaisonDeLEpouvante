package com.petitemaison.troc.repository;

import com.petitemaison.troc.model.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /** Les derniers messages d'une conversation, du plus récent au plus ancien. */
    List<Message> findByConversationIdOrderByDateEnvoiDesc(UUID conversationId, Pageable page);
}
