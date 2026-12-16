package com.petitemaison.notifications.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Horloge injectée : les tests peuvent fixer l'heure. */
@Configuration(proxyBeanMethods = false)
public class HorlogeConfig {

    @Bean
    Clock horloge() {
        return Clock.systemUTC();
    }
}
