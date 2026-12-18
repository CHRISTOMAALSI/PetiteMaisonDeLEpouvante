package com.petitemaison.troc.acceptation;

import com.jayway.jsonpath.JsonPath;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.StatutAnnonce;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import java.util.UUID;

import static com.petitemaison.troc.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US2 — publier une annonce")
class US2PublierAnnonceTest extends AcceptationBase {

    private static final String ANNONCE_VALIDE = """
            {"titre": "Figurine Jason Voorhees", "description": "Figurine NECA de 18 cm, boîte d'origine",
             "categorie": "FIGURINES", "type": "ECHANGE", "recherche": "Une figurine Michael Myers"}
            """;

    @Test
    @DisplayName("CA2.1 — un membre publie une annonce valide : statut PUBLIEE, son pseudo comme auteur, visible dans la liste")
    void ca21() throws Exception {
        // Étant donné un membre connecté (lucie)
        // Quand il publie une annonce valide
        String corps = mockMvc.perform(post("/troc/annonces").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON).content(ANNONCE_VALIDE))
                // Alors elle est créée, avec son adresse dans l'en-tête Location
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/troc/annonces/")))
                .andExpect(jsonPath("$.auteur").value("lucie"))
                .andExpect(jsonPath("$.auteurId").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        // Et elle est enregistrée au statut PUBLIEE, avec l'auteur du JWT
        UUID id = UUID.fromString(JsonPath.read(corps, "$.id"));
        Annonce enregistree = repository.findById(id).orElseThrow();
        assertThat(enregistree.getStatut()).isEqualTo(StatutAnnonce.PUBLIEE);
        assertThat(enregistree.getAuteurId()).isEqualTo("id-lucie");
        assertThat(enregistree.getAuteurPseudo()).isEqualTo("lucie");

        // Et elle apparaît dans la liste publique (US1)
        mockMvc.perform(get("/troc/annonces"))
                .andExpect(jsonPath("$.contenu[0].titre").value("Figurine Jason Voorhees"));
    }

    @Test
    @DisplayName("CA2.1 — derrière la gateway, l'adresse de l'annonce créée est l'adresse publique")
    void ca21DerriereLaGateway() throws Exception {
        // Étant donné une requête transmise par la gateway (en-têtes X-Forwarded-*)
        // Quand un membre publie
        mockMvc.perform(post("/troc/annonces").with(membre("lucie"))
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "api.petitemaison.local")
                        .header("X-Forwarded-Port", "443")
                        .header("X-Forwarded-Prefix", "/api")
                        .contentType(MediaType.APPLICATION_JSON).content(ANNONCE_VALIDE))
                // Alors le lien renvoyé passe par la gateway, pas par l'adresse interne du service
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.startsWith("https://api.petitemaison.local/api/troc/annonces/")));
    }

    @Test
    @DisplayName("CA2.2 — un visiteur non connecté ne peut pas publier (401)")
    void ca22() throws Exception {
        // Étant donné un visiteur sans jeton
        // Quand il tente de publier, alors 401 et rien n'est enregistré
        mockMvc.perform(post("/troc/annonces")
                        .contentType(MediaType.APPLICATION_JSON).content(ANNONCE_VALIDE))
                .andExpect(status().isUnauthorized());
        assertThat(repository.count()).isZero();
    }

    @Test
    @DisplayName("CA2.3 — un champ absent ou hors limites est refusé (400) avec un message par champ")
    void ca23() throws Exception {
        // Étant donné un membre connecté
        // Quand il publie une annonce au titre trop court, sans description ni catégorie,
        // et avec un « recherché en échange » sur un don
        String invalide = """
                {"titre": "Ok", "type": "DON", "recherche": "Un masque de Scream"}
                """;
        mockMvc.perform(post("/troc/annonces").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalide))
                // Alors 400, avec un message pour chaque champ en erreur
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.titre").exists())
                .andExpect(jsonPath("$.erreurs.description").exists())
                .andExpect(jsonPath("$.erreurs.categorie").exists())
                .andExpect(jsonPath("$.erreurs.rechercheAutorisee").exists())
                .andExpect(jsonPath("$.erreurs.type").doesNotExist());
        assertThat(repository.count()).isZero();
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "\"titre\": \"Écrivez-moi : lucie@mail.fr\"",
            "\"description\": \"Appelez-moi au 06 12 34 56 78 pour en parler\"",
            "\"recherche\": \"voir https://exemple.com/ma-liste\""
    })
    @DisplayName("CA2.4 — un email, un téléphone ou un lien dans le titre, la description ou la recherche est refusé (400)")
    void ca24(String champPiege) throws Exception {
        // Étant donné un membre connecté
        // Quand un champ texte contient des coordonnées
        String champ = champPiege.substring(1, champPiege.indexOf('"', 1));
        String annonce = ANNONCE_VALIDE.replaceFirst("\"" + champ + "\": \"[^\"]*\"", champPiege);
        mockMvc.perform(post("/troc/annonces").with(membre("lucie"))
                        .contentType(MediaType.APPLICATION_JSON).content(annonce))
                // Alors 400 sur ce champ
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs." + champ).value(containsString("coordonnées")));
        assertThat(repository.count()).isZero();
    }
}
