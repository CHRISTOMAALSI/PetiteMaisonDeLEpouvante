package com.petitemaison.catalogue.evenement;

import com.petitemaison.catalogue.model.Reservation;
import com.petitemaison.catalogue.service.ReservationService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

/**
 * Reçoit les événements CommandeCreee et lance la réservation du stock (saga, US9).
 *
 * Message invalide (JSON illisible, champ manquant) : journalisé, compté puis ignoré, il ne
 * bloque pas les suivants. Une erreur technique (base indisponible) remonte au contrôleur
 * d'erreurs de Kafka, qui réessaie (KafkaConfig).
 */
@Component
public class EcouteurCommandes {

    private static final Logger LOG = LoggerFactory.getLogger(EcouteurCommandes.class);

    private final ReservationService service;
    private final JsonMapper json;
    private final Counter ignores;

    public EcouteurCommandes(ReservationService service, JsonMapper json, MeterRegistry metriques) {
        this.service = service;
        this.json = json;
        this.ignores = Counter.builder("petitemaison.evenements.ignores")
                .description("Messages Kafka invalides, journalisés puis ignorés")
                .tag("topic", CommandeCreee.TOPIC)
                .register(metriques);
    }

    @KafkaListener(topics = CommandeCreee.TOPIC)
    public void recevoir(ConsumerRecord<String, String> message) {
        if (message.value() == null) {
            ignorer(message, "message vide");
            return;
        }
        CommandeCreee commande;
        try {
            commande = json.readValue(message.value(), CommandeCreee.class);
        } catch (JacksonException e) {
            // Message d'origine seulement : le contenu reçu n'est pas recopié dans les journaux
            ignorer(message, "contenu illisible (" + e.getOriginalMessage() + ")");
            return;
        }
        if (commande == null || !commande.estComplet()) {
            ignorer(message, "champ obligatoire manquant");
            return;
        }
        Optional<Reservation> decision = service.traiter(commande);
        if (decision.isEmpty()) {
            LOG.info("Commande {} déjà traitée : doublon ignoré", commande.commandeId());
        } else if (decision.get().estAcceptee()) {
            LOG.info("Commande {} : {} exemplaire(s) réservé(s)", commande.commandeId(), commande.quantite());
        } else {
            LOG.info("Commande {} refusée : {}", commande.commandeId(), decision.get().getMotifRefus());
        }
    }

    private void ignorer(ConsumerRecord<String, String> message, String raison) {
        ignores.increment();
        LOG.warn("Message ignoré sur {} (partition {}, offset {}) : {}",
                message.topic(), message.partition(), message.offset(), raison);
    }
}
