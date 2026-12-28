package com.petitemaison.catalogue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * Produit vendu par la boutique. Les règles de stock sont portées par l'entité ;
 * la base les garantit aussi (contraintes CHECK), dernier rempart contre la survente.
 */
@Entity
@Table(name = "produit")
public class Produit {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Categorie categorie;

    @Column(name = "prix_centimes", nullable = false)
    private int prixCentimes;

    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private boolean exclusif;

    @Column(name = "limite_par_client", nullable = false)
    private int limiteParClient;

    /** Image courante : référence seule, les octets restent dans image_produit. */
    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    /** Verrou optimiste : deux gestionnaires ne peuvent pas s'écraser mutuellement. */
    @Version
    private Long version;

    protected Produit() {
        // requis par JPA
    }

    private Produit(String nom, String description, Categorie categorie, int prixCentimes, int stock,
                    boolean exclusif, int limiteParClient, Instant dateCreation) {
        this.id = UUID.randomUUID();
        this.nom = nom;
        this.description = description;
        this.categorie = categorie;
        this.prixCentimes = prixCentimes;
        this.exclusif = exclusif;
        this.limiteParClient = limiteParClient;
        this.dateCreation = dateCreation;
        reglerStock(stock);
    }

    public static Produit creer(String nom, String description, Categorie categorie, int prixCentimes, int stock,
                                boolean exclusif, int limiteParClient, Instant maintenant) {
        return new Produit(nom, description, categorie, prixCentimes, stock, exclusif, limiteParClient, maintenant);
    }

    /**
     * Réapprovisionnement ou inventaire : le gestionnaire fixe le stock disponible.
     *
     * @throws IllegalArgumentException si le stock est négatif
     */
    public void reglerStock(int nouveauStock) {
        if (nouveauStock < 0) {
            throw new IllegalArgumentException("Le stock ne peut pas être négatif : " + nouveauStock);
        }
        this.stock = nouveauStock;
    }

    /** Le stock couvre-t-il la quantité demandée ? */
    public boolean peutFournir(int quantite) {
        return quantite <= stock;
    }

    /**
     * Réservation d'une commande : le stock diminue de la quantité commandée (CA9.1).
     *
     * @throws IllegalArgumentException si la quantité n'est pas positive ou dépasse le stock
     */
    public void reserver(int quantite) {
        if (quantite < 1 || !peutFournir(quantite)) {
            throw new IllegalArgumentException("Réservation impossible : " + quantite + " demandé(s), "
                    + stock + " en stock");
        }
        this.stock -= quantite;
    }

    /** Remplace l'image : la nouvelle a toujours un nouvel identifiant. */
    public void changerImage(UUID nouvelleImageId) {
        this.imageId = nouvelleImageId;
    }

    public UUID getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public String getDescription() {
        return description;
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public int getPrixCentimes() {
        return prixCentimes;
    }

    public int getStock() {
        return stock;
    }

    public boolean isExclusif() {
        return exclusif;
    }

    public int getLimiteParClient() {
        return limiteParClient;
    }

    public UUID getImageId() {
        return imageId;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }
}
