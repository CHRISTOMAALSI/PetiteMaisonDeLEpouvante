package com.petitemaison.notifications.evenement;

import com.petitemaison.notifications.service.NotificationService;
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
 * Reçoit les événements AnnoncePubliee et crée les notifications des membres intéressés.
 *
 * Message invalide (JSON illisible, catégorie inconnue, champ manquant) : journalisé puis
 * ignoré, il ne bloque pas les suivants (CA5.6). Une erreur technique (base indisponible)
 * remonte au contrôleur d'erreurs de Kafka, qui réessaie (KafkaConfig).
 *
 * Les messages ignorés sont comptés (petitemaison_evenements_ignores_total) : une alerte
 * prévient si un émetteur publie un format incorrect, sans attendre de lire les journaux.
 */
@Component
public class EcouteurAnnonces {

    private static final Logger LOG = LoggerFactory.getLogger(EcouteurAnnonces.class);

    private final NotificationService service;
    private final JsonMapper json;
    private final Counter ignores;

    public EcouteurAnnonces(NotificationService service, JsonMapper json, MeterRegistry metriques) {
        this.service = service;
        this.json = json;
        this.ignores = Counter.builder("petitemaison.evenements.ignores")
                .description("Messages Kafka invalides, journalisés puis ignorés")
                .tag("topic", AnnoncePubliee.TOPIC)
                .register(metriques);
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

    private void ignorer(ConsumerRecord<String, String> message, String raison) {
        ignores.increment();
        LOG.warn("Message ignoré sur {} (partition {}, offset {}) : {}",
                message.topic(), message.partition(), message.offset(), raison);
    }
}
