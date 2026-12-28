package com.petitemaison.catalogue.acceptation;

import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.ImageProduit;
import com.petitemaison.catalogue.model.Produit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US6 — consulter le catalogue")
class US6ConsulterCatalogueTest extends AcceptationBase {

    @Test
    @DisplayName("CA6.1 — un visiteur voit les produits par pages, les plus récents d'abord, avec prix, catégorie, disponibilité et exclusivité")
    void ca61() throws Exception {
        // Étant donné deux produits, dont une exclusivité épuisée
        enBase("Blu-ray Suspiria", Categorie.FILMS, 12, HIER);
        Produit exclusif = produits.save(Produit.creer("Figurine Evil Ed n°1", "Figurine exclusive numérotée",
                Categorie.FIGURINES, 8990, 0, true, 2, AUJOURD_HUI));

        // Quand un visiteur non connecté consulte le catalogue
        mockMvc.perform(get("/catalogue/produits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(2)))
                .andExpect(jsonPath("$.contenu[0].id").value(exclusif.getId().toString()))
                .andExpect(jsonPath("$.contenu[0].prixCentimes").value(8990))
                .andExpect(jsonPath("$.contenu[0].categorie").value("FIGURINES"))
                .andExpect(jsonPath("$.contenu[0].stock").value(0))
                .andExpect(jsonPath("$.contenu[0].exclusif").value(true))
                .andExpect(jsonPath("$.contenu[1].nom").value("Blu-ray Suspiria"))
                .andExpect(jsonPath("$.totalElements").value(2));

        // Et la pagination est bornée
        mockMvc.perform(get("/catalogue/produits").param("taille", "1000"))
                .andExpect(jsonPath("$.taille").value(50));
    }

    @Test
    @DisplayName("CA6.2 — filtrer par catégorie ; une catégorie inconnue est refusée (400)")
    void ca62() throws Exception {
        enBase("Blu-ray Suspiria", Categorie.FILMS, 12, HIER);
        enBase("Figurine Pinhead", Categorie.FIGURINES, 3, AUJOURD_HUI);

        mockMvc.perform(get("/catalogue/produits").param("categorie", "FILMS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(1)))
                .andExpect(jsonPath("$.contenu[0].nom").value("Blu-ray Suspiria"));

        mockMvc.perform(get("/catalogue/produits").param("categorie", "VINYLES"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/catalogue/categories"))
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].code").value("FIGURINES"));
    }

    @Test
    @DisplayName("CA6.3 — le détail montre description, stock et limite par client ; inexistant = 404")
    void ca63() throws Exception {
        Produit produit = enBase("Jeu Horreur à Arkham", Categorie.JEUX_DE_SOCIETE, 7, HIER);

        mockMvc.perform(get("/catalogue/produits/" + produit.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Description de test assez longue"))
                .andExpect(jsonPath("$.stock").value(7))
                .andExpect(jsonPath("$.limiteParClient").value(5))
                .andExpect(jsonPath("$.imageId").value(nullValue()));

        mockMvc.perform(get("/catalogue/produits/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA6.4 — l'image est servie avec son type et une mise en cache immuable ; image inexistante = 404")
    void ca64() throws Exception {
        ImageProduit image = images.save(new ImageProduit("image/jpeg", ressource("photo-gps-orientation.jpg"),
                AUJOURD_HUI));

        mockMvc.perform(get("/catalogue/images/" + image.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", containsString("immutable")))
                .andExpect(header().string("Cache-Control", containsString("max-age=31536000")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(ressource("photo-gps-orientation.jpg")));

        mockMvc.perform(get("/catalogue/images/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", not(containsString("immutable"))));
    }
}
