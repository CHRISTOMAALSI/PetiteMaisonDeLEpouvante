package com.petitemaison.commandes.acceptation;

import com.petitemaison.commandes.TestcontainersConfiguration;
import com.petitemaison.commandes.evenement.EvenementSortantRepository;
import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.repository.CommandeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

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

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected CommandeRepository commandes;

    @Autowired
    protected EvenementSortantRepository evenements;

    @BeforeEach
    void viderLaBase() {
        commandes.deleteAll();
        evenements.deleteAll();
    }

    /** Commande enregistrée directement en base (pour maîtriser dates et statuts). */
    protected Commande enBase(String client, int quantite, Instant date) {
        return commandes.save(Commande.passer("id-" + client, UUID.randomUUID(), quantite, date));
    }
}
