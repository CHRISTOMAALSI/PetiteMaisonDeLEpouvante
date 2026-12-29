package com.petitemaison.troc.acceptation;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.GpsDirectory;
import com.petitemaison.troc.image.TraitementImage;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.ImageAnnonce;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import static com.petitemaison.troc.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US13 — photo d'une annonce de troc")
class US13PhotoAnnonceTest extends AcceptationBase {

    @Test
    @DisplayName("CA13.1 — l'auteur ajoute puis remplace la photo : réencodée en JPEG, sans métadonnées, visible dans la liste et le détail")
    void ca131() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);

        // Une photo de téléphone (avec coordonnées GPS) est acceptée et réencodée
        UUID premiere = imageId(envoyer(annonce, "photo.jpg", ressource("photo-gps-orientation.jpg"), membre("lucie"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").isNotEmpty()));
        ImageAnnonce stockee = images.findById(premiere).orElseThrow();
        assertThat(stockee.getTypeContenu()).isEqualTo("image/jpeg");
        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(stockee.getContenu()))
                .getFirstDirectoryOfType(GpsDirectory.class)).isNull();

        // Elle apparaît dans la liste et le détail, et se télécharge sans compte
        mockMvc.perform(get("/troc/annonces")).andExpect(jsonPath("$.contenu[0].imageId").value(premiere.toString()));
        mockMvc.perform(get("/troc/annonces/" + annonce.getId()))
                .andExpect(jsonPath("$.imageId").value(premiere.toString()));
        mockMvc.perform(get("/troc/images/" + premiere))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(header().string("Cache-Control", "max-age=3600, public"));

        // Une nouvelle photo (WebP) la remplace : nouvel identifiant, l'ancienne est supprimée
        UUID seconde = imageId(envoyer(annonce, "annonce.webp", ressource("annonce.webp"), membre("lucie"))
                .andExpect(status().isOk()));
        assertThat(seconde).isNotEqualTo(premiere);
        assertThat(images.findById(premiere)).isEmpty();
        assertThat(images.count()).isEqualTo(1);
        mockMvc.perform(get("/troc/images/" + premiere)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA13.2 — autre type, fichier corrompu ou trop lourd : refusé (400 ou 413), la photo courante est conservée")
    void ca132() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        envoyer(annonce, "annonce.webp", ressource("annonce.webp"), membre("lucie")).andExpect(status().isOk());
        UUID courante = repository.findById(annonce.getId()).orElseThrow().getImageId();

        // Un SVG, qui peut contenir du JavaScript, est refusé
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes();
        envoyer(annonce, "dessin.svg", svg, membre("lucie"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Seules les images JPEG, PNG et WebP sont acceptées"));
        // Un script renommé en .jpg, une bombe de décompression : refusés
        envoyer(annonce, "faux.jpg", ressource("faux.jpg"), membre("lucie")).andExpect(status().isBadRequest());
        envoyer(annonce, "bombe.png", ressource("bombe.png"), membre("lucie")).andExpect(status().isBadRequest());
        // Un fichier trop lourd : 413
        byte[] lourd = new byte[(int) TraitementImage.TAILLE_MAX_OCTETS + 1];
        envoyer(annonce, "lourd.jpg", lourd, membre("lucie")).andExpect(status().isContentTooLarge());

        assertThat(repository.findById(annonce.getId()).orElseThrow().getImageId()).isEqualTo(courante);
        assertThat(images.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("CA13.3 — seul l'auteur d'une annonce publiée envoie sa photo : autre membre 403, sans jeton 401, annonce retirée ou clôturée 404")
    void ca133() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        byte[] photo = ressource("annonce.webp");

        envoyer(annonce, "annonce.webp", photo, membre("victor")).andExpect(status().isForbidden());
        envoyer(annonce, "annonce.webp", photo, requete -> requete).andExpect(status().isUnauthorized());

        Annonce retiree = enBase("Masque contrefait", Categorie.GOODIES, HIER);
        retiree.retirer("Objet contrefait", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);
        envoyer(retiree, "annonce.webp", photo, membre("lucie")).andExpect(status().isNotFound());

        Annonce cloturee = enBase("DVD Suspiria", Categorie.FILMS, HIER);
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);
        envoyer(cloturee, "annonce.webp", photo, membre("lucie")).andExpect(status().isNotFound());

        assertThat(images.count()).isZero();
    }

    @Test
    @DisplayName("CA13.4 — modérée avec l'annonce : une fois l'annonce retirée ou clôturée, sa photo n'est plus servie (404)")
    void ca134() throws Exception {
        Annonce aRetirer = enBase("Masque contrefait", Categorie.GOODIES, HIER);
        UUID photoRetiree = imageId(envoyer(aRetirer, "annonce.webp", ressource("annonce.webp"), membre("lucie")));
        Annonce aCloturer = enBase("DVD Suspiria", Categorie.FILMS, HIER);
        UUID photoCloturee = imageId(envoyer(aCloturer, "annonce.webp", ressource("annonce.webp"), membre("lucie")));
        mockMvc.perform(get("/troc/images/" + photoRetiree)).andExpect(status().isOk());

        Annonce retiree = repository.findById(aRetirer.getId()).orElseThrow();
        retiree.retirer("Objet contrefait", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);
        Annonce cloturee = repository.findById(aCloturer.getId()).orElseThrow();
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);

        mockMvc.perform(get("/troc/images/" + photoRetiree)).andExpect(status().isNotFound());
        mockMvc.perform(get("/troc/images/" + photoCloturee)).andExpect(status().isNotFound());
        mockMvc.perform(get("/troc/images/" + UUID.randomUUID())).andExpect(status().isNotFound());
        // La photo reste en base avec l'annonce, pour la traçabilité de la modération
        assertThat(images.findById(photoRetiree)).isPresent();
    }

    @Test
    @DisplayName("CA13.5 — la photo est facultative : une annonce sans photo s'affiche normalement")
    void ca135() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);

        mockMvc.perform(get("/troc/annonces")).andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].titre").value("Figurine Pinhead"))
                .andExpect(jsonPath("$.contenu[0].imageId").value(nullValue()));
        mockMvc.perform(get("/troc/annonces/" + annonce.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").value(nullValue()));
    }

    private ResultActions envoyer(Annonce annonce, String nom, byte[] contenu, RequestPostProcessor qui)
            throws Exception {
        MockMultipartFile fichier = new MockMultipartFile("photo", nom, "application/octet-stream", contenu);
        MockMultipartHttpServletRequestBuilder requete = multipart("/troc/annonces/" + annonce.getId() + "/photo")
                .file(fichier);
        requete.with(r -> {
            r.setMethod("PUT");
            return r;
        });
        return mockMvc.perform(requete.with(qui));
    }

    private static UUID imageId(ResultActions resultat) throws Exception {
        String json = resultat.andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.replaceAll(".*\"imageId\":\"([^\"]+)\".*", "$1"));
    }

    private static byte[] ressource(String nom) throws IOException {
        try (InputStream entree = US13PhotoAnnonceTest.class.getResourceAsStream("/images/" + nom)) {
            assertThat(entree).as("ressource de test %s", nom).isNotNull();
            return entree.readAllBytes();
        }
    }
}
