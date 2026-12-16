package com.petitemaison.notifications.evenement;

import com.petitemaison.notifications.model.Categorie;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement reçu du service troc sur le topic « troc.annonces » (contrat défini dans le backlog).
 * Les champs inconnus éventuels (ajoutés plus tard par troc) sont ignorés.
 */
public record AnnoncePubliee(
        UUID evenementId,
        UUID annonceId,
        String titre,
        Categorie categorie,
        String type,
        String auteurId,
        Instant date
) {

    public static final String TOPIC = "troc.annonces";

    /** Champs indispensables pour créer les notifications. */
    public boolean estComplet() {
        return evenementId != null && annonceId != null && titre != null && !titre.isBlank()
                && categorie != null && auteurId != null && !auteurId.isBlank();
    }
}
