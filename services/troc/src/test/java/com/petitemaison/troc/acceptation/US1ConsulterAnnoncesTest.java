package com.petitemaison.troc.acceptation;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US1 — consulter les annonces")
class US1ConsulterAnnoncesTest extends AcceptationBase {

    @Test
    @DisplayName("CA1.1 — un visiteur voit les annonces publiées, les plus récentes d'abord, par pages de 20 (50 au maximum)")
    void ca11() throws Exception {
        // Étant donné 60 annonces publiées
        for (int i = 0; i < 60; i++) {
            enBase("Annonce numéro " + i, Categorie.FIGURINES, HIER.plusSeconds(i));
        }

        // Quand un visiteur non connecté consulte la liste
        // Alors il obtient la première page de 20, la plus récente en tête
        mockMvc.perform(get("/troc/annonces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(20)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Annonce numéro 59"))
                .andExpect(jsonPath("$.contenu[19].titre").value("Annonce numéro 40"))
                .andExpect(jsonPath("$.totalElements").value(60))
                .andExpect(jsonPath("$.totalPages").value(3));

        // Et une taille de page supérieure à 50 est ramenée à 50
        mockMvc.perform(get("/troc/annonces").param("taille", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(50)))
                .andExpect(jsonPath("$.taille").value(50));
    }

    @Test
    @DisplayName("CA1.2 — le filtre par catégorie ne renvoie que cette catégorie")
    void ca12() throws Exception {
        // Étant donné des annonces de plusieurs catégories
        enBase("Figurine Chucky", Categorie.FIGURINES, HIER);
        enBase("Coffret Scream", Categorie.FILMS, AUJOURD_HUI);
        enBase("Figurine Annabelle", Categorie.FIGURINES, AUJOURD_HUI);

        // Quand le visiteur filtre sur FIGURINES
        // Alors seules les figurines sont renvoyées
        mockMvc.perform(get("/troc/annonces").param("categorie", "FIGURINES"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(2)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Figurine Annabelle"))
                .andExpect(jsonPath("$.contenu[1].titre").value("Figurine Chucky"));

        // Et une catégorie inconnue est refusée
        mockMvc.perform(get("/troc/annonces").param("categorie", "VINYLES"))
                .andExpect(status().isBadRequest());

        // Et les catégories sont publiques, avec leur libellé
        mockMvc.perform(get("/troc/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[2].code").value("BANDES_DESSINEES"))
                .andExpect(jsonPath("$[2].libelle").value("Bandes dessinées"));
    }

    @Test
    @DisplayName("CA1.3 — une annonce retirée n'apparaît ni dans la liste ni en détail (404)")
    void ca13() throws Exception {
        // Étant donné une annonce retirée par la modération, et une autre publiée
        Annonce retiree = enBase("Fausse figurine", Categorie.FIGURINES, AUJOURD_HUI);
        retiree.retirer("Contrefaçon signalée par la communauté", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);
        enBase("Vraie figurine", Categorie.FIGURINES, HIER);

        // Quand le visiteur consulte la liste, alors elle n'y figure pas
        mockMvc.perform(get("/troc/annonces"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(1)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Vraie figurine"));

        // Quand il consulte son détail, alors 404 (comme une annonce inexistante)
        mockMvc.perform(get("/troc/annonces/" + retiree.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("CA1.4 — le visiteur voit le pseudo de l'auteur, jamais son identifiant interne")
    void ca14() throws Exception {
        // Étant donné une annonce publiée par lucie
        Annonce annonce = enBase("Figurine Pennywise", Categorie.FIGURINES, AUJOURD_HUI);

        // Quand le visiteur la consulte
        // Alors il voit « lucie », sans identifiant interne ni donnée de modération
        mockMvc.perform(get("/troc/annonces/" + annonce.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titre").value("Figurine Pennywise"))
                .andExpect(jsonPath("$.auteur").value("lucie"))
                .andExpect(jsonPath("$.auteurId").doesNotExist())
                .andExpect(jsonPath("$.auteurPseudo").doesNotExist())
                .andExpect(jsonPath("$.statut").doesNotExist())
                .andExpect(jsonPath("$.moderateurId").doesNotExist());
    }
}
