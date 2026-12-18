package com.petitemaison.troc.unit;

import com.petitemaison.troc.dto.SansCoordonneesValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SansCoordonneesValidatorTest {

    private final SansCoordonneesValidator validateur = new SansCoordonneesValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "Figurine Freddy Krueger NECA, 18 cm",
            "Coffret DVD Halloween 1978, 4 disques, boîte d'origine",
            "Fanzine Mad Movies n° 12 de 1984, très bon état",
            "Échange contre un Blu-ray de The Thing (1982)"
    })
    void unTexteSansCoordonneesEstAccepte(String texte) {
        assertThat(validateur.isValid(texte, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Contactez-moi : julie.durand@mail.fr",
            "écrivez à julie (at) mail.fr",
            "Appelez le 06 12 34 56 78",
            "tel 0612345678",
            "WhatsApp +33612345678",
            "mon numéro : 06.12.34.56.78",
            "mon numéro : 06-12-34-56-78",
            "plus de photos sur https://exemple.com/annonce",
            "voir www.exemple.com"
    })
    void unTexteAvecDesCoordonneesEstRefuse(String texte) {
        assertThat(validateur.isValid(texte, null)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void unTexteTresLongEstAnalyseRapidement() {
        // Protection contre le déni de service par expression régulière (ReDoS) :
        // un texte piégé de 200 000 caractères doit être analysé en moins d'une seconde.
        String piege = "a.".repeat(50_000) + "1 ".repeat(50_000);
        org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(1),
                () -> validateur.isValid(piege, null));
    }

    @org.junit.jupiter.api.Test
    void unFauxEmailTresLongEstAnalyseRapidement() {
        // Pièges propres à l'email : longue partie locale, nombreux « @ », domaine sans point
        String piege = "a".repeat(100_000) + " @ " + "b-".repeat(50_000) + "x@".repeat(50_000);
        org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(1),
                () -> validateur.isValid(piege, null));
    }

    @org.junit.jupiter.api.Test
    void uneValeurAbsenteEstLaisseeANotBlank() {
        assertThat(validateur.isValid(null, null)).isTrue();
    }
}
