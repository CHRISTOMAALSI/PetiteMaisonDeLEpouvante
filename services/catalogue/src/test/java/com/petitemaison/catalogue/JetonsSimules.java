package com.petitemaison.catalogue;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * JWT simulés pour les tests MockMvc (la signature Keycloak est vérifiée par le test manuel
 * et par ValidateurJwtTest pour les règles émetteur / audience / dates).
 */
public final class JetonsSimules {

    private JetonsSimules() {
    }

    public static JwtRequestPostProcessor membre(String pseudo) {
        return jwt().jwt(j -> j.subject("id-" + pseudo).claim("preferred_username", pseudo))
                .authorities(new SimpleGrantedAuthority("ROLE_MEMBRE"));
    }

    public static JwtRequestPostProcessor moderateur(String pseudo) {
        return jwt().jwt(j -> j.subject("id-" + pseudo).claim("preferred_username", pseudo))
                .authorities(new SimpleGrantedAuthority("ROLE_MEMBRE"), new SimpleGrantedAuthority("ROLE_MODERATEUR"));
    }

    public static JwtRequestPostProcessor gestionnaire(String pseudo) {
        return jwt().jwt(j -> j.subject("id-" + pseudo).claim("preferred_username", pseudo))
                .authorities(new SimpleGrantedAuthority("ROLE_MEMBRE"), new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"));
    }
}
