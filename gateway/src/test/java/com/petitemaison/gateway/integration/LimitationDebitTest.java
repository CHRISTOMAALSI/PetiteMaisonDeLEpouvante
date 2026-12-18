package com.petitemaison.gateway.integration;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Limitation de débit : seau de 3 jetons, rechargé d'un jeton par seconde (réglages de test).
 * Chaque test utilise un client différent, donc un seau neuf.
 */
@SpringBootTest(properties = {
        "petitemaison.limitation.capacite=3",
        "petitemaison.limitation.recharge-par-seconde=1"
})
class LimitationDebitTest {

    private static final HttpServer FAUX_TROC = FauxService.demarrer();

    @Autowired
    private ApplicationContext contexte;

    @Autowired
    private MeterRegistry metriques;

    @MockitoBean
    private ReactiveJwtDecoder decodeur;

    private WebTestClient client;

    @DynamicPropertySource
    static void adresseDuFauxService(DynamicPropertyRegistry registry) {
        registry.add("petitemaison.services.troc", () -> FauxService.adresse(FAUX_TROC));
        // Le même faux service joue aussi le rôle du service notifications
        registry.add("petitemaison.services.notifications", () -> FauxService.adresse(FAUX_TROC));
    }

    @BeforeEach
    void preparer() {
        JetonsSimules.configurer(decodeur);
        client = WebTestClient.bindToApplicationContext(contexte).configureClient()
                .baseUrl("http://localhost:8080").build();
    }

    @AfterAll
    static void arreterFauxService() {
        FAUX_TROC.stop(0);
    }

    @Test
    void auDelaDuQuotaLaGatewayRepond429AvecLeDelaiDAttente() {
        double refusAvant = refus();

        // 3 requêtes passent, le compteur de jetons restants diminue
        for (int restants = 2; restants >= 0; restants--) {
            get("jeton-lucie").expectStatus().isOk()
                    .expectHeader().valueEquals("X-RateLimit-Remaining", String.valueOf(restants));
        }

        // La 4e est refusée sans atteindre le service
        get("jeton-lucie")
                .expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("Retry-After", "1")
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.status").isEqualTo(429);

        // Le refus est compté (métrique visible dans Grafana)
        assertThat(refus()).isEqualTo(refusAvant + 1);
    }

    @Test
    void chaqueUtilisateurASonPropreQuota() throws InterruptedException {
        // victor épuise son quota…
        for (int i = 0; i < 3; i++) {
            get("jeton-victor").expectStatus().isOk();
        }
        get("jeton-victor").expectStatus().isEqualTo(429);

        // … sans gêner les visiteurs anonymes, qui ont leur propre seau
        client.get().uri("/api/troc/annonces").exchange().expectStatus().isOk();

        // … et son seau se recharge avec le temps
        Thread.sleep(1_100);
        get("jeton-victor").expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec get(String jeton) {
        return client.get().uri("/api/troc/annonces")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jeton).exchange();
    }

    private double refus() {
        var compteur = metriques.find("gateway.limitation.refus").counter();
        return compteur == null ? 0 : compteur.count();
    }
}
