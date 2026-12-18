package com.petitemaison.troc.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.TypeAnnonce;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Annonce envoyée par un membre (US2). L'auteur vient du JWT, jamais du corps de la requête. */
public record AnnonceRequest(
        @NotBlank @Size(min = 5, max = 100) @SansCoordonnees String titre,
        @NotBlank @Size(min = 10, max = 2000) @SansCoordonnees String description,
        @NotNull Categorie categorie,
        @NotNull TypeAnnonce type,
        @Size(max = 200) @SansCoordonnees String recherche
) {

    /** Le champ « recherché en échange » n'a de sens que pour un échange. */
    @JsonIgnore
    @AssertTrue(message = "le champ « recherché en échange » est réservé aux annonces d'échange")
    public boolean isRechercheAutorisee() {
        return recherche == null || recherche.isBlank() || type != TypeAnnonce.DON;
    }
}
