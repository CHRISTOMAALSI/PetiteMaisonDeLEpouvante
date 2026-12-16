package com.petitemaison.gateway.integration;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Faux service métier (mini serveur HTTP) : renvoie le chemin et les en-têtes reçus (Authorization, X-Forwarded-*),
 * pour vérifier ce que la gateway transmet réellement au service.
 */
final class FauxService {

    private FauxService() {
    }

    static HttpServer demarrer() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            serveur.createContext("/", echange -> {
                var entetes = echange.getRequestHeaders();
                byte[] corps = """
                        {"methode": "%s", "cheminRecu": "%s", "authorizationRecu": "%s",
                         "forwardedHost": "%s", "forwardedPrefix": "%s"}
                        """.formatted(echange.getRequestMethod(), echange.getRequestURI().getPath(),
                                valeur(entetes.getFirst("Authorization")),
                                valeur(entetes.getFirst("X-Forwarded-Host")),
                                valeur(entetes.getFirst("X-Forwarded-Prefix")))
                        .getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(200, corps.length);
                try (OutputStream sortie = echange.getResponseBody()) {
                    sortie.write(corps);
                }
            });
            serveur.start();
            return serveur;
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de démarrer le faux service", e);
        }
    }

    private static String valeur(String entete) {
        return entete == null ? "" : entete;
    }

    static String adresse(HttpServer serveur) {
        return "http://localhost:" + serveur.getAddress().getPort();
    }
}
