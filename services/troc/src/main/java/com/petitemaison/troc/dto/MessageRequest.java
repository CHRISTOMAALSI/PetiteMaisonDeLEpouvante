package com.petitemaison.troc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Message envoyé dans une conversation (US15). Sans coordonnées, comme les annonces :
 * l'échange s'organise sur la plateforme, qui protège les membres.
 */
public record MessageRequest(
        @NotBlank @Size(max = 1000)
        @SansCoordonnees(message = "les coordonnées (email, téléphone, lien) sont interdites dans un message")
        String texte
) {
}
