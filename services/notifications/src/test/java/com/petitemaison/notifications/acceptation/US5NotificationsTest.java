package com.petitemaison.notifications.acceptation;

import com.petitemaison.notifications.model.Categorie;
import com.petitemaison.notifications.model.Notification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static com.petitemaison.notifications.JetonsSimules.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("US5 — être notifié des annonces qui m'intéressent")
class US5NotificationsTest extends AcceptationBase {

    @Test
    @DisplayName("CA5.1 — un membre intéressé reçoit en moins de 10 s une notification non lue, avec le titre et un lien")
    void ca51() throws Exception {
        // Étant donné victor intéressé par les figurines
        interesse("victor", "FIGURINES");
        UUID annonceId = UUID.randomUUID();
        Instant debut = Instant.now();

        // Quand lucie publie une annonce FIGURINES
        envoyer(annonceId.toString(), evenement(UUID.randomUUID(), annonceId, "Figurine Freddy", "FIGURINES", "lucie"));

        // Alors victor reçoit une notification en moins de 10 secondes
        attendre(() -> !notificationsDe("victor").isEmpty(), "la notification de victor");
        assertThat(Duration.between(debut, Instant.now())).isLessThan(Duration.ofSeconds(10));

        // Non lue, avec le titre de l'annonce et un lien vers elle
        mockMvc.perform(get("/notifications/mes-notifications").with(membre("victor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(1)))
                .andExpect(jsonPath("$.contenu[0].titre").value("Figurine Freddy"))
                .andExpect(jsonPath("$.contenu[0].lien").value("/annonces/" + annonceId))
                .andExpect(jsonPath("$.contenu[0].lue").value(false))
                .andExpect(jsonPath("$.nonLues").value(1));
    }

    @Test
    @DisplayName("CA5.2 — un membre n'est pas notifié de sa propre annonce")
    void ca52() throws Exception {
        // Étant donné lucie intéressée par les figurines (et victor, témoin)
        interesse("lucie", "FIGURINES");
        interesse("victor", "FIGURINES");
        UUID annonceId = UUID.randomUUID();

        // Quand lucie publie elle-même une annonce FIGURINES
        envoyer(annonceId.toString(), evenement(UUID.randomUUID(), annonceId, "Figurine Chucky", "FIGURINES", "lucie"));

        // Alors l'événement est traité (victor est notifié) mais lucie ne reçoit rien
        attendre(() -> !notificationsDe("victor").isEmpty(), "le traitement de l'événement");
        assertThat(notificationsDe("lucie")).isEmpty();
    }

    @Test
    @DisplayName("CA5.3 — un membre non intéressé par la catégorie ne reçoit rien")
    void ca53() throws Exception {
        // Étant donné victor intéressé seulement par les films (et le modérateur, témoin, par les figurines)
        interesse("victor", "FILMS");
        interesse("moderateur", "FIGURINES");
        UUID annonceId = UUID.randomUUID();

        // Quand une annonce FIGURINES est publiée
        envoyer(annonceId.toString(), evenement(UUID.randomUUID(), annonceId, "Figurine Annabelle", "FIGURINES", "lucie"));

        // Alors victor ne reçoit aucune notification
        attendre(() -> !notificationsDe("moderateur").isEmpty(), "le traitement de l'événement");
        assertThat(notificationsDe("victor")).isEmpty();
    }

    @Test
    @DisplayName("CA5.4 — un membre voit uniquement ses notifications, récentes d'abord, avec le nombre de non lues, et peut en marquer une comme lue")
    void ca54() throws Exception {
        // Étant donné 3 notifications pour victor et 1 pour lucie
        Instant t = Instant.parse("2026-10-31T20:00:00Z");
        notifications.save(new Notification("id-victor", UUID.randomUUID(), "La plus ancienne", Categorie.FILMS, t));
        Notification recente = notifications.save(
                new Notification("id-victor", UUID.randomUUID(), "La plus récente", Categorie.FILMS, t.plusSeconds(120)));
        notifications.save(new Notification("id-victor", UUID.randomUUID(), "Celle du milieu", Categorie.FILMS, t.plusSeconds(60)));
        Notification deLucie = notifications.save(
                new Notification("id-lucie", UUID.randomUUID(), "Pour lucie", Categorie.GOODIES, t));

        // Quand victor consulte ses notifications
        // Alors il voit les siennes uniquement, de la plus récente à la plus ancienne, et 3 non lues
        mockMvc.perform(get("/notifications/mes-notifications").with(membre("victor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu", hasSize(3)))
                .andExpect(jsonPath("$.contenu[0].titre").value("La plus récente"))
                .andExpect(jsonPath("$.contenu[1].titre").value("Celle du milieu"))
                .andExpect(jsonPath("$.contenu[2].titre").value("La plus ancienne"))
                .andExpect(jsonPath("$.nonLues").value(3))
                .andExpect(jsonPath("$.contenu[0].membreId").doesNotExist());

        // Quand il en marque une comme lue, alors il reste 2 non lues
        mockMvc.perform(post("/notifications/mes-notifications/" + recente.getId() + "/lue").with(membre("victor")))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/notifications/mes-notifications").with(membre("victor")))
                .andExpect(jsonPath("$.contenu[0].lue").value(true))
                .andExpect(jsonPath("$.nonLues").value(2));

        // Et il ne peut pas marquer celle de lucie, ni une notification inexistante (404)
        mockMvc.perform(post("/notifications/mes-notifications/" + deLucie.getId() + "/lue").with(membre("victor")))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/notifications/mes-notifications/" + UUID.randomUUID() + "/lue").with(membre("victor")))
                .andExpect(status().isNotFound());
        assertThat(notifications.findById(deLucie.getId()).orElseThrow().isLue()).isFalse();

        // Et sans jeton : 401
        mockMvc.perform(get("/notifications/mes-notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA5.5 — un événement reçu deux fois ne crée qu'une notification par membre")
    void ca55() throws Exception {
        // Étant donné victor intéressé par les figurines
        interesse("victor", "FIGURINES");
        UUID annonceId = UUID.randomUUID();
        String evenement = evenement(UUID.randomUUID(), annonceId, "Figurine Jigsaw", "FIGURINES", "lucie");

        // Quand le même événement AnnoncePubliee est reçu deux fois
        envoyer(annonceId.toString(), evenement);
        envoyer(annonceId.toString(), evenement);
        // (puis un événement témoin, pour savoir que les deux premiers ont été traités)
        UUID temoin = UUID.randomUUID();
        envoyer(temoin.toString(), evenement(UUID.randomUUID(), temoin, "Témoin", "FIGURINES", "lucie"));

        // Alors victor n'a qu'une notification pour cette annonce
        attendre(() -> notificationsDe("victor").stream().anyMatch(n -> n.getAnnonceId().equals(temoin)),
                "le traitement des événements");
        assertThat(notificationsDe("victor")).filteredOn(n -> n.getAnnonceId().equals(annonceId)).hasSize(1);
    }

    @Test
    @DisplayName("CA5.6 — un message invalide est journalisé puis ignoré, sans bloquer les suivants")
    void ca56() throws Exception {
        // Étant donné victor intéressé par les figurines
        interesse("victor", "FIGURINES");
        UUID annonceId = UUID.randomUUID();

        // Quand arrivent des messages invalides…
        envoyer("x", "ceci n'est pas du JSON");
        envoyer("x", evenement(UUID.randomUUID(), UUID.randomUUID(), "Catégorie inconnue", "VINYLES", "lucie"));
        envoyer("x", "{\"annonceId\": \"" + UUID.randomUUID() + "\", \"categorie\": \"FIGURINES\"}");
        envoyer("x", "");
        // … puis un message valide
        envoyer(annonceId.toString(), evenement(UUID.randomUUID(), annonceId, "Figurine Leatherface", "FIGURINES", "lucie"));

        // Alors le message valide est bien traité, et les invalides n'ont rien créé
        attendre(() -> !notificationsDe("victor").isEmpty(), "le traitement du message valide");
        assertThat(notificationsDe("victor")).extracting(Notification::getAnnonceId).containsExactly(annonceId);
    }
}
