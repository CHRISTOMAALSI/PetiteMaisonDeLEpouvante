package com.petitemaison.notifications.acceptation;

import com.petitemaison.notifications.TestcontainersConfiguration;
import com.petitemaison.notifications.evenement.AnnoncePubliee;
import com.petitemaison.notifications.model.Notification;
import com.petitemaison.notifications.repository.CentreInteretRepository;
import com.petitemaison.notifications.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static com.petitemaison.notifications.JetonsSimules.membre;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Socle des tests d'acceptation : API complète (sécurité, validation, JSON) sur un vrai
 * PostgreSQL, et vrais événements Kafka (Testcontainers). Une classe par user story,
 * un test par critère d'acceptation du backlog.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class AcceptationBase {

    protected static final Duration ATTENTE_MAX = Duration.ofSeconds(20);

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected NotificationRepository notifications;

    @Autowired
    protected CentreInteretRepository centresInteret;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @BeforeEach
    void viderLaBase() {
        notifications.deleteAll();
        centresInteret.deleteAll();
    }

    /** Le membre choisit ses centres d'intérêt par l'API. */
    protected void interesse(String pseudo, String... categories) throws Exception {
        String liste = String.join(",", java.util.Arrays.stream(categories).map(c -> "\"" + c + "\"").toList());
        mockMvc.perform(put("/notifications/centres-interet").with(membre(pseudo))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categories\": [" + liste + "]}"))
                .andExpect(status().isOk());
    }

    /** Événement AnnoncePubliee tel que publié par le service troc. */
    protected static String evenement(UUID evenementId, UUID annonceId, String titre, String categorie,
                                      String auteurPseudo) {
        return """
                {"evenementId": "%s", "annonceId": "%s", "titre": "%s", "categorie": "%s",
                 "type": "ECHANGE", "auteurId": "id-%s", "date": "2026-10-31T20:00:00Z"}
                """.formatted(evenementId, annonceId, titre, categorie, auteurPseudo);
    }

    /** Envoie un message sur le topic, comme le fait troc (clé = id de l'annonce). */
    protected void envoyer(String cle, String contenu) throws Exception {
        kafka.send(AnnoncePubliee.TOPIC, cle, contenu).get();
    }

    protected List<Notification> notificationsDe(String pseudo) {
        return notifications.findAll().stream().filter(n -> n.getMembreId().equals("id-" + pseudo)).toList();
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
