package com.petitemaison.troc.evenement;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.TypeAnnonce;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié sur le topic « troc.annonces » à chaque nouvelle annonce (CA2.5).
 * Le service notifications s'en sert pour prévenir les membres intéressés par la catégorie.
 *
 * @param evenementId identifiant unique de l'événement : permet au consommateur d'ignorer un doublon
 * @param auteurId    identifiant interne de l'auteur, pour ne pas le notifier de sa propre annonce (CA5.2).
 *                    Ne circule qu'entre services, jamais dans l'API publique.
 */
public record AnnoncePubliee(
        UUID evenementId,
        UUID annonceId,
        String titre,
        Categorie categorie,
        TypeAnnonce type,
        String auteurId,
        Instant date
) {

    public static final String TOPIC = "troc.annonces";

    public static AnnoncePubliee depuis(Annonce annonce) {
        return new AnnoncePubliee(UUID.randomUUID(), annonce.getId(), annonce.getTitre(), annonce.getCategorie(),
                annonce.getType(), annonce.getAuteurId(), annonce.getDatePublication());
    }
}
