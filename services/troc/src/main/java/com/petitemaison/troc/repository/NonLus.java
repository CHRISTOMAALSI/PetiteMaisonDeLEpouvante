package com.petitemaison.troc.repository;

import java.util.UUID;

/** Nombre de messages non lus d'une conversation. */
public record NonLus(UUID conversationId, long nombre) {
}
