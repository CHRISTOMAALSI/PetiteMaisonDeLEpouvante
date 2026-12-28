package com.petitemaison.commandes.unit;

import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.model.MotifRefus;
import com.petitemaison.commandes.model.StatutCommande;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Règles de statut de la commande, sans Spring ni base. */
class CommandeTest {

    private static final Instant PASSEE = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant REPONSE = Instant.parse("2026-12-28T10:00:02Z");

    @Test
    void uneNouvelleCommandeEstEnAttenteSansPrix() {
        Commande commande = commande(2);

        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE);
        assertThat(commande.getPrixUnitaireCentimes()).isNull();
        assertThat(commande.getMontantCentimes()).isNull();
        assertThat(commande.getDateCreation()).isEqualTo(PASSEE);
    }

    @Test
    void laQuantiteDoitEtreComprisEntre1Et10() {
        assertThatThrownBy(() -> commande(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> commande(11)).isInstanceOf(IllegalArgumentException.class);
        assertThat(commande(10).getQuantite()).isEqualTo(10);
    }

    @Test
    void laConfirmationFixeNomPrixEtMontant() {
        Commande commande = commande(2);

        assertThat(commande.confirmer("Figurine Evil Ed n°1", 8990, REPONSE)).isTrue();

        assertThat(commande.getStatut()).isEqualTo(StatutCommande.CONFIRMEE);
        assertThat(commande.getNomProduit()).isEqualTo("Figurine Evil Ed n°1");
        assertThat(commande.getMontantCentimes()).isEqualTo(17980);
        assertThat(commande.getDateMiseAJour()).isEqualTo(REPONSE);
    }

    @Test
    void leRefusConserveLeMotif() {
        Commande commande = commande(1);

        assertThat(commande.refuser(MotifRefus.RUPTURE, REPONSE)).isTrue();

        assertThat(commande.getStatut()).isEqualTo(StatutCommande.REFUSEE);
        assertThat(commande.getMotifRefus()).isEqualTo(MotifRefus.RUPTURE);
        assertThat(commande.getMontantCentimes()).isNull();
    }

    @Test
    void leStatutNEvolueQuUneFoisUnEvenementEnDoubleNeChangeRien() {
        Commande confirmee = commande(1);
        confirmee.confirmer("Figurine", 8990, REPONSE);
        Commande refusee = commande(1);
        refusee.refuser(MotifRefus.RUPTURE, REPONSE);

        // StockReserve reçu deux fois, ou StockRefuse après une confirmation : aucun effet
        assertThat(confirmee.confirmer("Autre nom", 1, REPONSE.plusSeconds(5))).isFalse();
        assertThat(confirmee.refuser(MotifRefus.RUPTURE, REPONSE.plusSeconds(5))).isFalse();
        assertThat(refusee.confirmer("Figurine", 8990, REPONSE.plusSeconds(5))).isFalse();

        assertThat(confirmee.getStatut()).isEqualTo(StatutCommande.CONFIRMEE);
        assertThat(confirmee.getNomProduit()).isEqualTo("Figurine");
        assertThat(confirmee.getDateMiseAJour()).isEqualTo(REPONSE);
        assertThat(refusee.getStatut()).isEqualTo(StatutCommande.REFUSEE);
    }

    @Test
    void unPrixNulOuNegatifEstRefuse() {
        Commande commande = commande(1);

        assertThatThrownBy(() -> commande.confirmer("Figurine", 0, REPONSE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(commande.getStatut()).isEqualTo(StatutCommande.EN_ATTENTE);
    }

    @Test
    void leClientEstReconnuParSonIdentifiant() {
        assertThat(commande(1).estDe("id-lucie")).isTrue();
        assertThat(commande(1).estDe("id-victor")).isFalse();
    }

    private static Commande commande(int quantite) {
        return Commande.passer("id-lucie", UUID.randomUUID(), quantite, PASSEE);
    }
}
