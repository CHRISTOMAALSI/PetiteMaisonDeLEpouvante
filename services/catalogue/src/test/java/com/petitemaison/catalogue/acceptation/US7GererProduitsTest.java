package com.petitemaison.catalogue.acceptation;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.GpsDirectory;
import com.petitemaison.catalogue.image.TraitementImage;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.ImageProduit;
import com.petitemaison.catalogue.model.Produit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import static com.petitemaison.catalogue.JetonsSimules.gestionnaire;
import static com.petitemaison.catalogue.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US7 — gérer les produits et leur stock")
class US7GererProduitsTest extends AcceptationBase {

    private static final String PRODUIT_VALIDE = """
            {"nom": "Figurine Evil Ed n°1", "description": "Figurine exclusive en résine, numérotée",
             "categorie": "FIGURINES", "prixCentimes": 8990, "stock": 100, "exclusif": true,
             "limiteParClient": 2}
            """;

    @Test
    @DisplayName("CA7.1 — le gestionnaire crée un produit valide : 201, et il apparaît dans le catalogue")
    void ca71() throws Exception {
        mockMvc.perform(post("/catalogue/produits").with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_VALIDE))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/catalogue/produits/")))
                .andExpect(jsonPath("$.nom").value("Figurine Evil Ed n°1"))
                .andExpect(jsonPath("$.stock").value(100))
                .andExpect(jsonPath("$.exclusif").value(true));

        mockMvc.perform(get("/catalogue/produits"))
                .andExpect(jsonPath("$.contenu[0].nom").value("Figurine Evil Ed n°1"));
    }

    @Test
    @DisplayName("CA7.2 — un produit invalide est refusé (400) avec un message par champ")
    void ca72() throws Exception {
        String invalide = """
                {"nom": "X", "description": "Courte", "categorie": "FIGURINES", "prixCentimes": 0,
                 "stock": -1, "exclusif": false, "limiteParClient": 11}
                """;

        mockMvc.perform(post("/catalogue/produits").with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalide))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.nom").exists())
                .andExpect(jsonPath("$.erreurs.description").exists())
                .andExpect(jsonPath("$.erreurs.prixCentimes").exists())
                .andExpect(jsonPath("$.erreurs.stock").exists())
                .andExpect(jsonPath("$.erreurs.limiteParClient").exists());

        // Prix au-delà de 10 000 €, et aucun produit n'a été créé
        mockMvc.perform(post("/catalogue/produits").with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUIT_VALIDE.replace("8990", "1000001")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.prixCentimes").exists());
        assertThat(produits.count()).isZero();
    }

    @Test
    @DisplayName("CA7.3 — le gestionnaire règle le stock ; un stock négatif est refusé (400)")
    void ca73() throws Exception {
        Produit produit = enBase("Blu-ray Suspiria", Categorie.FILMS, 12, HIER);
        String url = "/catalogue/produits/" + produit.getId() + "/stock";

        mockMvc.perform(put(url).with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\": 40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stock").value(40));
        assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(40);

        mockMvc.perform(put(url).with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\": -3}"))
                .andExpect(status().isBadRequest());
        assertThat(produits.findById(produit.getId()).orElseThrow().getStock()).isEqualTo(40);

        mockMvc.perform(put("/catalogue/produits/" + UUID.randomUUID() + "/stock").with(gestionnaire("gaelle"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stock\": 1}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA7.4 — l'image est réencodée, sans métadonnées, et remplace la précédente ; autre type = 400, trop lourde = 413")
    void ca74() throws Exception {
        Produit produit = enBase("Figurine Pinhead", Categorie.FIGURINES, 3, HIER);
        String url = "/catalogue/produits/" + produit.getId() + "/image";

        // Une photo de téléphone (avec GPS) est acceptée et réencodée
        String premiere = envoyer(url, "photo.jpg", ressource("photo-gps-orientation.jpg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").isNotEmpty())
                .andReturn().getResponse().getContentAsString().replaceAll(".*\"imageId\":\"([^\"]+)\".*", "$1");
        ImageProduit stockee = images.findById(UUID.fromString(premiere)).orElseThrow();
        assertThat(stockee.getTypeContenu()).isEqualTo("image/jpeg");
        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(stockee.getContenu()))
                .getFirstDirectoryOfType(GpsDirectory.class)).isNull();

        // Une nouvelle image (WebP) la remplace : nouvel identifiant, l'ancienne est supprimée
        envoyer(url, "produit.webp", ressource("produit.webp")).andExpect(status().isOk());
        UUID seconde = produits.findById(produit.getId()).orElseThrow().getImageId();
        assertThat(seconde).isNotEqualTo(UUID.fromString(premiere));
        assertThat(images.findById(UUID.fromString(premiere))).isEmpty();
        assertThat(images.count()).isEqualTo(1);

        // Un script renommé en .jpg est refusé, l'image courante est conservée
        envoyer(url, "faux.jpg", ressource("faux.jpg")).andExpect(status().isBadRequest());
        // Une bombe de décompression aussi
        envoyer(url, "bombe.png", ressource("bombe.png")).andExpect(status().isBadRequest());
        // Un fichier trop lourd : 413
        byte[] lourd = new byte[(int) TraitementImage.TAILLE_MAX_OCTETS + 1];
        envoyer(url, "lourd.jpg", lourd).andExpect(status().isContentTooLarge());
        assertThat(produits.findById(produit.getId()).orElseThrow().getImageId()).isEqualTo(seconde);
    }

    @Test
    @DisplayName("CA7.5 — un membre sans le rôle gestionnaire est refusé (403) ; sans jeton : 401")
    void ca75() throws Exception {
        Produit produit = enBase("Figurine Pinhead", Categorie.FIGURINES, 3, HIER);
        String stock = "/catalogue/produits/" + produit.getId() + "/stock";
        MockMultipartFile image = new MockMultipartFile("image", "p.webp", "image/webp", ressource("produit.webp"));

        // Un simple membre : 403 partout
        mockMvc.perform(post("/catalogue/produits").with(membre("victor"))
                .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_VALIDE)).andExpect(status().isForbidden());
        mockMvc.perform(put(stock).with(membre("victor"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"stock\": 0}")).andExpect(status().isForbidden());
        mockMvc.perform(enPut(multipart("/catalogue/produits/" + produit.getId() + "/image").file(image))
                .with(membre("victor"))).andExpect(status().isForbidden());

        // Sans jeton : 401
        mockMvc.perform(post("/catalogue/produits")
                .contentType(MediaType.APPLICATION_JSON).content(PRODUIT_VALIDE)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(stock)
                .contentType(MediaType.APPLICATION_JSON).content("{\"stock\": 0}")).andExpect(status().isUnauthorized());

        // Rien n'a changé
        assertThat(produits.count()).isEqualTo(1);
        Produit apres = produits.findById(produit.getId()).orElseThrow();
        assertThat(apres.getStock()).isEqualTo(3);
        assertThat(apres.getImageId()).isNull();
    }

    private org.springframework.test.web.servlet.ResultActions envoyer(String url, String nom, byte[] contenu)
            throws Exception {
        MockMultipartFile fichier = new MockMultipartFile("image", nom, "image/jpeg", contenu);
        return mockMvc.perform(enPut(multipart(url).file(fichier)).with(gestionnaire("gaelle")));
    }

    private static MockMultipartHttpServletRequestBuilder enPut(MockMultipartHttpServletRequestBuilder requete) {
        requete.with(r -> {
            r.setMethod("PUT");
            return r;
        });
        return requete;
    }
}
