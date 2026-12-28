package com.petitemaison.catalogue.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les tâches planifiées : publication de l'outbox sur Kafka (PublicateurEvenements). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class PlanificationConfig {
}
