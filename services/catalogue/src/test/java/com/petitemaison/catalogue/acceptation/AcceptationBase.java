package com.petitemaison.catalogue.acceptation;

import com.petitemaison.catalogue.TestcontainersConfiguration;
import com.petitemaison.catalogue.evenement.CommandeCreee;
import com.petitemaison.catalogue.evenement.EvenementSortantRepository;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;
import com.petitemaison.catalogue.repository.ImageProduitRepository;
import com.petitemaison.catalogue.repository.ProduitRepository;
import com.petitemaison.catalogue.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.InputStream;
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
    protected ProduitRepository produits;

    @Autowired
    protected ImageProduitRepository images;

    @Autowired
    protected ReservationRepository reservations;

    @Autowired
    protected EvenementSortantRepository evenements;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @BeforeEach
    void viderLaBase() {
        produits.deleteAll();
        images.deleteAll();
        reservations.deleteAll();
        evenements.deleteAll();
    }

    /** Événement CommandeCreee tel que publié par le service commandes. */
    protected static String commandeCreee(UUID commandeId, UUID produitId, int quantite, String client) {
        return """
                {"evenementId": "%s", "commandeId": "%s", "produitId": "%s", "quantite": %d,
                 "clientId": "id-%s", "date": "2026-12-28T10:00:00Z"}
                """.formatted(UUID.randomUUID(), commandeId, produitId, quantite, client);
    }

    /** Envoie un message sur le topic des commandes (clé = id de la commande). */
    protected void envoyer(String cle, String contenu) throws Exception {
        kafka.send(CommandeCreee.TOPIC, cle, contenu).get();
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

    /** Produit enregistré directement en base (pour maîtriser dates et catégories). */
    protected Produit enBase(String nom, Categorie categorie, int stock, Instant dateCreation) {
        return produits.save(Produit.creer(nom, "Description de test assez longue", categorie, 2490, stock,
                false, 5, dateCreation));
    }

    protected static byte[] ressource(String nom) throws IOException {
        try (InputStream flux = AcceptationBase.class.getResourceAsStream("/images/" + nom)) {
            if (flux == null) {
                throw new IllegalArgumentException("Ressource de test absente : " + nom);
            }
            return flux.readAllBytes();
        }
    }
}
