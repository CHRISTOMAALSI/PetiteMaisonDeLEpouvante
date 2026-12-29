package com.petitemaison.gateway.integration;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Routage, sécurité et CORS de la gateway, avec un faux service troc.
 */
@SpringBootTest(properties = "petitemaison.limitation.capacite=1000")
class RoutageSecuriteTest {

    private static final HttpServer FAUX_TROC = FauxService.demarrer();

    @Autowired
    private ApplicationContext contexte;

    @MockitoBean
    private ReactiveJwtDecoder decodeur;

    private WebTestClient client;

    @DynamicPropertySource
    static void adresseDuFauxService(DynamicPropertyRegistry registry) {
        registry.add("petitemaison.services.troc", () -> FauxService.adresse(FAUX_TROC));
        // Le même faux service joue aussi le rôle des services notifications, catalogue et commandes
        registry.add("petitemaison.services.notifications", () -> FauxService.adresse(FAUX_TROC));
        registry.add("petitemaison.services.catalogue", () -> FauxService.adresse(FAUX_TROC));
        registry.add("petitemaison.services.commandes", () -> FauxService.adresse(FAUX_TROC));
    }

    @BeforeEach
    void preparer() {
        JetonsSimules.configurer(decodeur);
        client = WebTestClient.bindToApplicationContext(contexte)
                .configureClient()
                // URL complète : nécessaire pour que la vérification CORS compare bien les origines
                .baseUrl("http://localhost:8080")
                .build();
    }

    @AfterAll
    static void arreterFauxService() {
        FAUX_TROC.stop(0);
    }

    @Test
    void lesAnnoncesSontConsultablesSansCompteEtRouteesSansLePrefixeApi() {
        client.get().uri("/api/troc/annonces?categorie=FIGURINES").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cheminRecu").isEqualTo("/troc/annonces");

        client.get().uri("/api/troc/categories").exchange().expectStatus().isOk();
        client.get().uri("/api/troc/annonces/0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f").exchange()
                .expectStatus().isOk();
        // US13 : les photos des annonces aussi
        client.get().uri("/api/troc/images/0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cheminRecu").isEqualTo("/troc/images/0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f");
    }

    @Test
    void publierSansJetonEstBloqueParLaGateway() {
        client.post().uri("/api/troc/annonces").exchange()
                .expectStatus().isUnauthorized();
        client.put().uri("/api/troc/annonces/42/photo").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void unJetonInvalideEstBloqueParLaGateway() {
        client.post().uri("/api/troc/annonces")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-falsifie").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void avecUnJetonValideLaRequeteEtLeJetonSontTransmisAuService() {
        // Le service revérifie lui-même le jeton : la gateway doit le lui transmettre intact
        client.post().uri("/api/troc/annonces/42/retrait")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-lucie").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.methode").isEqualTo("POST")
                .jsonPath("$.cheminRecu").isEqualTo("/troc/annonces/42/retrait")
                .jsonPath("$.authorizationRecu").isEqualTo("Bearer jeton-lucie");
    }

    @Test
    void lesNotificationsExigentUnJetonEtSontRouteesVersLeService() {
        client.get().uri("/api/notifications/mes-notifications").exchange()
                .expectStatus().isUnauthorized();

        client.put().uri("/api/notifications/centres-interet")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-victor").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.methode").isEqualTo("PUT")
                .jsonPath("$.cheminRecu").isEqualTo("/notifications/centres-interet")
                .jsonPath("$.authorizationRecu").isEqualTo("Bearer jeton-victor");
    }

    @Test
    void laBoutiqueEstConsultableSansCompteEtRouteeVersLeCatalogue() {
        client.get().uri("/api/catalogue/produits?categorie=FIGURINES").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cheminRecu").isEqualTo("/catalogue/produits");

        client.get().uri("/api/catalogue/categories").exchange().expectStatus().isOk();
        client.get().uri("/api/catalogue/produits/0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f").exchange()
                .expectStatus().isOk();
        client.get().uri("/api/catalogue/images/0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f").exchange()
                .expectStatus().isOk();
    }

    @Test
    void gererLaBoutiqueExigeUnJeton() {
        client.post().uri("/api/catalogue/produits").exchange().expectStatus().isUnauthorized();
        client.put().uri("/api/catalogue/produits/42/stock").exchange().expectStatus().isUnauthorized();

        client.put().uri("/api/catalogue/produits/42/image")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-lucie").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.cheminRecu").isEqualTo("/catalogue/produits/42/image")
                .jsonPath("$.authorizationRecu").isEqualTo("Bearer jeton-lucie");
    }

    @Test
    void lesCommandesExigentUnJetonEtSontRouteesVersLeService() {
        client.post().uri("/api/commandes").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/commandes/mes-commandes").exchange().expectStatus().isUnauthorized();

        client.post().uri("/api/commandes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-victor").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.methode").isEqualTo("POST")
                .jsonPath("$.cheminRecu").isEqualTo("/commandes")
                .jsonPath("$.authorizationRecu").isEqualTo("Bearer jeton-victor");
    }

    @Test
    void uneRouteHorsApiEstRefuseeMemeAvecUnJeton() {
        client.get().uri("/admin/secret")
                .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-lucie").exchange()
                .expectStatus().isForbidden();
        client.get().uri("/troc/annonces").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void corsAutoriseLeFrontAngularSansJeton() {
        // Requête « preflight » du navigateur : jamais de jeton, ne doit pas être rejetée en 401
        client.options().uri("/api/troc/annonces")
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200")
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS);
    }

    @Test
    void corsRefuseUnSiteInconnu() {
        client.options().uri("/api/troc/annonces")
                .header(HttpHeaders.ORIGIN, "https://site-malveillant.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                .exchange()
                .expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
