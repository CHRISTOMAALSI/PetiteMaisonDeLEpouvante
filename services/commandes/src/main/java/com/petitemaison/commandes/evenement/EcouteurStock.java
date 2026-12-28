package com.petitemaison.commandes.evenement;

import com.petitemaison.commandes.service.CommandeService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reçoit les réponses du catalogue et met à jour le statut de la commande (saga, US9).
 *
 * Message invalide (JSON illisible, type inconnu, champ manquant) : journalisé, compté puis
 * ignoré, il ne bloque pas les suivants. Une erreur technique (base indisponible) remonte au
 * contrôleur d'erreurs de Kafka, qui réessaie (KafkaConfig).
 */
@Component
public class EcouteurStock {

    private static final Logger LOG = LoggerFactory.getLogger(EcouteurStock.class);

    private final CommandeService service;
    private final JsonMapper json;
    private final Counter ignores;

    public EcouteurStock(CommandeService service, JsonMapper json, MeterRegistry metriques) {
        this.service = service;
        this.json = json;
        this.ignores = Counter.builder("petitemaison.evenements.ignores")
                .description("Messages Kafka invalides, journalisés puis ignorés")
                .tag("topic", ReponseStock.TOPIC)
                .register(metriques);
    }

    @KafkaListener(topics = ReponseStock.TOPIC)
    public void recevoir(ConsumerRecord<String, String> message) {
        if (message.value() == null) {
            ignorer(message, "message vide");
            return;
        }
        ReponseStock reponse;
        try {
            reponse = json.readValue(message.value(), ReponseStock.class);
        } catch (JacksonException e) {
            // Message d'origine seulement : le contenu reçu n'est pas recopié dans les journaux
            ignorer(message, "contenu illisible (" + e.getOriginalMessage() + ")");
            return;
        }
        if (reponse == null || !reponse.estComplet()) {
            ignorer(message, "type inconnu ou champ obligatoire manquant");
            return;
        }
        switch (service.appliquer(reponse)) {
            case APPLIQUEE -> LOG.info("Commande {} : {}", reponse.commandeId(), reponse.type());
            case DEJA_TRAITEE -> LOG.info("Commande {} déjà traitée : {} ignoré", reponse.commandeId(),
                    reponse.type());
            case INCONNUE -> ignorer(message, "commande inconnue " + reponse.commandeId());
        }
    }

    private void ignorer(ConsumerRecord<String, String> message, String raison) {
        ignores.increment();
        LOG.warn("Message ignoré sur {} (partition {}, offset {}) : {}",
                message.topic(), message.partition(), message.offset(), raison);
    }
}
