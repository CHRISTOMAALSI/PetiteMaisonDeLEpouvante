package com.petitemaison.notifications.dto;

import java.util.List;

/** Une page de notifications, les plus récentes d'abord, et le nombre total de non lues (CA5.4). */
public record MesNotificationsResponse(
        List<NotificationResponse> contenu,
        int page,
        int taille,
        long totalElements,
        int totalPages,
        long nonLues
) {
}
