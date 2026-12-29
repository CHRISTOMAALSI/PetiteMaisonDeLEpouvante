package com.petitemaison.troc.model;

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
 * Objet proposé par un membre à la communauté, en échange ou en don.
 * Les règles d'état (publication, retrait, clôture) sont portées par l'entité elle-même.
 */
@Entity
@Table(name = "annonce")
public class Annonce {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String titre;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Categorie categorie;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TypeAnnonce type;

    /** Ce que l'auteur souhaite recevoir (échange uniquement). */
    @Column(length = 200)
    private String recherche;

    /** Identifiant Keycloak de l'auteur (claim « sub ») : jamais exposé par l'API. */
    @Column(name = "auteur_id", nullable = false, length = 64)
    private String auteurId;

    @Column(name = "auteur_pseudo", nullable = false)
    private String auteurPseudo;

    @Column(name = "date_publication", nullable = false)
    private Instant datePublication;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutAnnonce statut;

    // Traçabilité de la modération (CA3.1)
    @Column(name = "motif_retrait", length = 500)
    private String motifRetrait;

    @Column(name = "date_retrait")
    private Instant dateRetrait;

    @Column(name = "moderateur_id", length = 64)
    private String moderateurId;

    /** Clôture par l'auteur (US12). */
    @Column(name = "date_cloture")
    private Instant dateCloture;

    /** Photo facultative (US13), servie à part ; null si l'annonce n'en a pas. */
    @Column(name = "image_id")
    private UUID imageId;

    /** Verrou optimiste : deux retraits simultanés ne peuvent pas s'écraser. */
    @Version
    private Long version;

    protected Annonce() {
        // requis par JPA
    }

    private Annonce(String titre, String description, Categorie categorie, TypeAnnonce type,
                    String recherche, String auteurId, String auteurPseudo, Instant datePublication) {
        this.id = UUID.randomUUID();
        this.titre = titre;
        this.description = description;
        this.categorie = categorie;
        this.type = type;
        this.recherche = recherche;
        this.auteurId = auteurId;
        this.auteurPseudo = auteurPseudo;
        this.datePublication = datePublication;
        this.statut = StatutAnnonce.PUBLIEE;
    }

    /** Nouvelle annonce, publiée immédiatement. */
    public static Annonce publier(String titre, String description, Categorie categorie, TypeAnnonce type,
                                  String recherche, String auteurId, String auteurPseudo, Instant maintenant) {
        return new Annonce(titre, description, categorie, type, recherche, auteurId, auteurPseudo, maintenant);
    }

    /**
     * Retrait par la modération. Le motif, la date et le modérateur sont conservés.
     *
     * @throws IllegalStateException si l'annonce n'est plus publiée (déjà retirée, ou clôturée)
     */
    public void retirer(String motif, String moderateurId, Instant maintenant) {
        if (statut != StatutAnnonce.PUBLIEE) {
            throw new IllegalStateException("Seule une annonce publiée peut être retirée : " + id);
        }
        this.statut = StatutAnnonce.RETIREE;
        this.motifRetrait = motif;
        this.moderateurId = moderateurId;
        this.dateRetrait = maintenant;
    }

    /**
     * Clôture par l'auteur, quand l'objet a trouvé preneur.
     *
     * @throws IllegalStateException si l'annonce n'est plus publiée
     */
    public void cloturer(Instant maintenant) {
        if (statut != StatutAnnonce.PUBLIEE) {
            throw new IllegalStateException("Seule une annonce publiée peut être clôturée : " + id);
        }
        this.statut = StatutAnnonce.CLOTUREE;
        this.dateCloture = maintenant;
    }

    /**
     * Nouvelle photo (US13), qui remplace la précédente.
     *
     * @throws IllegalStateException si l'annonce n'est plus publiée
     */
    public void changerPhoto(UUID nouvelleImageId) {
        if (statut != StatutAnnonce.PUBLIEE) {
            throw new IllegalStateException("Seule une annonce publiée peut recevoir une photo : " + id);
        }
        this.imageId = nouvelleImageId;
    }

    public boolean estDe(String membreId) {
        return auteurId.equals(membreId);
    }

    public boolean estPubliee() {
        return statut == StatutAnnonce.PUBLIEE;
    }

    public UUID getId() {
        return id;
    }

    public String getTitre() {
        return titre;
    }

    public String getDescription() {
        return description;
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public TypeAnnonce getType() {
        return type;
    }

    public String getRecherche() {
        return recherche;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public String getAuteurPseudo() {
        return auteurPseudo;
    }

    public Instant getDatePublication() {
        return datePublication;
    }

    public StatutAnnonce getStatut() {
        return statut;
    }

    public String getMotifRetrait() {
        return motifRetrait;
    }

    public Instant getDateRetrait() {
        return dateRetrait;
    }

    public String getModerateurId() {
        return moderateurId;
    }

    public Instant getDateCloture() {
        return dateCloture;
    }

    public UUID getImageId() {
        return imageId;
    }
}
