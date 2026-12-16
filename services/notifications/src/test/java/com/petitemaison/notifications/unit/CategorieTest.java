package com.petitemaison.notifications.unit;

import com.petitemaison.notifications.model.Categorie;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Les catégories sont dupliquées dans les services troc et notifications (pas de librairie
 * partagée). Ce test fige la liste du backlog : une modification d'un côté le fait échouer,
 * ce qui rappelle de modifier l'autre service (et la contrainte CHECK de la base).
 */
class CategorieTest {

    @Test
    void lesCategoriesSontCellesDuBacklogDansLeMemeOrdreQueTroc() {
        assertThat(Arrays.stream(Categorie.values()).map(Enum::name))
                .containsExactly("FIGURINES", "FILMS", "BANDES_DESSINEES", "JEUX_DE_SOCIETE", "GOODIES", "FANZINES");
    }
}
