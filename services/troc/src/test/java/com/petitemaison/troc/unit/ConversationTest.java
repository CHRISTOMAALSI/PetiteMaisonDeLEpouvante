package com.petitemaison.troc.unit;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.Conversation;
import com.petitemaison.troc.model.Message;
import com.petitemaison.troc.model.TypeAnnonce;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Règles de la conversation (US15), sans base de données. */
class ConversationTest {

    private static final Instant T0 = Instant.parse("2026-10-31T20:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    private final Annonce annonce = Annonce.publier("Figurine Pinhead", "Description de test assez longue",
            Categorie.FIGURINES, TypeAnnonce.DON, null, "id-lucie", "lucie", T0);

    @Test
    void seulsLAuteurEtLeMembreInteresseParticipent() {
        Conversation c = Conversation.ouvrir(annonce, "id-victor", "victor", T0);

        assertThat(c.estParticipant("id-lucie")).isTrue();
        assertThat(c.estParticipant("id-victor")).isTrue();
        assertThat(c.estParticipant("id-marc")).isFalse();
        assertThat(c.correspondantDe("id-lucie")).isEqualTo("victor");
        assertThat(c.correspondantDe("id-victor")).isEqualTo("lucie");
        assertThat(c.pseudoDe("id-lucie")).isEqualTo("lucie");
        assertThat(c.pseudoDe("id-victor")).isEqualTo("victor");
    }

    @Test
    void lAuteurNePeutPasSeContacterNiContacterSurUneAnnonceFermee() {
        assertThatThrownBy(() -> Conversation.ouvrir(annonce, "id-lucie", "lucie", T0))
                .isInstanceOf(IllegalStateException.class);
        annonce.cloturer(T1);
        assertThatThrownBy(() -> Conversation.ouvrir(annonce, "id-victor", "victor", T1))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void ecrireMetAJourLApercuEtMarqueLuPourSonAuteur() {
        Conversation c = Conversation.ouvrir(annonce, "id-victor", "victor", T0);

        Message m = c.ecrire("id-victor", "x".repeat(150), T1);

        assertThat(m.getConversationId()).isEqualTo(c.getId());
        assertThat(m.getDateEnvoi()).isEqualTo(T1);
        assertThat(c.getDateDernierMessage()).isEqualTo(T1);
        assertThat(c.getApercu()).hasSize(100).endsWith("…");
        assertThat(c.getLuParInteresse()).isEqualTo(T1);
        assertThat(c.getLuParAuteur()).isNull();
    }

    @Test
    void onNEcritPlusDansUneConversationFermeeNiSansYParticiper() {
        Conversation c = Conversation.ouvrir(annonce, "id-victor", "victor", T0);

        assertThatThrownBy(() -> c.ecrire("id-marc", "Je m'invite", T1)).isInstanceOf(IllegalStateException.class);
        annonce.cloturer(T1);
        assertThat(c.estOuverte()).isFalse();
        assertThatThrownBy(() -> c.ecrire("id-lucie", "Trop tard", T1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void laLectureNeReculeJamaisEtIgnoreLesNonParticipants() {
        Conversation c = Conversation.ouvrir(annonce, "id-victor", "victor", T0);

        c.marquerLu("id-lucie", T1);
        c.marquerLu("id-lucie", T0);
        c.marquerLu("id-marc", T1);

        assertThat(c.getLuParAuteur()).isEqualTo(T1);
        assertThat(c.getLuParInteresse()).isNull();
    }
}
