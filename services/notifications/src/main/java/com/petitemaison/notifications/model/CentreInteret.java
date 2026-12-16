package com.petitemaison.notifications.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** Une catégorie qui intéresse un membre (US4). */
@Entity
@Table(name = "centre_interet")
public class CentreInteret {

    @EmbeddedId
    private Cle cle;

    protected CentreInteret() {
        // requis par JPA
    }

    public CentreInteret(String membreId, Categorie categorie) {
        this.cle = new Cle(membreId, categorie);
    }

    public Categorie getCategorie() {
        return cle.categorie;
    }

    /** Clé composée : un membre ne peut pas choisir deux fois la même catégorie. */
    @Embeddable
    public record Cle(
            @Column(name = "membre_id", length = 64) String membreId,
            @Enumerated(EnumType.STRING) @Column(length = 30) Categorie categorie
    ) {
    }
}
