package com.petitemaison.troc.acceptation;

import com.petitemaison.troc.TestcontainersConfiguration;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.TypeAnnonce;
import com.petitemaison.troc.repository.AnnonceRepository;
import com.petitemaison.troc.repository.ConversationRepository;
import com.petitemaison.troc.repository.ImageAnnonceRepository;
import com.petitemaison.troc.repository.MessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

/**
 * Socle des tests d'acceptation : API complète (sécurité, validation, JSON)
 * sur un vrai PostgreSQL (Testcontainers). Une classe par user story,
 * un test par critère d'acceptation du backlog.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class AcceptationBase {

    protected static final Instant HIER = Instant.parse("2026-10-30T20:00:00Z");
    protected static final Instant AUJOURD_HUI = Instant.parse("2026-10-31T20:00:00Z");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected AnnonceRepository repository;

    @Autowired
    protected ImageAnnonceRepository images;

    @Autowired
    protected ConversationRepository conversations;

    @Autowired
    protected MessageRepository messages;

    @BeforeEach
    void viderLaBase() {
        messages.deleteAll();
        conversations.deleteAll();
        repository.deleteAll();
        images.deleteAll();
    }

    /** Annonce publiée directement en base (pour maîtriser dates et catégories). */
    protected Annonce enBase(String titre, Categorie categorie, Instant datePublication) {
        return repository.save(Annonce.publier(titre, "Description de test assez longue",
                categorie, TypeAnnonce.ECHANGE, "Une autre pièce de collection",
                "id-lucie", "lucie", datePublication));
    }
}
