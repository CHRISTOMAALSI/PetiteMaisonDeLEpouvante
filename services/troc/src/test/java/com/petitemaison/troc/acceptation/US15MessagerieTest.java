package com.petitemaison.troc.acceptation;

import com.jayway.jsonpath.JsonPath;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.UUID;

import static com.petitemaison.troc.JetonsSimules.membre;
import static com.petitemaison.troc.JetonsSimules.moderateur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US15 — contacter l'auteur d'une annonce")
class US15MessagerieTest extends AcceptationBase {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    @DisplayName("CA15.1 — un membre contacte l'auteur : la conversation est créée avec son message ; recontacter reprend la même ; sans jeton : 401")
    void ca151() throws Exception {
        // Étant donné une annonce publiée de lucie
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);

        // Quand victor la contacte
        String id = contacter(annonce.getId(), membre("victor"), "Bonjour, la figurine est toujours disponible ?")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/messages")))
                .andExpect(jsonPath("$.annonceTitre").value("Figurine Pinhead"))
                .andExpect(jsonPath("$.correspondant").value("lucie"))
                .andExpect(jsonPath("$.jeSuisAuteur").value(false))
                .andExpect(jsonPath("$.ouverte").value(true))
                .andExpect(jsonPath("$.apercu").value("Bonjour, la figurine est toujours disponible ?"))
                // Ni l'identifiant interne de l'auteur, ni celui du membre intéressé
                .andExpect(jsonPath("$", not(hasKey("interesseId"))))
                .andReturn().getResponse().getContentAsString().transform(this::idDe);

        // Et quand il la recontacte, le message s'ajoute à la même conversation
        String id2 = contacter(annonce.getId(), membre("victor"), "Je peux passer samedi au magasin.")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString().transform(this::idDe);
        assertThat(id2).isEqualTo(id);
        assertThat(conversations.count()).isEqualTo(1);
        assertThat(messages.count()).isEqualTo(2);

        // Sans jeton : 401
        mockMvc.perform(post("/troc/annonces/" + annonce.getId() + "/conversations")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texte\":\"Bonjour\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA15.2 — l'auteur ne peut pas se contacter (400) ; annonce inexistante, clôturée ou retirée : 404")
    void ca152() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        Annonce cloturee = enBase("DVD Suspiria", Categorie.FILMS, HIER);
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);
        Annonce retiree = enBase("Masque contrefait", Categorie.GOODIES, HIER);
        retiree.retirer("Objet contrefait", "id-moderateur", AUJOURD_HUI);
        repository.save(retiree);

        contacter(annonce.getId(), membre("lucie"), "Je me contacte moi-même")
                .andExpect(status().isBadRequest());
        for (UUID id : new UUID[]{cloturee.getId(), retiree.getId(), UUID.randomUUID()}) {
            contacter(id, membre("victor"), "Toujours disponible ?").andExpect(status().isNotFound());
        }
        assertThat(conversations.count()).isZero();
    }

    @Test
    @DisplayName("CA15.3 — les deux membres voient la conversation, lisent le fil et répondent ; la lecture remet les non-lus à zéro")
    void ca153() throws Exception {
        // Étant donné victor qui a contacté lucie au sujet de son annonce
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        String id = idDe(contacter(annonce.getId(), membre("victor"), "Toujours disponible ?")
                .andReturn().getResponse().getContentAsString());

        // Quand lucie consulte ses conversations, alors elle voit celle de victor, avec un message non lu
        mockMvc.perform(get("/troc/conversations").with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].correspondant").value("victor"))
                .andExpect(jsonPath("$[0].jeSuisAuteur").value(true))
                .andExpect(jsonPath("$[0].nonLus").value(1));
        mockMvc.perform(get("/troc/conversations/non-lus").with(membre("lucie")))
                .andExpect(jsonPath("$.nonLus").value(1));

        // Quand elle ouvre le fil, alors elle lit le message, et il n'est plus compté comme non lu
        mockMvc.perform(get("/troc/conversations/" + id + "/messages").with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages", hasSize(1)))
                .andExpect(jsonPath("$.messages[0].auteur").value("victor"))
                .andExpect(jsonPath("$.messages[0].deMoi").value(false))
                .andExpect(jsonPath("$.messages[0].texte").value("Toujours disponible ?"));
        mockMvc.perform(get("/troc/conversations/non-lus").with(membre("lucie")))
                .andExpect(jsonPath("$.nonLus").value(0));

        // Quand elle répond, alors victor a un message non lu, et le fil contient les deux messages dans l'ordre
        repondre(id, membre("lucie"), "Oui ! Passez samedi au magasin d'Angoulême.")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.auteur").value("lucie"))
                .andExpect(jsonPath("$.deMoi").value(true));
        mockMvc.perform(get("/troc/conversations").with(membre("victor")))
                .andExpect(jsonPath("$[0].nonLus").value(1))
                .andExpect(jsonPath("$[0].apercu").value("Oui ! Passez samedi au magasin d'Angoulême."));
        mockMvc.perform(get("/troc/conversations/" + id + "/messages").with(membre("victor")))
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[0].deMoi").value(true))
                .andExpect(jsonPath("$.messages[1].auteur").value("lucie"));
        mockMvc.perform(get("/troc/conversations/non-lus").with(membre("victor")))
                .andExpect(jsonPath("$.nonLus").value(0));
    }

    @Test
    @DisplayName("CA15.4 — un autre membre, même modérateur, ne voit pas la conversation et ne peut pas y écrire (404)")
    void ca154() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        String id = idDe(contacter(annonce.getId(), membre("victor"), "Toujours disponible ?")
                .andReturn().getResponse().getContentAsString());

        for (JwtRequestPostProcessor intrus : new JwtRequestPostProcessor[]{membre("marc"), moderateur("moderateur")}) {
            mockMvc.perform(get("/troc/conversations").with(intrus)).andExpect(jsonPath("$", hasSize(0)));
            mockMvc.perform(get("/troc/conversations/" + id + "/messages").with(intrus))
                    .andExpect(status().isNotFound());
            repondre(id, intrus, "Je m'invite").andExpect(status().isNotFound());
        }
        // Une conversation inexistante répond pareil
        mockMvc.perform(get("/troc/conversations/" + UUID.randomUUID() + "/messages").with(membre("victor")))
                .andExpect(status().isNotFound());
        // Sans jeton : 401
        mockMvc.perform(get("/troc/conversations")).andExpect(status().isUnauthorized());
        assertThat(messages.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("CA15.5 — un message vide, trop long ou contenant des coordonnées est refusé (400), avec un message par champ")
    void ca155() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);

        for (String texte : new String[]{"   ", "a".repeat(1001), "Appelez-moi au 06 12 34 56 78",
                "Écrivez à victor@exemple.fr", "Voir www.exemple.fr"}) {
            contacter(annonce.getId(), membre("victor"), texte)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erreurs.texte").exists());
        }
        assertThat(conversations.count()).isZero();
    }

    @Test
    @DisplayName("CA15.6 — annonce clôturée ou retirée : la conversation reste lisible mais on n'y répond plus (409)")
    void ca156() throws Exception {
        Annonce annonce = enBase("Figurine Pinhead", Categorie.FIGURINES, HIER);
        String id = idDe(contacter(annonce.getId(), membre("victor"), "Toujours disponible ?")
                .andReturn().getResponse().getContentAsString());
        Annonce cloturee = repository.findById(annonce.getId()).orElseThrow();
        cloturee.cloturer(AUJOURD_HUI);
        repository.save(cloturee);

        mockMvc.perform(get("/troc/conversations/" + id + "/messages").with(membre("lucie")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation.ouverte").value(false))
                .andExpect(jsonPath("$.messages", hasSize(1)));
        repondre(id, membre("lucie"), "Finalement c'est parti").andExpect(status().isConflict());
        repondre(id, membre("victor"), "Dommage").andExpect(status().isConflict());
        assertThat(messages.count()).isEqualTo(1);
    }

    private ResultActions contacter(UUID annonceId, JwtRequestPostProcessor qui, String texte) throws Exception {
        return mockMvc.perform(post("/troc/annonces/" + annonceId + "/conversations").with(qui)
                .contentType(MediaType.APPLICATION_JSON).content(corps(texte)));
    }

    private ResultActions repondre(String conversationId, JwtRequestPostProcessor qui, String texte)
            throws Exception {
        return mockMvc.perform(post("/troc/conversations/" + conversationId + "/messages").with(qui)
                .contentType(MediaType.APPLICATION_JSON).content(corps(texte)));
    }

    private String corps(String texte) {
        return json.writeValueAsString(Map.of("texte", texte));
    }

    private String idDe(String reponse) {
        return JsonPath.read(reponse, "$.id");
    }
}
