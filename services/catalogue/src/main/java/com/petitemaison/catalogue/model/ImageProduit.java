package com.petitemaison.catalogue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Image d'un produit, déjà réencodée (ADR 003) : jamais le fichier envoyé tel quel.
 * Immuable : une nouvelle photo crée une nouvelle image.
 */
@Entity
@Table(name = "image_produit")
public class ImageProduit {

    @Id
    private UUID id;

    @Column(name = "type_contenu", nullable = false, length = 30)
    private String typeContenu;

    @Column(nullable = false)
    private int taille;

    @Column(nullable = false)
    private byte[] contenu;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    protected ImageProduit() {
        // requis par JPA
    }

    public ImageProduit(String typeContenu, byte[] contenu, Instant dateCreation) {
        this.id = UUID.randomUUID();
        this.typeContenu = typeContenu;
        this.contenu = contenu.clone();
        this.taille = contenu.length;
        this.dateCreation = dateCreation;
    }

    public UUID getId() {
        return id;
    }

    public String getTypeContenu() {
        return typeContenu;
    }

    public int getTaille() {
        return taille;
    }

    public byte[] getContenu() {
        return contenu.clone();
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
