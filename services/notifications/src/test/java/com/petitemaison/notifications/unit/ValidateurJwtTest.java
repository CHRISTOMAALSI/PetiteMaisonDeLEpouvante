package com.petitemaison.notifications.unit;

import com.petitemaison.notifications.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Règles appliquées à chaque JWT, en plus de la signature : émetteur, audience, dates. */
class ValidateurJwtTest {

    private static final String EMETTEUR = "http://localhost:8280/realms/petitemaison";
    private static final String AUDIENCE = "petitemaison-api";

    private final OAuth2TokenValidator<Jwt> validateur = SecurityConfig.validateur(EMETTEUR, AUDIENCE);

    @Test
    void unJetonValideEstAccepte() {
        assertThat(validateur.validate(jeton(EMETTEUR, List.of(AUDIENCE, "account"), dansUneMinute()))
                .hasErrors()).isFalse();
    }

    @Test
    void unJetonDestineAUneAutreApplicationEstRefuse() {
        assertThat(validateur.validate(jeton(EMETTEUR, List.of("account"), dansUneMinute())).hasErrors()).isTrue();
    }

    @Test
    void unJetonDUnAutreEmetteurEstRefuse() {
        assertThat(validateur.validate(jeton("http://pirate.test/realms/petitemaison", List.of(AUDIENCE),
                dansUneMinute())).hasErrors()).isTrue();
    }

    @Test
    void unJetonExpireEstRefuse() {
        // au-delà de la tolérance d'horloge de 60 s
        Instant expire = Instant.now().minusSeconds(300);
        assertThat(validateur.validate(jeton(EMETTEUR, List.of(AUDIENCE), expire)).hasErrors()).isTrue();
    }

    private static Instant dansUneMinute() {
        return Instant.now().plusSeconds(60);
    }

    private static Jwt jeton(String emetteur, List<String> audience, Instant expiration) {
        return Jwt.withTokenValue("jeton").header("alg", "RS256")
                .issuer(emetteur).audience(audience).subject("id-lucie")
                .issuedAt(expiration.minusSeconds(300)).expiresAt(expiration)
                .build();
    }
}
