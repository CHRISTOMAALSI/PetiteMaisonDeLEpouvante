package com.petitemaison.commandes.acceptation;

import com.petitemaison.commandes.TestcontainersConfiguration;
import com.petitemaison.commandes.evenement.EvenementSortantRepository;
import com.petitemaison.commandes.evenement.ReponseStock;
import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.repository.CommandeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Socle des tests d'acceptation : API complète (sécurité, validation, JSON)
 * sur de vrais PostgreSQL et Kafka (Testcontainers). Une classe par user story,
 * un test par critère d'acceptation du backlog.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class AcceptationBase {

    protected static final Instant HIER = Instant.parse("2026-12-27T10:00:00Z");
    protected static final Instant AUJOURD_HUI = Instant.parse("2026-12-28T10:00:00Z");
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected CommandeRepository commandes;

    @Autowired
    protected EvenementSortantRepository evenements;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @BeforeEach
    void viderLaBase() {
        commandes.deleteAll();
        evenements.deleteAll();
    }

    /** Commande enregistrée directement en base (pour maîtriser dates et statuts). */
    protected Commande enBase(String client, int quantite, Instant date) {
        return commandes.save(Commande.passer("id-" + client, UUID.randomUUID(), quantite, date));
    }

    /** Envoie une réponse sur le topic du catalogue (clé = id de la commande). */
    protected void envoyerReponse(String cle, String contenu) throws Exception {
        kafka.send(ReponseStock.TOPIC, cle, contenu).get();
    }

    protected static void attendre(BooleanSupplier condition, String quoi) throws InterruptedException {
        Instant limite = Instant.now().plus(ATTENTE_MAX);
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("délai dépassé en attendant " + quoi);
            }
            Thread.sleep(100);
        }
    }
}
