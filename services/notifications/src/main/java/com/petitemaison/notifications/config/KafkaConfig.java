package com.petitemaison.notifications.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Erreur technique pendant le traitement d'un message (base de données indisponible…) :
 * nouvel essai après 1 s, puis 2 s, 4 s… jusqu'à 30 s d'écart, pendant 10 minutes.
 * Le message n'est pas perdu au premier incident ; les suivants attendent (ordre conservé).
 * Les messages invalides, eux, sont écartés directement par EcouteurAnnonces (CA5.6).
 */
@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

    @Bean
    DefaultErrorHandler gestionnaireErreursKafka() {
        ExponentialBackOff attente = new ExponentialBackOff(1_000, 2);
        attente.setMaxInterval(30_000);
        attente.setMaxElapsedTime(600_000);
        return new DefaultErrorHandler(attente);
    }
}
