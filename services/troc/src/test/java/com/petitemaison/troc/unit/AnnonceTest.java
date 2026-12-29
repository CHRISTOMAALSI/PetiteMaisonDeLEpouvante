package com.petitemaison.troc.unit;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.model.TypeAnnonce;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Règles d'état de l'annonce, sans Spring ni base. */
class AnnonceTest {

    private static final Instant PUBLICATION = Instant.parse("2026-10-31T20:00:00Z");
    private static final Instant RETRAIT = Instant.parse("2026-11-01T09:00:00Z");

    @Test
    void uneNouvelleAnnonceEstPubliee() {
        Annonce annonce = annonce();

        assertThat(annonce.getId()).isNotNull();
        assertThat(annonce.getStatut()).isEqualTo(StatutAnnonce.PUBLIEE);
        assertThat(annonce.estPubliee()).isTrue();
        assertThat(annonce.getDatePublication()).isEqualTo(PUBLICATION);
        assertThat(annonce.getMotifRetrait()).isNull();
    }

    @Test
    void leRetraitConserveMotifDateEtModerateur() {
        Annonce annonce = annonce();

        annonce.retirer("Objet contrefait, signalé par plusieurs membres", "id-moderateur", RETRAIT);

        assertThat(annonce.getStatut()).isEqualTo(StatutAnnonce.RETIREE);
        assertThat(annonce.estPubliee()).isFalse();
        assertThat(annonce.getMotifRetrait()).isEqualTo("Objet contrefait, signalé par plusieurs membres");
        assertThat(annonce.getDateRetrait()).isEqualTo(RETRAIT);
        assertThat(annonce.getModerateurId()).isEqualTo("id-moderateur");
    }

    @Test
    void uneAnnonceNePeutPasEtreRetireeDeuxFois() {
        Annonce annonce = annonce();
        annonce.retirer("Premier retrait pour contrefaçon", "id-moderateur", RETRAIT);

        assertThatThrownBy(() -> annonce.retirer("Second retrait, refusé", "id-autre", RETRAIT))
                .isInstanceOf(IllegalStateException.class);
        assertThat(annonce.getModerateurId()).isEqualTo("id-moderateur");
    }

    @Test
    void laClotureParLAuteurEstDateeSansTraceDeModeration() {
        Annonce annonce = annonce();

        annonce.cloturer(RETRAIT);

        assertThat(annonce.getStatut()).isEqualTo(StatutAnnonce.CLOTUREE);
        assertThat(annonce.estPubliee()).isFalse();
        assertThat(annonce.getDateCloture()).isEqualTo(RETRAIT);
        assertThat(annonce.getMotifRetrait()).isNull();
        assertThat(annonce.getModerateurId()).isNull();
    }

    @Test
    void seuleUneAnnoncePublieePeutEtreCloturee() {
        Annonce cloturee = annonce();
        cloturee.cloturer(RETRAIT);
        Annonce retiree = annonce();
        retiree.retirer("Objet contrefait, signalé par plusieurs membres", "id-moderateur", RETRAIT);

        assertThatThrownBy(() -> cloturee.cloturer(RETRAIT)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> retiree.cloturer(RETRAIT)).isInstanceOf(IllegalStateException.class);
        assertThat(retiree.getStatut()).isEqualTo(StatutAnnonce.RETIREE);
    }

    @Test
    void uneAnnonceClotureeNePeutPlusEtreRetiree() {
        Annonce annonce = annonce();
        annonce.cloturer(RETRAIT);

        assertThatThrownBy(() -> annonce.retirer("Retrait après clôture", "id-moderateur", RETRAIT))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void seuleUneAnnoncePublieePeutRecevoirUnePhoto() {
        Annonce annonce = annonce();
        UUID photo = UUID.randomUUID();
        annonce.changerPhoto(photo);
        assertThat(annonce.getImageId()).isEqualTo(photo);

        annonce.cloturer(RETRAIT);
        assertThatThrownBy(() -> annonce.changerPhoto(UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
        assertThat(annonce.getImageId()).isEqualTo(photo);
    }

    @Test
    void lAuteurEstReconnuParSonIdentifiant() {
        Annonce annonce = annonce();

        assertThat(annonce.estDe("id-lucie")).isTrue();
        assertThat(annonce.estDe("id-victor")).isFalse();
    }

    private static Annonce annonce() {
        return Annonce.publier("Figurine Pinhead", "Figurine Hellraiser, boîte d'origine",
                Categorie.FIGURINES, TypeAnnonce.ECHANGE, "Un Chucky", "id-lucie", "lucie", PUBLICATION);
    }
}
