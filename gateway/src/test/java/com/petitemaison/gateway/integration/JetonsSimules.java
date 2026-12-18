package com.petitemaison.gateway.integration;

import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Remplace la vérification auprès de Keycloak : « jeton-lucie » et « jeton-victor » sont valides,
 * tout autre jeton est refusé. Les vrais en-têtes Authorization circulent donc jusqu'au service.
 * (La signature réelle est vérifiée par le scénario manuel, les règles par ValidateurJwtTest.)
 */
final class JetonsSimules {

    private JetonsSimules() {
    }

    static void configurer(ReactiveJwtDecoder decodeur) {
        when(decodeur.decode(anyString())).thenReturn(Mono.error(new BadJwtException("jeton invalide")));
        when(decodeur.decode("jeton-lucie")).thenReturn(Mono.just(jwt("jeton-lucie", "id-lucie")));
        when(decodeur.decode("jeton-victor")).thenReturn(Mono.just(jwt("jeton-victor", "id-victor")));
    }

    private static Jwt jwt(String valeur, String sujet) {
        return Jwt.withTokenValue(valeur).header("alg", "RS256").subject(sujet)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();
    }
}
