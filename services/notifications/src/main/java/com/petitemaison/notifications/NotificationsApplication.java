package com.petitemaison.notifications;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Service notifications : centres d'intérêt des membres et notifications des nouvelles annonces
 * (US4, US5), à partir des événements AnnoncePubliee reçus de Kafka.
 */
@SpringBootApplication
public class NotificationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationsApplication.class, args);
    }
}
