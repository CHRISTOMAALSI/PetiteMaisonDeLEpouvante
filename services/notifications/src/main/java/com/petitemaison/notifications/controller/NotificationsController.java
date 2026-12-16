package com.petitemaison.notifications.controller;

import com.petitemaison.notifications.dto.CentresInteretRequest;
import com.petitemaison.notifications.dto.CentresInteretResponse;
import com.petitemaison.notifications.dto.MesNotificationsResponse;
import com.petitemaison.notifications.service.CentresInteretService;
import com.petitemaison.notifications.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * API des notifications, réservée aux membres (SecurityConfig).
 * Le membre est TOUJOURS celui du jeton (claim « sub »), jamais un paramètre de la requête :
 * personne ne peut lire ou modifier les données d'un autre (CA4.4, CA5.4).
 */
@RestController
@RequestMapping("/notifications")
public class NotificationsController {

    private final CentresInteretService centresInteret;
    private final NotificationService notifications;

    public NotificationsController(CentresInteretService centresInteret, NotificationService notifications) {
        this.centresInteret = centresInteret;
        this.notifications = notifications;
    }

    @GetMapping("/centres-interet")
    public CentresInteretResponse mesCentresInteret(@AuthenticationPrincipal Jwt jwt) {
        return new CentresInteretResponse(centresInteret.lister(jwt.getSubject()));
    }

    @PutMapping("/centres-interet")
    public CentresInteretResponse remplacerCentresInteret(@Valid @RequestBody CentresInteretRequest demande,
                                                          @AuthenticationPrincipal Jwt jwt) {
        return new CentresInteretResponse(centresInteret.remplacer(jwt.getSubject(), demande.categories()));
    }

    @GetMapping("/mes-notifications")
    public MesNotificationsResponse mesNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + NotificationService.TAILLE_PAR_DEFAUT) int taille,
            @AuthenticationPrincipal Jwt jwt) {
        return notifications.mesNotifications(jwt.getSubject(), page, taille);
    }

    @PostMapping("/mes-notifications/{id}/lue")
    public ResponseEntity<Void> marquerLue(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        notifications.marquerLue(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
