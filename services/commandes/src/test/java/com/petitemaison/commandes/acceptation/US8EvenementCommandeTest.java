package com.petitemaison.commandes.acceptation;

import com.jayway.jsonpath.JsonPath;
import com.petitemaison.commandes.evenement.CommandeCreee;
import com.petitemaison.commandes.evenement.EvenementSortant;
import com.petitemaison.commandes.evenement.EvenementSortantRepository;
import com.petitemaison.commandes.evenement.Outbox;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import org.springframework.http.MediaType;
import org.springframework.transaction.IllegalTransactionStateException;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static com.petitemaison.commandes.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CA8.4 : une commande émet l'événement CommandeCreee sur Kafka, et aucun événement n'est perdu
 * si Kafka est indisponible. Parcours complet : API → outbox (PostgreSQL) → publication sur un
 * vrai Kafka (Testcontainers) → message lu sur le topic « commandes.commandes ».
 */
@DisplayName("US8 — passer une commande : événement Kafka")
class US8EvenementCommandeTest extends AcceptationBase {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);
    private static final UUID PRODUIT = UUID.fromString("6f1c2b7e-3a44-4c51-9d0e-2b8f7a1c9e01");
    private static final String COMMANDE = """
            {"produitId": "6f1c2b7e-3a44-4c51-9d0e-2b8f7a1c9e01", "quantite": 2}
            """;

    @Autowired
    private KafkaConnectionDetails connexionKafka;

    @Autowired
    private KafkaContainer conteneurKafka;

    @Autowired
    private EvenementSortantRepository outbox;

    @Autowired
    private Outbox outboxService;

    @Autowired
    private JsonMapper json;

    private KafkaConsumer<String, String> consommateur;

    @BeforeEach
    void abonnement() {
        consommateur = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, String.join(",", connexionKafka.getBootstrapServers()),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
        consommateur.subscribe(List.of(CommandeCreee.TOPIC));
    }

    @AfterEach
    void fermeture() {
        consommateur.close();
    }

    @Test
    @DisplayName("CA8.4 — une commande émet l'événement CommandeCreee sur Kafka")
    void ca84Emission() throws Exception {
        // Étant donné un membre connecté
        // Quand il passe une commande
        String commandeId = commander();

        // Alors l'événement CommandeCreee arrive sur le topic, avec l'id de la commande comme clé
        JsonNode evenement = attendreEvenement(commandeId);
        assertThat(evenement.propertyNames()).containsExactlyInAnyOrder(
                "evenementId", "commandeId", "produitId", "quantite", "clientId", "date");
        assertThat(evenement.get("commandeId").asString()).isEqualTo(commandeId);
        assertThat(evenement.get("produitId").asString()).isEqualTo(PRODUIT.toString());
        assertThat(evenement.get("quantite").asInt()).isEqualTo(2);
        assertThat(evenement.get("clientId").asString()).isEqualTo("id-lucie");
        assertThat(evenement.get("evenementId").asString()).isNotBlank();
        // Et l'événement est marqué publié dans l'outbox (juste après la confirmation de Kafka)
        attendre(() -> evenementDe(commandeId).getEnvoyeLe() != null, "l'événement marqué publié");
    }

    @Test
    @DisplayName("CA8.4 — Kafka indisponible : la commande est acceptée, l'événement est conservé puis émis au retour de Kafka")
    void ca84KafkaIndisponible() throws Exception {
        // Étant donné un Kafka indisponible (conteneur mis en pause)
        String idConteneur = conteneurKafka.getContainerId();
        DockerClientFactory.instance().client().pauseContainerCmd(idConteneur).exec();
        String commandeId;
        try {
            // Quand un membre passe une commande
            // Alors elle est acceptée malgré tout (le client n'est pas bloqué par Kafka)
            commandeId = commander();

            // Et l'événement est conservé en attente, après au moins un essai d'envoi raté
            attendre(() -> evenementDe(commandeId).getTentatives() >= 1, "un essai d'envoi raté");
            assertThat(evenementDe(commandeId).getEnvoyeLe()).isNull();
        } finally {
            DockerClientFactory.instance().client().unpauseContainerCmd(idConteneur).exec();
        }

        // Quand Kafka revient, alors l'événement est émis : rien n'est perdu
        JsonNode evenement = attendreEvenement(commandeId);
        assertThat(evenement.get("commandeId").asString()).isEqualTo(commandeId);
        attendre(() -> evenementDe(commandeId).getEnvoyeLe() != null, "l'événement marqué publié");
    }

    @Test
    @DisplayName("CA8.4 — l'outbox refuse d'écrire un événement hors de la transaction de la commande")
    void ca84HorsTransaction() {
        CommandeCreee isole = new CommandeCreee(UUID.randomUUID(), UUID.randomUUID(), PRODUIT, 1,
                "id-lucie", Instant.now());

        assertThatThrownBy(() -> outboxService.commandeCreee(isole, Instant.now()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private String commander() throws Exception {
        String corps = mockMvc.perform(post("/commandes").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON).content(COMMANDE))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corps, "$.id");
    }

    private EvenementSortant evenementDe(String commandeId) {
        return outbox.findAll().stream()
                .filter(e -> e.getCle().equals(commandeId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("aucun événement dans l'outbox pour " + commandeId));
    }

    /** Lit le topic jusqu'à trouver l'événement de cette commande (clé = son id). */
    private JsonNode attendreEvenement(String commandeId) {
        Instant limite = Instant.now().plus(ATTENTE_MAX);
        while (Instant.now().isBefore(limite)) {
            for (ConsumerRecord<String, String> message : consommateur.poll(Duration.ofMillis(500))) {
                if (commandeId.equals(message.key())) {
                    return json.readTree(message.value());
                }
            }
        }
        throw new AssertionError("aucun événement reçu sur Kafka pour la commande " + commandeId);
    }

    private static void attendre(BooleanSupplier condition, String quoi) throws InterruptedException {
        Instant limite = Instant.now().plus(ATTENTE_MAX);
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(limite)) {
                throw new AssertionError("délai dépassé en attendant " + quoi);
            }
            Thread.sleep(200);
        }
    }
}
