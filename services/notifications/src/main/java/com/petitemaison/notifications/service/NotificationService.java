package com.petitemaison.notifications.service;

import com.petitemaison.notifications.dto.MesNotificationsResponse;
import com.petitemaison.notifications.dto.NotificationResponse;
import com.petitemaison.notifications.evenement.AnnoncePubliee;
import com.petitemaison.notifications.exception.NotificationIntrouvableException;
import com.petitemaison.notifications.model.Notification;
import com.petitemaison.notifications.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    public static final int TAILLE_PAR_DEFAUT = 20;
    public static final int TAILLE_MAX = 50;

    private final NotificationRepository repository;
    private final Clock horloge;

    public NotificationService(NotificationRepository repository, Clock horloge) {
        this.repository = repository;
        this.horloge = horloge;
    }

    /** CA5.1 à CA5.3 et CA5.5 : une notification par membre intéressé, sauf l'auteur, sans doublon. */
    @Transactional
    public int notifier(AnnoncePubliee evenement) {
        return repository.notifierInteresses(evenement.annonceId(), evenement.titre(),
                evenement.categorie().name(), evenement.auteurId(), Instant.now(horloge));
    }

    /** CA5.4 : uniquement les siennes, les plus récentes d'abord, avec le nombre de non lues. */
    @Transactional(readOnly = true)
    public MesNotificationsResponse mesNotifications(String membreId, int page, int taille) {
        PageRequest demande = PageRequest.of(Math.max(page, 0), Math.clamp(taille, 1, TAILLE_MAX));
        Page<Notification> resultat = repository.findByMembreIdOrderByDateCreationDesc(membreId, demande);
        return new MesNotificationsResponse(resultat.map(NotificationResponse::depuis).getContent(),
                resultat.getNumber(), resultat.getSize(), resultat.getTotalElements(), resultat.getTotalPages(),
                repository.countByMembreIdAndLueFalse(membreId));
    }

    /** CA5.4 : marquer comme lue l'une de SES notifications ; celle d'un autre membre = introuvable. */
    @Transactional
    public void marquerLue(UUID id, String membreId) {
        repository.findByIdAndMembreId(id, membreId)
                .orElseThrow(() -> new NotificationIntrouvableException(id))
                .marquerLue();
    }
}
