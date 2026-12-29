package com.petitemaison.troc.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Message d'une conversation (US15). Créé uniquement par Conversation.ecrire, qui vérifie les règles. */
@Entity
@Table(name = "message")
public class Message {

    @Id
    private UUID id;

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    /** Identifiant Keycloak de l'auteur du message : jamais exposé par l'API. */
    @Column(name = "auteur_id", nullable = false, length = 64)
    private String auteurId;

    @Column(nullable = false, length = 1000)
    private String texte;

    @Column(name = "date_envoi", nullable = false)
    private Instant dateEnvoi;

    protected Message() {
        // requis par JPA
    }

    Message(UUID conversationId, String auteurId, String texte, Instant dateEnvoi) {
        this.id = UUID.randomUUID();
        this.conversationId = conversationId;
        this.auteurId = auteurId;
        this.texte = texte;
        this.dateEnvoi = dateEnvoi;
    }

    public UUID getId() {
        return id;
    }

    public UUID getConversationId() {
        return conversationId;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public String getTexte() {
        return texte;
    }

    public Instant getDateEnvoi() {
        return dateEnvoi;
    }
}
