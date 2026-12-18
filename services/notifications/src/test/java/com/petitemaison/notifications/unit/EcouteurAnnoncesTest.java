package com.petitemaison.notifications.unit;

import com.petitemaison.notifications.evenement.AnnoncePubliee;
import com.petitemaison.notifications.evenement.EcouteurAnnonces;
import com.petitemaison.notifications.model.Categorie;
import com.petitemaison.notifications.service.NotificationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Lecture des messages Kafka : valides transmis au service, invalides écartés (CA5.6). */
@ExtendWith(OutputCaptureExtension.class)
class EcouteurAnnoncesTest {

    private final NotificationService service = mock(NotificationService.class);
    private final SimpleMeterRegistry metriques = new SimpleMeterRegistry();
    private final EcouteurAnnonces ecouteur =
            new EcouteurAnnonces(service, JsonMapper.builder().findAndAddModules().build(), metriques);

    @Test
    void unEvenementValideEstTransmisAuService() {
        UUID annonceId = UUID.randomUUID();
        ecouteur.recevoir(message("""
                {"evenementId": "%s", "annonceId": "%s", "titre": "Figurine Pinhead", "categorie": "FIGURINES",
                 "type": "DON", "auteurId": "id-lucie", "date": "2026-10-31T20:00:00Z", "champFutur": 42}
                """.formatted(UUID.randomUUID(), annonceId)));

        ArgumentCaptor<AnnoncePubliee> evenement = ArgumentCaptor.forClass(AnnoncePubliee.class);
        verify(service).notifier(evenement.capture());
        assertThat(evenement.getValue().annonceId()).isEqualTo(annonceId);
        assertThat(evenement.getValue().categorie()).isEqualTo(Categorie.FIGURINES);
        assertThat(evenement.getValue().auteurId()).isEqualTo("id-lucie");
        assertThat(messagesIgnores()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "pas du JSON",
            "[]",
            "null",
            "{\"categorie\": \"VINYLES\"}",
            "{\"evenementId\": \"e\", \"annonceId\": \"pas-un-uuid\"}",
            "{\"annonceId\": \"0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f\", \"categorie\": \"FIGURINES\"}",
            "{\"evenementId\": \"0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f\", \"annonceId\": \"0b5f1c2e-6f5a-4d1e-9a51-1d2b3c4d5e6f\", \"titre\": \" \", \"categorie\": \"FIGURINES\", \"auteurId\": \"id-lucie\"}"
    })
    void unMessageInvalideEstIgnoreSansErreur(String contenu) {
        ecouteur.recevoir(message(contenu));

        verify(service, never()).notifier(any());
        assertThat(messagesIgnores()).isEqualTo(1);
    }

    @Test
    void unMessageInvalideEstJournaliseSansRecopierSonContenu(CapturedOutput journal) {
        ecouteur.recevoir(message("{\"titre\": \"donnée-sensible\", oups"));

        assertThat(journal.getOut())
                .contains("WARN", "Message ignoré sur troc.annonces (partition 0, offset 42)")
                .doesNotContain("donnée-sensible");
    }

    @Test
    void unMessageVideEstIgnore() {
        ecouteur.recevoir(message(null));

        verify(service, never()).notifier(any());
        assertThat(messagesIgnores()).isEqualTo(1);
    }

    /** Valeur du compteur lu par Prometheus (petitemaison_evenements_ignores_total) */
    private double messagesIgnores() {
        return metriques.get("petitemaison.evenements.ignores").tag("topic", AnnoncePubliee.TOPIC).counter().count();
    }

    private static ConsumerRecord<String, String> message(String contenu) {
        return new ConsumerRecord<>(AnnoncePubliee.TOPIC, 0, 42L, "cle", contenu);
    }
}
