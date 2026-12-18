package com.petitemaison.troc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Service troc : annonces d'échange et de don entre membres (US1 à US3).
 */
@SpringBootApplication
public class TrocApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrocApplication.class, args);
    }
}
