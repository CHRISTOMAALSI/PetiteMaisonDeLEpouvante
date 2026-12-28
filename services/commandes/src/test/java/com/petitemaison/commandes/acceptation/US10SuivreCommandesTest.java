package com.petitemaison.commandes.acceptation;

import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.model.MotifRefus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.petitemaison.commandes.JetonsSimules.membre;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US10 — suivre mes commandes")
class US10SuivreCommandesTest extends AcceptationBase {

    @Test
    @DisplayName("CA10.1 — le membre voit ses commandes, les plus récentes d'abord, avec statut, montant et motif")
    void ca101() throws Exception {
        // Étant donné trois commandes de lucie : confirmée, refusée, en attente
        Commande confirmee = enBase("lucie", 2, HIER.minusSeconds(3600));
        confirmee.confirmer("Figurine Evil Ed n°1", 8990, HIER);
        commandes.save(confirmee);
        Commande refusee = enBase("lucie", 1, HIER);
        refusee.refuser(MotifRefus.RUPTURE, HIER);
        commandes.save(refusee);
        enBase("lucie", 1, AUJOURD_HUI);

        mockMvc.perform(get("/commandes/mes-commandes").with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(3)))
                .andExpect(jsonPath("$.contenu[0].statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.contenu[1].statut").value("REFUSEE"))
                .andExpect(jsonPath("$.contenu[1].motifRefus").value("RUPTURE"))
                .andExpect(jsonPath("$.contenu[2].statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.contenu[2].nomProduit").value("Figurine Evil Ed n°1"))
                .andExpect(jsonPath("$.contenu[2].prixUnitaireCentimes").value(8990))
                .andExpect(jsonPath("$.contenu[2].montantCentimes").value(17980))
                .andExpect(jsonPath("$.contenu[2].clientId").doesNotExist());

        // Sans jeton : 401
        mockMvc.perform(get("/commandes/mes-commandes")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA10.2 — un membre ne voit que ses commandes : celle d'un autre est introuvable (404)")
    void ca102() throws Exception {
        // Étant donné une commande de lucie et une commande de victor
        Commande deLucie = enBase("lucie", 1, HIER);
        enBase("victor", 3, AUJOURD_HUI);

        // Quand victor consulte ses commandes, il ne voit que la sienne
        mockMvc.perform(get("/commandes/mes-commandes").with(membre("victor")))
                .andExpect(jsonPath("$.contenu", hasSize(1)))
                .andExpect(jsonPath("$.contenu[0].quantite").value(3));

        // Lucie consulte le détail de la sienne
        mockMvc.perform(get("/commandes/" + deLucie.getId()).with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(deLucie.getId().toString()));

        // Victor ne peut pas consulter celle de lucie : 404, comme une commande inexistante
        mockMvc.perform(get("/commandes/" + deLucie.getId()).with(membre("victor")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/commandes/" + UUID.randomUUID()).with(membre("victor")))
                .andExpect(status().isNotFound());
    }
}
