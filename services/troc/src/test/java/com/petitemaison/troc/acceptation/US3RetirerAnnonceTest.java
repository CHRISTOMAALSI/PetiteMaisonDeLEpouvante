package com.petitemaison.troc.acceptation;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.UUID;

import static com.petitemaison.troc.JetonsSimules.membre;
import static com.petitemaison.troc.JetonsSimules.moderateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US3 — retirer une annonce non conforme")
class US3RetirerAnnonceTest extends AcceptationBase {

    private static final String MOTIF = """
            {"motif": "Objet contrefait, signalé par plusieurs membres"}
            """;

    @Test
    @DisplayName("CA3.1 — le modérateur retire une annonce : statut RETIREE, motif, date et modérateur conservés")
    void ca31() throws Exception {
        // Étant donné un modérateur connecté et une annonce publiée
        Annonce annonce = enBase("Figurine Freddy", Categorie.FIGURINES, HIER);
        Instant avant = Instant.now();

        // Quand il la retire avec un motif
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/retrait").with(moderateur("moderateur"))
                        .contentType(MediaType.APPLICATION_JSON).content(MOTIF))
                .andExpect(status().isNoContent());

        // Alors elle est RETIREE, avec motif, date et modérateur (traçabilité)
        Annonce retiree = repository.findById(annonce.getId()).orElseThrow();
        assertThat(retiree.getStatut()).isEqualTo(StatutAnnonce.RETIREE);
        assertThat(retiree.getMotifRetrait()).isEqualTo("Objet contrefait, signalé par plusieurs membres");
        assertThat(retiree.getModerateurId()).isEqualTo("id-moderateur");
        assertThat(retiree.getDateRetrait()).isAfterOrEqualTo(avant.truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
    }

    @Test
    @DisplayName("CA3.2 — un membre sans le rôle modérateur ne peut pas retirer (403)")
    void ca32() throws Exception {
        // Étant donné un simple membre et une annonce publiée
        Annonce annonce = enBase("Figurine Freddy", Categorie.FIGURINES, HIER);

        // Quand il tente de la retirer, alors 403 et l'annonce reste publiée
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/retrait").with(membre("victor"))
                        .contentType(MediaType.APPLICATION_JSON).content(MOTIF))
                .andExpect(status().isForbidden());
        assertThat(repository.findById(annonce.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutAnnonce.PUBLIEE);

        // Et sans jeton : 401
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/retrait")
                        .contentType(MediaType.APPLICATION_JSON).content(MOTIF))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA3.3 — retirer une annonce inexistante ou déjà retirée est refusé (404)")
    void ca33() throws Exception {
        // Étant donné un modérateur et une annonce déjà retirée
        Annonce annonce = enBase("Figurine Freddy", Categorie.FIGURINES, HIER);
        annonce.retirer("Premier retrait pour contrefaçon", "id-moderateur", AUJOURD_HUI);
        repository.save(annonce);

        // Quand il la retire à nouveau, alors 404 et la trace du premier retrait est intacte
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/retrait").with(moderateur("autre"))
                        .contentType(MediaType.APPLICATION_JSON).content(MOTIF))
                .andExpect(status().isNotFound());
        assertThat(repository.findById(annonce.getId()).orElseThrow().getMotifRetrait())
                .isEqualTo("Premier retrait pour contrefaçon");

        // Quand il retire une annonce inexistante, alors 404
        mockMvc.perform(post("/troc/annonces/" + UUID.randomUUID() + "/retrait").with(moderateur("moderateur"))
                        .contentType(MediaType.APPLICATION_JSON).content(MOTIF))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA3.4 — un retrait sans motif (ou trop court) est refusé (400)")
    void ca34() throws Exception {
        // Étant donné un modérateur et une annonce publiée
        Annonce annonce = enBase("Figurine Freddy", Categorie.FIGURINES, HIER);
        String url = "/troc/annonces/" + annonce.getId() + "/retrait";

        // Quand il la retire sans motif, avec un motif vide ou trop court, alors 400
        for (String corps : new String[]{"{}", "{\"motif\": \"   \"}", "{\"motif\": \"Non\"}"}) {
            mockMvc.perform(post(url).with(moderateur("moderateur"))
                            .contentType(MediaType.APPLICATION_JSON).content(corps))
                    .andExpect(status().isBadRequest());
        }
        // Et l'annonce reste publiée
        assertThat(repository.findById(annonce.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutAnnonce.PUBLIEE);
    }
}
