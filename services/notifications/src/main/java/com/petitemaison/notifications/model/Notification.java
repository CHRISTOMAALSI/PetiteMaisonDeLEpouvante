package com.petitemaison.notifications.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Notification d'une nouvelle annonce pour un membre intéressé par sa catégorie (US5).
 * Créée par une requête SQL groupée (NotificationRepository.notifierInteresses).
 */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "membre_id", nullable = false, length = 64)
    private String membreId;

    @Column(name = "annonce_id", nullable = false)
    private UUID annonceId;

    @Column(nullable = false, length = 100)
    private String titre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Categorie categorie;

    @Column(nullable = false)
    private boolean lue;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    protected Notification() {
        // requis par JPA
    }

    public Notification(String membreId, UUID annonceId, String titre, Categorie categorie, Instant dateCreation) {
        this.id = UUID.randomUUID();
        this.membreId = membreId;
        this.annonceId = annonceId;
        this.titre = titre;
        this.categorie = categorie;
        this.dateCreation = dateCreation;
    }

    public void marquerLue() {
        this.lue = true;
    }

    public UUID getId() {
        return id;
    }

    public String getMembreId() {
        return membreId;
    }

    public UUID getAnnonceId() {
        return annonceId;
    }

    public String getTitre() {
        return titre;
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public boolean isLue() {
        return lue;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
