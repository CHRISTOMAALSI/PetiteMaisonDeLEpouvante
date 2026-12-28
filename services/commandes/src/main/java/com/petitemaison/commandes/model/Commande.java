package com.petitemaison.commandes.model;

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
 * Commande d'un client, sur un seul produit. Son statut n'évolue qu'une fois :
 * EN_ATTENTE, puis CONFIRMEE ou REFUSEE selon la réponse du catalogue (saga, ADR 002).
 * Cette règle rend la saga idempotente : un événement reçu deux fois ne change rien.
 */
@Entity
@Table(name = "commande")
public class Commande {

    public static final int QUANTITE_MAX = 10;

    @Id
    private UUID id;

    /** Identifiant Keycloak du client (claim « sub ») : jamais saisi, toujours issu du jeton. */
    @Column(name = "client_id", nullable = false, length = 64)
    private String clientId;

    @Column(name = "produit_id", nullable = false)
    private UUID produitId;

    @Column(nullable = false)
    private int quantite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutCommande statut;

    // Fixés par le catalogue à la réservation, jamais par le client
    @Column(name = "nom_produit", length = 100)
    private String nomProduit;

    @Column(name = "prix_unitaire_centimes")
    private Integer prixUnitaireCentimes;

    @Column(name = "montant_centimes")
    private Integer montantCentimes;

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_refus", length = 20)
    private MotifRefus motifRefus;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_mise_a_jour", nullable = false)
    private Instant dateMiseAJour;

    @Version
    private Long version;

    protected Commande() {
        // requis par JPA
    }

    private Commande(String clientId, UUID produitId, int quantite, Instant maintenant) {
        if (quantite < 1 || quantite > QUANTITE_MAX) {
            throw new IllegalArgumentException("Quantité hors limites : " + quantite);
        }
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.produitId = produitId;
        this.quantite = quantite;
        this.statut = StatutCommande.EN_ATTENTE;
        this.dateCreation = maintenant;
        this.dateMiseAJour = maintenant;
    }

    /** Nouvelle commande, en attente de la réponse du catalogue. */
    public static Commande passer(String clientId, UUID produitId, int quantite, Instant maintenant) {
        return new Commande(clientId, produitId, quantite, maintenant);
    }

    /**
     * Stock réservé (StockReserve) : le paiement simulé est toujours accepté, la commande est confirmée
     * avec le nom et le prix donnés par le catalogue.
     *
     * @return false si la commande n'était plus en attente (événement en double : rien ne change)
     */
    public boolean confirmer(String nomProduit, int prixUnitaireCentimes, Instant maintenant) {
        if (statut != StatutCommande.EN_ATTENTE) {
            return false;
        }
        if (prixUnitaireCentimes <= 0) {
            throw new IllegalArgumentException("Prix unitaire invalide : " + prixUnitaireCentimes);
        }
        this.statut = StatutCommande.CONFIRMEE;
        this.nomProduit = nomProduit;
        this.prixUnitaireCentimes = prixUnitaireCentimes;
        this.montantCentimes = Math.multiplyExact(prixUnitaireCentimes, quantite);
        this.dateMiseAJour = maintenant;
        return true;
    }

    /**
     * Stock refusé (StockRefuse).
     *
     * @return false si la commande n'était plus en attente (événement en double : rien ne change)
     */
    public boolean refuser(MotifRefus motif, Instant maintenant) {
        if (statut != StatutCommande.EN_ATTENTE) {
            return false;
        }
        this.statut = StatutCommande.REFUSEE;
        this.motifRefus = motif;
        this.dateMiseAJour = maintenant;
        return true;
    }

    public boolean estDe(String membreId) {
        return clientId.equals(membreId);
    }

    public UUID getId() {
        return id;
    }

    public String getClientId() {
        return clientId;
    }

    public UUID getProduitId() {
        return produitId;
    }

    public int getQuantite() {
        return quantite;
    }

    public StatutCommande getStatut() {
        return statut;
    }

    public String getNomProduit() {
        return nomProduit;
    }

    public Integer getPrixUnitaireCentimes() {
        return prixUnitaireCentimes;
    }

    public Integer getMontantCentimes() {
        return montantCentimes;
    }

    public MotifRefus getMotifRefus() {
        return motifRefus;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public Instant getDateMiseAJour() {
        return dateMiseAJour;
    }
}
