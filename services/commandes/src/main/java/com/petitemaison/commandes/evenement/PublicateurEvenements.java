package com.petitemaison.commandes.evenement;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Publie sur Kafka les événements de l'outbox. Si Kafka ne répond pas, les événements
 * restent en attente et sont renvoyés au passage suivant : rien n'est perdu (CA2.5).
 *
 * Garantie « au moins une fois » : un événement publié mais pas encore marqué (arrêt du
 * service entre les deux) repartira. Le consommateur l'ignore grâce à evenementId (CA5.5).
 */
@Component
public class PublicateurEvenements {

    private static final Logger LOG = LoggerFactory.getLogger(PublicateurEvenements.class);
    private static final int TAILLE_LOT = 100;
    private static final Duration DUREE_CONSERVATION = Duration.ofDays(7);

    private final EvenementSortantRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final Clock horloge;
    private final long delaiEnvoiMs;

    public PublicateurEvenements(EvenementSortantRepository repository, KafkaTemplate<String, String> kafka,
                                 Clock horloge,
                                 @Value("${petitemaison.outbox.delai-envoi-ms:10000}") long delaiEnvoiMs) {
        this.repository = repository;
        this.kafka = kafka;
        this.horloge = horloge;
        this.delaiEnvoiMs = delaiEnvoiMs;
    }

    /** @return le nombre d'événements publiés */
    @Scheduled(fixedDelayString = "${petitemaison.outbox.intervalle-ms:2000}")
    @Transactional
    public int publierEnAttente() {
        List<EvenementSortant> enAttente = repository.verrouillerEnAttente(TAILLE_LOT);
        int publies = 0;
        for (EvenementSortant evenement : enAttente) {
            try {
                kafka.send(new ProducerRecord<>(evenement.getTopic(), evenement.getCle(), evenement.getContenu()))
                        .get(delaiEnvoiMs, TimeUnit.MILLISECONDS);
                evenement.marquerEnvoye(Instant.now(horloge));
                publies++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                evenement.noterEchec();
                break;
            } catch (Exception e) {
                // Arrêt au premier échec : les suivants partiraient avant lui, dans le désordre
                evenement.noterEchec();
                LOG.warn("Kafka indisponible, {} événement(s) en attente : nouvel essai dans quelques secondes ({})",
                        enAttente.size() - publies, e.getMessage());
                break;
            }
        }
        return publies;
    }

    @Scheduled(cron = "${petitemaison.outbox.purge-cron:0 0 * * * *}")
    @Transactional
    public void purgerEnvoyes() {
        int supprimes = repository.supprimerEnvoyesAvant(Instant.now(horloge).minus(DUREE_CONSERVATION));
        if (supprimes > 0) {
            LOG.info("Outbox : {} événement(s) publié(s) depuis plus de 7 jours supprimé(s)", supprimes);
        }
    }
}
