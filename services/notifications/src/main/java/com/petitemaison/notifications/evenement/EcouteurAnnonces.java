package com.petitemaison.notifications.evenement;

import com.petitemaison.notifications.service.NotificationService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reçoit les événements AnnoncePubliee et crée les notifications des membres intéressés.
 *
 * Message invalide (JSON illisible, catégorie inconnue, champ manquant) : journalisé puis
 * ignoré, il ne bloque pas les suivants (CA5.6). Une erreur technique (base indisponible)
 * remonte au contrôleur d'erreurs de Kafka, qui réessaie (KafkaConfig).
 */
@Component
public class EcouteurAnnonces {

    private static final Logger LOG = LoggerFactory.getLogger(EcouteurAnnonces.class);

    private final NotificationService service;
    private final JsonMapper json;

    public EcouteurAnnonces(NotificationService service, JsonMapper json) {
        this.service = service;
        this.json = json;
    }

    @KafkaListener(topics = AnnoncePubliee.TOPIC)
    public void recevoir(ConsumerRecord<String, String> message) {
        if (message.value() == null) {
            ignorer(message, "message vide");
            return;
        }
        AnnoncePubliee evenement;
        try {
            evenement = json.readValue(message.value(), AnnoncePubliee.class);
        } catch (JacksonException e) {
            // Message d'origine seulement : le contenu reçu n'est pas recopié dans les journaux
            ignorer(message, "contenu illisible (" + e.getOriginalMessage() + ")");
            return;
        }
        if (evenement == null || !evenement.estComplet()) {
            ignorer(message, "champ obligatoire manquant");
            return;
        }
        int crees = service.notifier(evenement);
        LOG.info("Annonce {} ({}) : {} notification(s) créée(s)", evenement.annonceId(), evenement.categorie(), crees);
    }

    private static void ignorer(ConsumerRecord<String, String> message, String raison) {
        LOG.warn("Message ignoré sur {} (partition {}, offset {}) : {}",
                message.topic(), message.partition(), message.offset(), raison);
    }
}
