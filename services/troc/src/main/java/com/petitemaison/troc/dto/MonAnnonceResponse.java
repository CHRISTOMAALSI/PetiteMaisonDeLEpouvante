package com.petitemaison.troc.dto;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.model.TypeAnnonce;

import java.time.Instant;
import java.util.UUID;

/**
 * Annonce vue par son auteur (US12) : avec son statut, et le motif si la modération
 * l'a retirée. L'identité du modérateur n'est jamais exposée.
 */
public record MonAnnonceResponse(
        UUID id,
        String titre,
        Categorie categorie,
        TypeAnnonce type,
        StatutAnnonce statut,
        Instant datePublication,
        Instant dateCloture,
        Instant dateRetrait,
        String motifRetrait
) {

    public static MonAnnonceResponse depuis(Annonce annonce) {
        return new MonAnnonceResponse(annonce.getId(), annonce.getTitre(), annonce.getCategorie(),
                annonce.getType(), annonce.getStatut(), annonce.getDatePublication(), annonce.getDateCloture(),
                annonce.getDateRetrait(), annonce.getMotifRetrait());
    }
}
