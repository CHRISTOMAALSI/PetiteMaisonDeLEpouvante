package com.petitemaison.notifications;

import com.petitemaison.notifications.evenement.AnnoncePubliee;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Vrais PostgreSQL et Kafka éphémères, mêmes versions que docker-compose. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"));
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        return new KafkaContainer(DockerImageName.parse("apache/kafka:4.3.2"));
    }

    /** Topic créé au démarrage (comme docker/kafka/topics.sh) : l'écouteur le trouve tout de suite. */
    @Bean
    NewTopic topicAnnonces() {
        return new NewTopic(AnnoncePubliee.TOPIC, 3, (short) 1);
    }
}
