package com.petitemaison.catalogue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Décision du catalogue pour une commande : stock réservé, ou refus avec son motif.
 * Une seule par commande (clé = id de la commande) : un événement reçu deux fois
 * n'est traité qu'une fois (CA9.6).
 */
@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @Column(name = "commande_id")
    private UUID commandeId;

    @Column(name = "produit_id", nullable = false)
    private UUID produitId;

    @Column(name = "client_id", nullable = false, length = 100)
    private String clientId;

    @Column(nullable = false)
    private int quantite;

    /** null : le stock a été réservé. */
    @Enumerated(EnumType.STRING)
    @Column(name = "motif_refus", length = 30)
    private MotifRefus motifRefus;

    @Column(nullable = false)
    private Instant date;

    protected Reservation() {
        // requis par JPA
    }

    private Reservation(UUID commandeId, UUID produitId, String clientId, int quantite, MotifRefus motifRefus,
                        Instant date) {
        this.commandeId = commandeId;
        this.produitId = produitId;
        this.clientId = clientId;
        this.quantite = quantite;
        this.motifRefus = motifRefus;
        this.date = date;
    }

    public static Reservation acceptee(UUID commandeId, UUID produitId, String clientId, int quantite,
                                       Instant maintenant) {
        return new Reservation(commandeId, produitId, clientId, quantite, null, maintenant);
    }

    public static Reservation refusee(UUID commandeId, UUID produitId, String clientId, int quantite,
                                      MotifRefus motif, Instant maintenant) {
        return new Reservation(commandeId, produitId, clientId, quantite, motif, maintenant);
    }

    public boolean estAcceptee() {
        return motifRefus == null;
    }

    public UUID getCommandeId() {
        return commandeId;
    }

    public UUID getProduitId() {
        return produitId;
    }

    public String getClientId() {
        return clientId;
    }

    public int getQuantite() {
        return quantite;
    }

    public MotifRefus getMotifRefus() {
        return motifRefus;
    }

    public Instant getDate() {
        return date;
    }
}
