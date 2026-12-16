package com.petitemaison.troc.dto;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.TypeAnnonce;

import java.time.Instant;
import java.util.UUID;

/**
 * Annonce telle que vue par le public (CA1.4) : le pseudo de l'auteur,
 * jamais son identifiant interne ni les données de modération.
 */
public record AnnonceResponse(
        UUID id,
        String titre,
        String description,
        Categorie categorie,
        TypeAnnonce type,
        String recherche,
        String auteur,
        Instant datePublication
) {

    public static AnnonceResponse depuis(Annonce annonce) {
        return new AnnonceResponse(annonce.getId(), annonce.getTitre(), annonce.getDescription(),
                annonce.getCategorie(), annonce.getType(), annonce.getRecherche(),
                annonce.getAuteurPseudo(), annonce.getDatePublication());
    }
}
