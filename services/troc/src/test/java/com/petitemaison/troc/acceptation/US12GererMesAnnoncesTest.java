package com.petitemaison.troc.acceptation;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.model.TypeAnnonce;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static com.petitemaison.troc.JetonsSimules.membre;
import static com.petitemaison.troc.JetonsSimules.moderateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US12 — gérer mes annonces")
class US12GererMesAnnoncesTest extends AcceptationBase {

    private static final Instant AVANT_HIER = Instant.parse("2026-10-29T20:00:00Z");

    @Test
    @DisplayName("CA12.1 — le membre voit toutes ses annonces, quel que soit leur statut, avec le motif d'un retrait mais sans le modérateur")
    void ca121() throws Exception {
        // Étant donné trois annonces de lucie (publiée, clôturée, retirée) et une annonce de victor
        enBase("Figurine Pinhead", Categorie.FIGURINES, AUJOURD_HUI);
        Annonce cloturee = enBase("DVD Suspiria", Categorie.FILMS, HIER);
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);
        Annonce retiree = enBase("Masque contrefait", Categorie.GOODIES, AVANT_HIER);
        retiree.retirer("Objet contrefait, signalé par plusieurs membres", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);
        repository.save(Annonce.publier("BD Creepshow", "Description de test assez longue",
                Categorie.BANDES_DESSINEES, TypeAnnonce.DON, null, "id-victor", "victor", AUJOURD_HUI));

        // Quand lucie consulte ses annonces
        // Alors elle voit les trois siennes, les plus récentes d'abord, et pas celle de victor
        mockMvc.perform(get("/troc/mes-annonces").with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(3)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Figurine Pinhead"))
                .andExpect(jsonPath("$.contenu[0].statut").value("PUBLIEE"))
                .andExpect(jsonPath("$.contenu[1].statut").value("CLOTUREE"))
                .andExpect(jsonPath("$.contenu[1].dateCloture").exists())
                .andExpect(jsonPath("$.contenu[2].statut").value("RETIREE"))
                .andExpect(jsonPath("$.contenu[2].motifRetrait")
                        .value("Objet contrefait, signalé par plusieurs membres"))
                // Ni l'identité du modérateur ni l'identifiant interne de l'auteur
                .andExpect(jsonPath("$.contenu[2]", not(hasKey("moderateurId"))))
                .andExpect(jsonPath("$.contenu[2]", not(hasKey("auteurId"))));
    }

    @Test
    @DisplayName("CA12.2 — l'auteur clôture son annonce : elle disparaît de la consultation publique")
    void ca122() throws Exception {
        // Étant donné une annonce publiée de lucie
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);

        // Quand lucie la clôture
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/cloture").with(membre("lucie")))
                .andExpect(status().isNoContent());

        // Alors elle est CLOTUREE, datée, sans trace de modération
        Annonce cloturee = repository.findById(annonce.getId()).orElseThrow();
        assertThat(cloturee.getStatut()).isEqualTo(StatutAnnonce.CLOTUREE);
        assertThat(cloturee.getDateCloture()).isNotNull();
        assertThat(cloturee.getModerateurId()).isNull();

        // Et elle n'apparaît plus pour le public, ni dans la liste ni en détail
        mockMvc.perform(get("/troc/annonces"))
                .andExpect(jsonPath("$.contenu", hasSize(0)));
        mockMvc.perform(get("/troc/annonces/" + annonce.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA12.3 — un autre membre, même modérateur, ne peut pas clôturer l'annonce (403) ; sans jeton : 401")
    void ca123() throws Exception {
        // Étant donné une annonce publiée de lucie
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        String url = "/troc/annonces/" + annonce.getId() + "/cloture";

        // Quand victor, puis un modérateur, tentent de la clôturer, alors 403
        mockMvc.perform(post(url).with(membre("victor"))).andExpect(status().isForbidden());
        mockMvc.perform(post(url).with(moderateur("moderateur"))).andExpect(status().isForbidden());

        // Et sans jeton : 401 (y compris pour la liste de ses annonces)
        mockMvc.perform(post(url)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/troc/mes-annonces")).andExpect(status().isUnauthorized());

        // L'annonce reste publiée
        assertThat(repository.findById(annonce.getId()).orElseThrow().getStatut())
                .isEqualTo(StatutAnnonce.PUBLIEE);
    }

    @Test
    @DisplayName("CA12.4 — clôturer une annonce inexistante, déjà clôturée ou retirée est refusé (404)")
    void ca124() throws Exception {
        // Étant donné une annonce clôturée et une annonce retirée de lucie
        Annonce cloturee = enBase("DVD Suspiria", Categorie.FILMS, HIER);
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);
        Annonce retiree = enBase("Masque contrefait", Categorie.GOODIES, HIER);
        retiree.retirer("Objet contrefait, signalé par plusieurs membres", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);

        // Quand elle tente de les clôturer, ou de clôturer une annonce inexistante, alors 404
        for (UUID id : new UUID[]{cloturee.getId(), retiree.getId(), UUID.randomUUID()}) {
            mockMvc.perform(post("/troc/annonces/" + id + "/cloture").with(membre("lucie")))
                    .andExpect(status().isNotFound());
        }

        // Et la trace du retrait est intacte
        assertThat(repository.findById(retiree.getId()).orElseThrow().getMotifRetrait())
                .isEqualTo("Objet contrefait, signalé par plusieurs membres");
    }
}
