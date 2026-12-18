package com.petitemaison.notifications.dto;

import com.petitemaison.notifications.model.Categorie;

import java.util.List;

/** Centres d'intérêt du membre connecté, dans l'ordre des catégories. */
public record CentresInteretResponse(List<Categorie> categories) {
}
