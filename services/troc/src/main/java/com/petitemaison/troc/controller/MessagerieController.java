package com.petitemaison.troc.controller;

import com.petitemaison.troc.dto.ConversationDetailResponse;
import com.petitemaison.troc.dto.ConversationResponse;
import com.petitemaison.troc.dto.MessageRequest;
import com.petitemaison.troc.dto.MessageResponse;
import com.petitemaison.troc.dto.NonLusResponse;
import com.petitemaison.troc.service.MessagerieService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** API de la messagerie du troc (US15), réservée aux membres (SecurityConfig). */
@RestController
@RequestMapping("/troc")
public class MessagerieController {

    private final MessagerieService service;

    public MessagerieController(MessagerieService service) {
        this.service = service;
    }

    /** Contacter l'auteur d'une annonce : crée la conversation, ou y ajoute le message si elle existe. */
    @PostMapping("/annonces/{id}/conversations")
    public ResponseEntity<ConversationResponse> contacter(@PathVariable UUID id,
                                                          @Valid @RequestBody MessageRequest demande,
                                                          @AuthenticationPrincipal Jwt jwt) {
        ConversationResponse conversation = service.contacter(id, jwt.getSubject(), Pseudo.de(jwt),
                demande.texte());
        URI emplacement = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/troc/conversations/{id}/messages").buildAndExpand(conversation.id()).toUri();
        return ResponseEntity.created(emplacement).body(conversation);
    }

    @GetMapping("/conversations")
    public List<ConversationResponse> mesConversations(@AuthenticationPrincipal Jwt jwt) {
        return service.mesConversations(jwt.getSubject());
    }

    @GetMapping("/conversations/non-lus")
    public NonLusResponse nonLus(@AuthenticationPrincipal Jwt jwt) {
        return new NonLusResponse(service.nonLus(jwt.getSubject()));
    }

    /** Le fil de la conversation ; l'ouvrir le marque comme lu. */
    @GetMapping("/conversations/{id}/messages")
    public ConversationDetailResponse lire(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.lire(id, jwt.getSubject());
    }

    @PostMapping("/conversations/{id}/messages")
    public ResponseEntity<MessageResponse> repondre(@PathVariable UUID id,
                                                    @Valid @RequestBody MessageRequest demande,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(201).body(service.repondre(id, jwt.getSubject(), demande.texte()));
    }
}
