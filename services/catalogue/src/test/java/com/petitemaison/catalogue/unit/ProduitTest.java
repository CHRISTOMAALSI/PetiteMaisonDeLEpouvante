package com.petitemaison.catalogue.unit;

import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Règles du produit, sans Spring ni base. */
class ProduitTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-28T10:00:00Z");

    @Test
    void unNouveauProduitPorteSesValeursEtNAPasDImage() {
        Produit produit = figurine(100);

        assertThat(produit.getId()).isNotNull();
        assertThat(produit.getStock()).isEqualTo(100);
        assertThat(produit.isExclusif()).isTrue();
        assertThat(produit.getLimiteParClient()).isEqualTo(2);
        assertThat(produit.getImageId()).isNull();
        assertThat(produit.getDateCreation()).isEqualTo(MAINTENANT);
    }

    @Test
    void leStockPeutEtreRegleMaisJamaisNegatif() {
        Produit produit = figurine(100);

        produit.reglerStock(0);
        assertThat(produit.getStock()).isZero();

        assertThatThrownBy(() -> produit.reglerStock(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(produit.getStock()).isZero();
        assertThatThrownBy(() -> figurine(-5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changerDImageRemplaceLaReference() {
        Produit produit = figurine(10);
        UUID image = UUID.randomUUID();

        produit.changerImage(image);

        assertThat(produit.getImageId()).isEqualTo(image);
    }

    @Test
    void laReservationRetireLaQuantiteDuStockSansJamaisLeRendreNegatif() {
        Produit produit = figurine(3);

        assertThat(produit.peutFournir(3)).isTrue();
        assertThat(produit.peutFournir(4)).isFalse();
        produit.reserver(2);
        assertThat(produit.getStock()).isEqualTo(1);

        assertThatThrownBy(() -> produit.reserver(2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> produit.reserver(0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(produit.getStock()).isEqualTo(1);
    }

    private static Produit figurine(int stock) {
        return Produit.creer("Figurine Evil Ed n°1", "Figurine exclusive en résine, numérotée",
                Categorie.FIGURINES, 8990, stock, true, 2, MAINTENANT);
    }
}
