package com.petitemaison.commandes.unit;

import com.petitemaison.commandes.evenement.EvenementSortant;
import com.petitemaison.commandes.evenement.EvenementSortantRepository;
import com.petitemaison.commandes.evenement.PublicateurEvenements;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Comportement du publicateur quand Kafka répond ou non (Kafka simulé). */
class PublicateurEvenementsTest {

    private static final Instant MAINTENANT = Instant.parse("2026-10-31T20:00:00Z");

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final EvenementSortantRepository repository = mock(EvenementSortantRepository.class);
    private final PublicateurEvenements publicateur =
            new PublicateurEvenements(repository, kafka, Clock.fixed(MAINTENANT, ZoneOffset.UTC), 1000);

    private final EvenementSortant premier = evenement("commande-1");
    private final EvenementSortant second = evenement("commande-2");

    @Test
    @SuppressWarnings("unchecked")
    void lesEvenementsPubliesSontMarquesEnvoyesAvecLeurCle() {
        when(repository.verrouillerEnAttente(anyInt())).thenReturn(List.of(premier, second));
        when(kafka.send(any(ProducerRecord.class))).thenReturn(succes());

        assertThat(publicateur.publierEnAttente()).isEqualTo(2);

        assertThat(premier.getEnvoyeLe()).isEqualTo(MAINTENANT);
        assertThat(second.getEnvoyeLe()).isEqualTo(MAINTENANT);
        // Clé Kafka = id de la commande : les événements d'une même commande restent dans l'ordre
        ArgumentCaptor<ProducerRecord<String, String>> messages = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka, times(2)).send(messages.capture());
        assertThat(messages.getAllValues()).extracting(ProducerRecord::topic).containsOnly("commandes.commandes");
        assertThat(messages.getAllValues()).extracting(ProducerRecord::key).containsExactly("commande-1", "commande-2");
    }

    @Test
    void kafkaIndisponibleLesEvenementsRestentEnAttenteDansLOrdre() {
        when(repository.verrouillerEnAttente(anyInt())).thenReturn(List.of(premier, second));
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker arrêté")));

        assertThat(publicateur.publierEnAttente()).isZero();

        // Le premier est noté en échec, le second n'est même pas tenté (ordre conservé)
        assertThat(premier.getEnvoyeLe()).isNull();
        assertThat(premier.getTentatives()).isEqualTo(1);
        assertThat(second.getTentatives()).isZero();
        verify(kafka, times(1)).send(any(ProducerRecord.class));
    }

    @Test
    void lesEvenementsPubliesDepuisPlusDeSeptJoursSontPurges() {
        when(repository.supprimerEnvoyesAvant(any(Instant.class))).thenReturn(3);

        publicateur.purgerEnvoyes();

        verify(repository).supprimerEnvoyesAvant(Instant.parse("2026-10-24T20:00:00Z"));
    }

    private static EvenementSortant evenement(String cle) {
        return new EvenementSortant(UUID.randomUUID(), "commandes.commandes", cle, "{}", MAINTENANT);
    }

    private static CompletableFuture<SendResult<String, String>> succes() {
        return CompletableFuture.completedFuture(null);
    }
}
