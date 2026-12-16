package com.petitemaison.notifications.unit;

import com.petitemaison.notifications.evenement.AnnoncePubliee;
import com.petitemaison.notifications.exception.NotificationIntrouvableException;
import com.petitemaison.notifications.model.Categorie;
import com.petitemaison.notifications.repository.NotificationRepository;
import com.petitemaison.notifications.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private static final Instant MAINTENANT = Instant.parse("2026-10-31T20:00:00Z");

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final NotificationService service =
            new NotificationService(repository, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Test
    void notifierExclutLAuteurEtDateLaNotification() {
        UUID annonceId = UUID.randomUUID();
        when(repository.notifierInteresses(any(), any(), any(), any(), any())).thenReturn(2);

        int crees = service.notifier(new AnnoncePubliee(UUID.randomUUID(), annonceId, "Coffret Alien",
                Categorie.FILMS, "DON", "id-lucie", MAINTENANT.minusSeconds(5)));

        assertThat(crees).isEqualTo(2);
        verify(repository).notifierInteresses(annonceId, "Coffret Alien", "FILMS", "id-lucie", MAINTENANT);
    }

    @Test
    void laTailleDePageEstBorneeA50() {
        when(repository.findByMembreIdOrderByDateCreationDesc(eq("id-victor"), any())).thenReturn(Page.empty());

        service.mesNotifications("id-victor", -1, 500);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByMembreIdOrderByDateCreationDesc(eq("id-victor"), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(NotificationService.TAILLE_MAX);
        assertThat(page.getValue().getPageNumber()).isZero();
    }

    @Test
    void marquerLueUneNotificationDUnAutreMembreLeveIntrouvable() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndMembreId(id, "id-victor")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.marquerLue(id, "id-victor"))
                .isInstanceOf(NotificationIntrouvableException.class);
    }
}
