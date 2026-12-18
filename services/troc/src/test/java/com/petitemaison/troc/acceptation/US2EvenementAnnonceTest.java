package com.petitemaison.troc.acceptation;

import com.jayway.jsonpath.JsonPath;
import com.petitemaison.troc.evenement.AnnoncePubliee;
import com.petitemaison.troc.evenement.EvenementSortant;
import com.petitemaison.troc.evenement.EvenementSortantRepository;
import com.petitemaison.troc.evenement.Outbox;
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

import static com.petitemaison.troc.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CA2.5 : une annonce publiée émet l'événement AnnoncePubliee sur Kafka, et aucun événement
 * n'est perdu si Kafka est indisponible. Parcours complet : API → outbox (PostgreSQL) →
 * publication sur un vrai Kafka (Testcontainers) → message lu sur le topic « troc.annonces ».
 */
@DisplayName("US2 — publier une annonce : événement Kafka")
class US2EvenementAnnonceTest extends AcceptationBase {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);
    private static final String ANNONCE = """
            {"titre": "Masque de Michael Myers", "description": "Réplique officielle Halloween 1978",
             "categorie": "GOODIES", "type": "DON"}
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
        consommateur.subscribe(List.of(AnnoncePubliee.TOPIC));
    }

    @AfterEach
    void fermeture() {
        consommateur.close();
    }

    @Test
    @DisplayName("CA2.5 — une annonce publiée émet l'événement AnnoncePubliee sur Kafka")
    void ca25Emission() throws Exception {
        // Étant donné un membre connecté
        // Quand il publie une annonce
        String annonceId = publier();

        // Alors l'événement AnnoncePubliee arrive sur le topic, avec l'id de l'annonce comme clé
        JsonNode evenement = attendreEvenement(annonceId);
        assertThat(evenement.propertyNames()).containsExactlyInAnyOrder(
                "evenementId", "annonceId", "titre", "categorie", "type", "auteurId", "date");
        assertThat(evenement.get("annonceId").asString()).isEqualTo(annonceId);
        assertThat(evenement.get("titre").asString()).isEqualTo("Masque de Michael Myers");
        assertThat(evenement.get("categorie").asString()).isEqualTo("GOODIES");
        assertThat(evenement.get("type").asString()).isEqualTo("DON");
        assertThat(evenement.get("auteurId").asString()).isEqualTo("id-lucie");
        assertThat(evenement.get("evenementId").asString()).isNotBlank();
        // Et l'événement est marqué publié dans l'outbox (juste après la confirmation de Kafka)
        attendre(() -> evenementDe(annonceId).getEnvoyeLe() != null, "l'événement marqué publié");
    }

    @Test
    @DisplayName("CA2.5 — Kafka indisponible : la publication réussit, l'événement est conservé puis émis au retour de Kafka")
    void ca25KafkaIndisponible() throws Exception {
        // Étant donné un Kafka indisponible (conteneur mis en pause)
        String idConteneur = conteneurKafka.getContainerId();
        DockerClientFactory.instance().client().pauseContainerCmd(idConteneur).exec();
        String annonceId;
        try {
            // Quand un membre publie une annonce
            // Alors la publication réussit malgré tout (le membre n'est pas bloqué par Kafka)
            annonceId = publier();

            // Et l'événement est conservé en attente, après au moins un essai d'envoi raté
            attendre(() -> evenementDe(annonceId).getTentatives() >= 1, "un essai d'envoi raté");
            assertThat(evenementDe(annonceId).getEnvoyeLe()).isNull();
        } finally {
            DockerClientFactory.instance().client().unpauseContainerCmd(idConteneur).exec();
        }

        // Quand Kafka revient, alors l'événement est émis : rien n'est perdu
        JsonNode evenement = attendreEvenement(annonceId);
        assertThat(evenement.get("annonceId").asString()).isEqualTo(annonceId);
        attendre(() -> evenementDe(annonceId).getEnvoyeLe() != null, "l'événement marqué publié");
    }

    @Test
    @DisplayName("CA2.5 — l'outbox refuse d'écrire un événement hors de la transaction de l'annonce")
    void ca25HorsTransaction() {
        AnnoncePubliee isole = new AnnoncePubliee(UUID.randomUUID(), UUID.randomUUID(), "Isolé",
                null, null, "id-lucie", Instant.now());

        assertThatThrownBy(() -> outboxService.annoncePubliee(isole, Instant.now()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private String publier() throws Exception {
        String corps = mockMvc.perform(post("/troc/annonces").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON).content(ANNONCE))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(corps, "$.id");
    }

    private EvenementSortant evenementDe(String annonceId) {
        return outbox.findAll().stream()
                .filter(e -> e.getCle().equals(annonceId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("aucun événement dans l'outbox pour " + annonceId));
    }

    /** Lit le topic jusqu'à trouver l'événement de cette annonce (clé = son id). */
    private JsonNode attendreEvenement(String annonceId) {
        Instant limite = Instant.now().plus(ATTENTE_MAX);
        while (Instant.now().isBefore(limite)) {
            for (ConsumerRecord<String, String> message : consommateur.poll(Duration.ofMillis(500))) {
                if (annonceId.equals(message.key())) {
                    return json.readTree(message.value());
                }
            }
        }
        throw new AssertionError("aucun événement reçu sur Kafka pour l'annonce " + annonceId);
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
