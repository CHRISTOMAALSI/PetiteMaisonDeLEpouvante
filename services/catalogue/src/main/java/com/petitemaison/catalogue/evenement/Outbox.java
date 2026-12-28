package com.petitemaison.catalogue.evenement;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** Enregistre une réponse de la saga dans l'outbox, dans la transaction de la réservation. */
@Component
public class Outbox {

    /** Topic des réponses du catalogue, lu par le service commandes. */
    public static final String TOPIC_STOCK = "catalogue.stock";

    private final EvenementSortantRepository repository;
    private final JsonMapper json;

    public Outbox(EvenementSortantRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    /**
     * MANDATORY : refuse d'écrire hors d'une transaction. La décision (stock, réservation) et sa
     * réponse sont enregistrées ensemble ou pas du tout. Clé Kafka : l'identifiant de la commande.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void stockReserve(StockReserve evenement) {
        enregistrer(evenement.evenementId(), evenement.commandeId(), evenement, evenement.date());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void stockRefuse(StockRefuse evenement) {
        enregistrer(evenement.evenementId(), evenement.commandeId(), evenement, evenement.date());
    }

    private void enregistrer(UUID evenementId, UUID commandeId, Object evenement, Instant maintenant) {
        repository.save(new EvenementSortant(evenementId, TOPIC_STOCK, commandeId.toString(),
                json.writeValueAsString(evenement), maintenant));
    }
}
