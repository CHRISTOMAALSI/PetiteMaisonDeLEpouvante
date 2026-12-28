package com.petitemaison.commandes.acceptation;

import com.jayway.jsonpath.JsonPath;
import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.model.StatutCommande;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static com.petitemaison.commandes.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US8 — passer une commande")
class US8PasserCommandeTest extends AcceptationBase {

    private static final UUID PRODUIT = UUID.fromString("6f1c2b7e-3a44-4c51-9d0e-2b8f7a1c9e01");

    @Test
    @DisplayName("CA8.1 — le membre commande : 202, commande EN_ATTENTE à son nom, prix encore inconnu")
    void ca81() throws Exception {
        // Étant donné un membre connecté
        // Quand il commande 2 exemplaires d'un produit (en tentant de se faire passer pour un autre client)
        String corps = mockMvc.perform(post("/commandes").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produitId": "%s", "quantite": 2, "clientId": "id-victor",
                                 "prixUnitaireCentimes": 1}
                                """.formatted(PRODUIT)))
                // Alors la commande est acceptée, pas encore confirmée
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", containsString("/commandes/")))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.produitId").value(PRODUIT.toString()))
                .andExpect(jsonPath("$.quantite").value(2))
                .andExpect(jsonPath("$.prixUnitaireCentimes").value(nullValue()))
                .andExpect(jsonPath("$.montantCentimes").value(nullValue()))
                .andExpect(jsonPath("$.clientId").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        // Et elle est enregistrée au nom du client du jeton ; le prix envoyé est ignoré
        Commande commande = commandes.findById(UUID.fromString(JsonPath.read(corps, "$.id"))).orElseThrow();
        assertThat(commande.getClientId()).isEqualTo("id-lucie");
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE);
        assertThat(commande.getPrixUnitaireCentimes()).isNull();
    }

    @Test
    @DisplayName("CA8.2 — une quantité inférieure à 1 ou supérieure à 10, ou un produit absent, est refusée (400)")
    void ca82() throws Exception {
        for (String corps : new String[]{
                "{\"produitId\": \"%s\", \"quantite\": 0}".formatted(PRODUIT),
                "{\"produitId\": \"%s\", \"quantite\": 11}".formatted(PRODUIT),
                "{\"produitId\": \"%s\"}".formatted(PRODUIT),
                "{\"quantite\": 1}",
                "{\"produitId\": \"pas-un-uuid\", \"quantite\": 1}"}) {
            mockMvc.perform(post("/commandes").with(membre("lucie"))
                            .contentType(MediaType.APPLICATION_JSON).content(corps))
                    .andExpect(status().isBadRequest());
        }
        assertThat(commandes.count()).isZero();
        assertThat(evenements.count()).isZero();
    }

    @Test
    @DisplayName("CA8.3 — un visiteur non connecté ne peut pas commander (401)")
    void ca83() throws Exception {
        mockMvc.perform(post("/commandes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"produitId\": \"%s\", \"quantite\": 1}".formatted(PRODUIT)))
                .andExpect(status().isUnauthorized());

        assertThat(commandes.count()).isZero();
    }
}
