package com.petitemaison.commandes.acceptation;

import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.model.MotifRefus;
import com.petitemaison.commandes.model.StatutCommande;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.petitemaison.commandes.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * US9, côté commandes : la réponse du catalogue (StockReserve, StockRefuse) reçue sur Kafka
 * fait passer la commande à CONFIRMEE ou REFUSEE.
 */
@DisplayName("US9 — réserver le stock (commandes)")
class US9ReponseStockTest extends AcceptationBase {

    @Test
    @DisplayName("CA9.1 — StockReserve : la commande passe à CONFIRMEE avec le nom, le prix et le montant du catalogue")
    void ca91() throws Exception {
        // Étant donné une commande de 2 exemplaires en attente
        Commande commande = enBase("lucie", 2, AUJOURD_HUI);

        // Quand le catalogue répond StockReserve
        envoyerReponse(commande.getId().toString(), stockReserve(commande.getId(), "Figurine Evil Ed", 8990));

        // Alors la commande est confirmée, avec le prix fixé par le catalogue
        attendre(() -> statut(commande) == StatutCommande.CONFIRMEE, "la confirmation");
        mockMvc.perform(get("/commandes/" + commande.getId()).with(membre("lucie")))
                .andExpect(jsonPath("$.statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.nomProduit").value("Figurine Evil Ed"))
                .andExpect(jsonPath("$.prixUnitaireCentimes").value(8990))
                .andExpect(jsonPath("$.montantCentimes").value(17980));
    }

    @Test
    @DisplayName("CA9.2 à CA9.4 — StockRefuse : la commande passe à REFUSEE avec le motif du catalogue")
    void ca92a94() throws Exception {
        for (MotifRefus motif : MotifRefus.values()) {
            Commande commande = enBase("lucie", 1, AUJOURD_HUI);

            envoyerReponse(commande.getId().toString(), stockRefuse(commande.getId(), motif.name()));

            attendre(() -> statut(commande) == StatutCommande.REFUSEE, "le refus " + motif);
            Commande refusee = commandes.findById(commande.getId()).orElseThrow();
            assertThat(refusee.getMotifRefus()).isEqualTo(motif);
            assertThat(refusee.getMontantCentimes()).isNull();
        }
    }

    @Test
    @DisplayName("CA9.6 — réponse reçue deux fois, ou contradictoire : un seul changement de statut")
    void ca96() throws Exception {
        Commande commande = enBase("lucie", 1, AUJOURD_HUI);
        String cle = commande.getId().toString();

        // Quand StockReserve arrive deux fois (avec un autre prix), puis un StockRefuse tardif
        envoyerReponse(cle, stockReserve(commande.getId(), "Figurine Evil Ed", 8990));
        envoyerReponse(cle, stockReserve(commande.getId(), "Autre nom", 1));
        envoyerReponse(cle, stockRefuse(commande.getId(), "RUPTURE"));
        // (témoin envoyé après : une fois traité, les doublons l'ont forcément été aussi)
        Commande temoin = enBase("victor", 1, AUJOURD_HUI);
        envoyerReponse(temoin.getId().toString(), stockRefuse(temoin.getId(), "RUPTURE"));
        attendre(() -> statut(temoin) == StatutCommande.REFUSEE, "le traitement du témoin");

        // Alors seule la première réponse compte
        Commande apres = commandes.findById(commande.getId()).orElseThrow();
        assertThat(apres.getStatut()).isEqualTo(StatutCommande.CONFIRMEE);
        assertThat(apres.getNomProduit()).isEqualTo("Figurine Evil Ed");
        assertThat(apres.getPrixUnitaireCentimes()).isEqualTo(8990);
    }

    @Test
    @DisplayName("Un message invalide ou une commande inconnue est ignoré sans bloquer les suivants")
    void messageInvalide() throws Exception {
        Commande commande = enBase("lucie", 1, AUJOURD_HUI);
        String cle = commande.getId().toString();

        envoyerReponse(cle, "ceci n'est pas du JSON");
        envoyerReponse(cle, stockReserve(commande.getId(), "Sans prix", 8990).replace("\"prixUnitaireCentimes\": 8990,", ""));
        envoyerReponse(cle, stockRefuse(commande.getId(), "MOTIF_INVENTE"));
        envoyerReponse(cle, stockRefuse(commande.getId(), "RUPTURE").replace("StockRefuse", "StockPerdu"));
        envoyerReponse(cle, stockReserve(UUID.randomUUID(), "Commande inconnue", 8990));
        assertThat(statut(commande)).isEqualTo(StatutCommande.EN_ATTENTE);

        envoyerReponse(cle, stockRefuse(commande.getId(), "RUPTURE"));
        attendre(() -> statut(commande) == StatutCommande.REFUSEE, "le traitement du message valide");
        assertThat(commandes.findById(commande.getId()).orElseThrow().getMotifRefus()).isEqualTo(MotifRefus.RUPTURE);
    }

    private StatutCommande statut(Commande commande) {
        return commandes.findById(commande.getId()).orElseThrow().getStatut();
    }

    /** Réponse StockReserve telle que publiée par le catalogue. */
    private static String stockReserve(UUID commandeId, String nom, int prix) {
        return """
                {"type": "StockReserve", "evenementId": "%s", "commandeId": "%s", "nomProduit": "%s",
                 "prixUnitaireCentimes": %d, "quantite": 2, "date": "2026-12-28T10:00:02Z"}
                """.formatted(UUID.randomUUID(), commandeId, nom, prix);
    }

    /** Réponse StockRefuse telle que publiée par le catalogue. */
    private static String stockRefuse(UUID commandeId, String motif) {
        return """
                {"type": "StockRefuse", "evenementId": "%s", "commandeId": "%s", "motif": "%s",
                 "date": "2026-12-28T10:00:02Z"}
                """.formatted(UUID.randomUUID(), commandeId, motif);
    }
}
