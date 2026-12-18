package com.petitemaison.notifications.acceptation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static com.petitemaison.notifications.JetonsSimules.membre;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US4 — choisir ses centres d'intérêt")
class US4CentresInteretTest extends AcceptationBase {

    private static final String URL = "/notifications/centres-interet";

    @Test
    @DisplayName("CA4.1 — un membre qui n'a encore rien choisi a une liste vide")
    void ca41() throws Exception {
        // Étant donné un membre connecté qui n'a rien choisi
        // Quand il consulte ses centres d'intérêt, alors la liste est vide
        mockMvc.perform(get(URL).with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", empty()));
    }

    @Test
    @DisplayName("CA4.2 — une nouvelle liste remplace la précédente")
    void ca42() throws Exception {
        // Étant donné un membre intéressé par les figurines et les films
        interesse("lucie", "FIGURINES", "FILMS");

        // Quand il enregistre une nouvelle liste (avec un doublon)
        mockMvc.perform(put(URL).with(membre("lucie")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categories\": [\"GOODIES\", \"FANZINES\", \"GOODIES\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", contains("GOODIES", "FANZINES")));

        // Alors elle remplace la précédente
        mockMvc.perform(get(URL).with(membre("lucie")))
                .andExpect(jsonPath("$.categories", contains("GOODIES", "FANZINES")));

        // Et une liste vide efface tout
        interesse("lucie");
        mockMvc.perform(get(URL).with(membre("lucie")))
                .andExpect(jsonPath("$.categories", empty()));
    }

    @Test
    @DisplayName("CA4.3 — une catégorie inconnue est refusée (400), les centres d'intérêt sont inchangés")
    void ca43() throws Exception {
        // Étant donné un membre intéressé par les figurines
        interesse("lucie", "FIGURINES");

        // Quand il enregistre une catégorie inconnue, une liste absente ou un élément vide
        for (String corps : new String[]{
                "{\"categories\": [\"FILMS\", \"VINYLES\"]}",
                "{}",
                "{\"categories\": [null]}"}) {
            mockMvc.perform(put(URL).with(membre("lucie")).contentType(MediaType.APPLICATION_JSON).content(corps))
                    .andExpect(status().isBadRequest());
        }

        // Alors ses centres d'intérêt n'ont pas changé
        mockMvc.perform(get(URL).with(membre("lucie")))
                .andExpect(jsonPath("$.categories", contains("FIGURINES")));
    }

    @Test
    @DisplayName("CA4.4 — un membre n'agit que sur ses propres centres d'intérêt, identifié par son jeton")
    void ca44() throws Exception {
        // Étant donné lucie intéressée par les figurines
        interesse("lucie", "FIGURINES");

        // Quand victor consulte, même en désignant lucie dans la requête, il ne voit que les siens
        mockMvc.perform(get(URL).param("membreId", "id-lucie").with(membre("victor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", empty()));

        // Quand victor modifie, il ne modifie que les siens
        interesse("victor", "FILMS");
        mockMvc.perform(get(URL).with(membre("lucie")))
                .andExpect(jsonPath("$.categories", contains("FIGURINES")));
        mockMvc.perform(get(URL).with(membre("victor")))
                .andExpect(jsonPath("$.categories", contains("FILMS")));
    }

    @Test
    @DisplayName("CA4.5 — un visiteur non connecté est refusé (401)")
    void ca45() throws Exception {
        // Quand un visiteur sans jeton tente d'accéder aux centres d'intérêt, alors 401
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content("{\"categories\": []}"))
                .andExpect(status().isUnauthorized());

        // Et un jeton sans le rôle MEMBRE est refusé (403)
        mockMvc.perform(get(URL).with(jwt())).andExpect(status().isForbidden());
    }
}
