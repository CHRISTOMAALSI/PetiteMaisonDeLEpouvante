package com.petitemaison.commandes.evenement;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

/** Enregistre un événement dans l'outbox, dans la transaction métier en cours. */
@Component
public class Outbox {

    private final EvenementSortantRepository repository;
    private final JsonMapper json;

    public Outbox(EvenementSortantRepository repository, JsonMapper json) {
        this.repository = repository;
        this.json = json;
    }

    /**
     * MANDATORY : refuse d'écrire hors d'une transaction métier. La commande et son événement
     * sont enregistrés ensemble ou pas du tout (CA8.4). Clé Kafka : l'identifiant de la commande.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void commandeCreee(CommandeCreee evenement, Instant maintenant) {
        repository.save(new EvenementSortant(evenement.evenementId(), CommandeCreee.TOPIC,
                evenement.commandeId().toString(), json.writeValueAsString(evenement), maintenant));
    }
}
