package com.petitemaison.notifications.dto;

import com.petitemaison.notifications.model.Categorie;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

/** Nouvelle liste complète des centres d'intérêt (remplace la précédente, CA4.2). Vide = aucun. */
public record CentresInteretRequest(
        @NotNull Set<@NotNull Categorie> categories
) {
}
