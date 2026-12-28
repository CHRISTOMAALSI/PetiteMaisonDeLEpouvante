package com.petitemaison.catalogue.evenement;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Jauge « petitemaison_outbox_en_attente » : nombre d'événements pas encore publiés sur Kafka.
 * Normalement 0 (publication toutes les 2 s) ; si elle monte, Kafka est injoignable :
 * base d'une alerte. Calculée par la base à chaque lecture de Prometheus.
 */
@Component
public class MetriquesOutbox {

    public MetriquesOutbox(EvenementSortantRepository repository, MeterRegistry registre) {
        Gauge.builder("petitemaison.outbox.en_attente", repository, EvenementSortantRepository::countByEnvoyeLeIsNull)
                .description("Événements de l'outbox pas encore publiés sur Kafka")
                .register(registre);
    }
}
