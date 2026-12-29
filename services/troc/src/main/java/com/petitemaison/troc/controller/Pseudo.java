package com.petitemaison.troc.controller;

import org.springframework.security.oauth2.jwt.Jwt;

/** Pseudo affiché : preferred_username de Keycloak (jamais l'identifiant interne). */
final class Pseudo {

    private Pseudo() {
    }

    static String de(Jwt jwt) {
        String pseudo = jwt.getClaimAsString("preferred_username");
        return pseudo == null || pseudo.isBlank() ? "anonyme" : pseudo;
    }
}
