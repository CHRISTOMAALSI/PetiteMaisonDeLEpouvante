package com.petitemaison.gateway.unit;

import com.petitemaison.gateway.limitation.IdentificationClient;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;
import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;

/** Qui consomme le quota de la limitation de débit. */
class IdentificationClientTest {

    private static final Principal LUCIE = () -> "id-lucie";

    @Test
    void unUtilisateurConnecteEstIdentifieParSonJetonMemeSiSonAdresseChange() {
        IdentificationClient identification = new IdentificationClient(0);

        assertThat(identification.cle(echange("203.0.113.7", null), LUCIE)).isEqualTo("utilisateur:id-lucie");
        assertThat(identification.cle(echange("198.51.100.9", null), LUCIE)).isEqualTo("utilisateur:id-lucie");
    }

    @Test
    void sansProxyDeConfianceLEnTeteXForwardedForEstIgnore() {
        // Un client tente de se faire passer pour une autre adresse à chaque requête
        IdentificationClient identification = new IdentificationClient(0);

        assertThat(identification.cle(echange("203.0.113.7", "1.2.3.4"), null)).isEqualTo("ip:203.0.113.7");
    }

    @Test
    void derriereLIngressSeuleLAdresseAjouteeParLIngressEstCrue() {
        // Le client a écrit « 1.2.3.4 » ; l'Ingress (10.0.0.5) a ajouté sa vraie adresse en dernier
        IdentificationClient identification = new IdentificationClient(1);

        assertThat(identification.cle(echange("10.0.0.5", "1.2.3.4, 203.0.113.7"), null))
                .isEqualTo("ip:203.0.113.7");
    }

    @Test
    void sansAdresseConnueLeClientEstRegroupeSousUneCleCommune() {
        IdentificationClient identification = new IdentificationClient(0);
        MockServerWebExchange sansAdresse = MockServerWebExchange.from(MockServerHttpRequest.get("/api/troc/annonces"));

        assertThat(identification.cle(sansAdresse, null)).isEqualTo("ip:inconnue");
    }

    private static MockServerWebExchange echange(String adresseVue, String xForwardedFor) {
        MockServerHttpRequest.BaseBuilder<?> requete = MockServerHttpRequest.get("/api/troc/annonces")
                .remoteAddress(new InetSocketAddress(adresseVue, 40_000));
        if (xForwardedFor != null) {
            requete.header("X-Forwarded-For", xForwardedFor);
        }
        return MockServerWebExchange.from(requete);
    }
}
