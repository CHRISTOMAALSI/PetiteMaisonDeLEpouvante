package com.petitemaison.catalogue.acceptation;

import com.petitemaison.catalogue.evenement.CommandeCreee;
import com.petitemaison.catalogue.evenement.EvenementSortant;
import com.petitemaison.catalogue.evenement.Outbox;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.MotifRefus;
import com.petitemaison.catalogue.model.Produit;
import com.petitemaison.catalogue.model.Reservation;
import com.petitemaison.catalogue.service.ReservationService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US9, côté catalogue : chaque CommandeCreee reçue sur Kafka est réservée ou refusée, et la
 * réponse (StockReserve, StockRefuse) part par l'outbox sur le topic « catalogue.stock ».
 */
@DisplayName("US9 — réserver le stock (catalogue)")
class US9ReserverStockTest extends AcceptationBase {

    @Autowired
    private KafkaConnectionDetails connexionKafka;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private JsonMapper json;

    @Test
    @DisplayName("CA9.1 — produit en stock : le stock diminue et StockReserve est publié avec le nom et le prix du catalogue")
    void ca91() throws Exception {
        // Étant donné un produit en 10 exemplaires à 24,90 €
        Produit produit = enBase("Figurine Evil Ed", Categorie.FIGURINES, 10, HIER);
        UUID commandeId = UUID.randomUUID();

        try (KafkaConsumer<String, String> consommateur = abonne()) {
            // Quand une commande de 2 exemplaires est créée
            envoyer(commandeId.toString(), commandeCreee(commandeId, produit.getId(), 2, "lucie"));

            // Alors le stock diminue de 2
            attendre(() -> reservations.existsById(commandeId), "la réservation");
            assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(8);
            assertThat(reservations.findById(commandeId).orElseThrow().estAcceptee()).isTrue();

            // Et StockReserve arrive sur le topic, avec l'id de la commande comme clé
            JsonNode reponse = attendreReponse(consommateur, commandeId);
            assertThat(reponse.propertyNames()).containsExactlyInAnyOrder("type", "evenementId", "commandeId",
                    "nomProduit", "prixUnitaireCentimes", "quantite", "date");
            assertThat(reponse.get("type").asString()).isEqualTo("StockReserve");
            assertThat(reponse.get("nomProduit").asString()).isEqualTo("Figurine Evil Ed");
            assertThat(reponse.get("prixUnitaireCentimes").asInt()).isEqualTo(2490);
            assertThat(reponse.get("quantite").asInt()).isEqualTo(2);
        }
    }

    @Test
    @DisplayName("CA9.2 — stock insuffisant : StockRefuse avec le motif RUPTURE, stock inchangé")
    void ca92() throws Exception {
        Produit produit = enBase("Masque de Leatherface", Categorie.GOODIES, 1, HIER);
        UUID commandeId = UUID.randomUUID();

        envoyer(commandeId.toString(), commandeCreee(commandeId, produit.getId(), 2, "lucie"));

        JsonNode reponse = attendreDansOutbox(commandeId);
        assertThat(reponse.get("type").asString()).isEqualTo("StockRefuse");
        assertThat(reponse.get("motif").asString()).isEqualTo("RUPTURE");
        assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(1);
    }

    @Test
    @DisplayName("CA9.3 — produit inexistant : StockRefuse avec le motif PRODUIT_INCONNU")
    void ca93() throws Exception {
        UUID commandeId = UUID.randomUUID();

        envoyer(commandeId.toString(), commandeCreee(commandeId, UUID.randomUUID(), 1, "lucie"));

        JsonNode reponse = attendreDansOutbox(commandeId);
        assertThat(reponse.get("type").asString()).isEqualTo("StockRefuse");
        assertThat(reponse.get("motif").asString()).isEqualTo("PRODUIT_INCONNU");
    }

    @Test
    @DisplayName("CA9.4 — limite par client atteinte : StockRefuse avec le motif LIMITE_PAR_CLIENT, cumulée sur toutes ses commandes")
    void ca94() throws Exception {
        // Étant donné une figurine exclusive limitée à 2 par client, déjà achetée 2 fois par lucie
        Produit exclusive = produits.save(Produit.creer("Figurine exclusive Chucky", "Édition limitée numérotée",
                Categorie.FIGURINES, 14990, 50, true, 2, HIER));
        UUID premiere = UUID.randomUUID();
        envoyer(premiere.toString(), commandeCreee(premiere, exclusive.getId(), 2, "lucie"));
        assertThat(attendreDansOutbox(premiere).get("type").asString()).isEqualTo("StockReserve");

        // Quand elle la commande de nouveau, elle est refusée
        UUID seconde = UUID.randomUUID();
        envoyer(seconde.toString(), commandeCreee(seconde, exclusive.getId(), 1, "lucie"));
        assertThat(attendreDansOutbox(seconde).get("motif").asString()).isEqualTo("LIMITE_PAR_CLIENT");

        // Mais un autre client peut encore l'acheter : la limite est propre à chaque client
        UUID deVictor = UUID.randomUUID();
        envoyer(deVictor.toString(), commandeCreee(deVictor, exclusive.getId(), 2, "victor"));
        assertThat(attendreDansOutbox(deVictor).get("type").asString()).isEqualTo("StockReserve");
        assertThat(produits.findById(exclusive.getId()).orElseThrow().getStock()).isEqualTo(46);
    }

    @Test
    @DisplayName("CA9.5 — S exemplaires et N commandes simultanées : exactement S réservées, stock jamais négatif")
    void ca95() throws Exception {
        // Étant donné une figurine exclusive en 5 exemplaires (limite 1 par client)
        Produit exclusive = produits.save(Produit.creer("Figurine exclusive Freddy", "Édition limitée numérotée",
                Categorie.FIGURINES, 9990, 5, true, 1, HIER));

        // Quand 20 clients différents la commandent en même temps
        List<Callable<Optional<Reservation>>> commandes = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            CommandeCreee commande = new CommandeCreee(UUID.randomUUID(), UUID.randomUUID(), exclusive.getId(), 1,
                    "id-client-" + i, Instant.now());
            commandes.add(() -> reservationService.traiter(commande));
        }
        List<Reservation> decisions = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            for (Future<Optional<Reservation>> resultat : pool.invokeAll(commandes)) {
                decisions.add(resultat.get().orElseThrow());
            }
        }

        // Alors exactement 5 sont réservées, 15 refusées pour rupture, et le stock vaut 0
        assertThat(decisions).filteredOn(Reservation::estAcceptee).hasSize(5);
        assertThat(decisions).filteredOn(r -> r.getMotifRefus() == MotifRefus.RUPTURE).hasSize(15);
        assertThat(produits.findById(exclusive.getId()).orElseThrow().getStock()).isZero();
        assertThat(evenements.count()).isEqualTo(20);
    }

    @Test
    @DisplayName("CA9.6 — CommandeCreee reçu deux fois : une seule réservation, une seule réponse")
    void ca96() throws Exception {
        Produit produit = enBase("Figurine Evil Ed", Categorie.FIGURINES, 10, HIER);
        UUID commandeId = UUID.randomUUID();
        String evenement = commandeCreee(commandeId, produit.getId(), 3, "lucie");

        // Quand le même événement arrive deux fois
        envoyer(commandeId.toString(), evenement);
        envoyer(commandeId.toString(), evenement);
        // (témoin envoyé après : une fois traité, le doublon l'a forcément été aussi)
        UUID temoin = UUID.randomUUID();
        envoyer(temoin.toString(), commandeCreee(temoin, produit.getId(), 1, "victor"));
        attendre(() -> reservations.existsById(temoin), "le traitement du témoin");

        // Alors le stock n'a diminué qu'une fois, et une seule réponse est publiée pour la commande
        assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(10 - 3 - 1);
        assertThat(evenements.findAll()).filteredOn(e -> e.getCle().equals(commandeId.toString())).hasSize(1);
    }

    @Test
    @DisplayName("Un message invalide est ignoré sans bloquer les suivants")
    void messageInvalide() throws Exception {
        Produit produit = enBase("Figurine Evil Ed", Categorie.FIGURINES, 10, HIER);
        UUID sansClient = UUID.randomUUID();

        envoyer("illisible", "ceci n'est pas du JSON");
        envoyer(sansClient.toString(), commandeCreee(sansClient, produit.getId(), 1, "lucie")
                .replace("\"clientId\": \"id-lucie\",", ""));
        envoyer(sansClient.toString(), commandeCreee(sansClient, produit.getId(), 0, "lucie"));
        UUID valide = UUID.randomUUID();
        envoyer(valide.toString(), commandeCreee(valide, produit.getId(), 1, "lucie"));

        attendre(() -> reservations.existsById(valide), "le traitement du message valide");
        assertThat(reservations.existsById(sansClient)).isFalse();
        assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(9);
    }

    private KafkaConsumer<String, String> abonne() {
        KafkaConsumer<String, String> consommateur = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, String.join(",", connexionKafka.getBootstrapServers()),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));
        consommateur.subscribe(List.of(Outbox.TOPIC_STOCK));
        return consommateur;
    }

    /** Lit le topic « catalogue.stock » jusqu'à trouver la réponse de cette commande. */
    private JsonNode attendreReponse(KafkaConsumer<String, String> consommateur, UUID commandeId) {
        Instant limite = Instant.now().plus(Duration.ofSeconds(30));
        while (Instant.now().isBefore(limite)) {
            for (ConsumerRecord<String, String> message : consommateur.poll(Duration.ofMillis(500))) {
                if (commandeId.toString().equals(message.key())) {
                    return json.readTree(message.value());
                }
            }
        }
        throw new AssertionError("aucune réponse reçue sur Kafka pour la commande " + commandeId);
    }

    /** Attend la réponse de la saga écrite dans l'outbox pour cette commande. */
    private JsonNode attendreDansOutbox(UUID commandeId) throws InterruptedException {
        attendre(() -> reponseDe(commandeId).isPresent(), "la réponse de la commande " + commandeId);
        EvenementSortant evenement = reponseDe(commandeId).orElseThrow();
        assertThat(evenement.getTopic()).isEqualTo("catalogue.stock");
        return json.readTree(evenement.getContenu());
    }

    private Optional<EvenementSortant> reponseDe(UUID commandeId) {
        return evenements.findAll().stream().filter(e -> e.getCle().equals(commandeId.toString())).findFirst();
    }
}
