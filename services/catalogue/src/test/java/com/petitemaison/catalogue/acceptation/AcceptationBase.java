package com.petitemaison.catalogue.acceptation;

import com.petitemaison.catalogue.TestcontainersConfiguration;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;
import com.petitemaison.catalogue.repository.ImageProduitRepository;
import com.petitemaison.catalogue.repository.ProduitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.io.InputStream;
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

    protected static final Instant HIER = Instant.parse("2026-12-27T10:00:00Z");
    protected static final Instant AUJOURD_HUI = Instant.parse("2026-12-28T10:00:00Z");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ProduitRepository produits;

    @Autowired
    protected ImageProduitRepository images;

    @BeforeEach
    void viderLaBase() {
        produits.deleteAll();
        images.deleteAll();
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
