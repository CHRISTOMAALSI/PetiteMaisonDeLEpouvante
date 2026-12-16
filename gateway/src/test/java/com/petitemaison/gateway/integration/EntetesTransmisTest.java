package com.petitemaison.gateway.integration;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La gateway indique au service son adresse publique (X-Forwarded-Host, X-Forwarded-Prefix) :
 * sans cela, le service renverrait des liens vers son adresse interne (en-tête Location).
 * Vrai serveur HTTP : la gateway n'envoie ces en-têtes que pour un client de confiance (trusted-proxies).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0")
class EntetesTransmisTest {

    private static final HttpServer FAUX_TROC = FauxService.demarrer();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void adresseDuFauxService(DynamicPropertyRegistry registry) {
        registry.add("petitemaison.services.troc", () -> FauxService.adresse(FAUX_TROC));
        // Le même faux service joue aussi le rôle du service notifications
        registry.add("petitemaison.services.notifications", () -> FauxService.adresse(FAUX_TROC));
    }

    @AfterAll
    static void arreterFauxService() {
        FAUX_TROC.stop(0);
    }

    @Test
    void leServiceRecoitLAdressePubliqueDeLaGateway() throws Exception {
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/troc/annonces")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.body())
                .contains("\"forwardedHost\": \"localhost:" + port + "\"")
                .contains("\"forwardedPrefix\": \"/api\"");
    }
}
