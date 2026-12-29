package com.petitemaison.troc.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Conversation privée entre l'auteur d'une annonce et un membre intéressé (US15).
 * Seuls ces deux membres y participent ; on n'y répond plus quand l'annonce n'est plus publiée.
 */
@Entity
@Table(name = "conversation")
public class Conversation {

    static final int LONGUEUR_APERCU = 100;

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    /** Identifiant Keycloak du membre intéressé : jamais exposé par l'API. */
    @Column(name = "interesse_id", nullable = false, length = 64)
    private String interesseId;

    @Column(name = "interesse_pseudo", nullable = false)
    private String interessePseudo;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_dernier_message", nullable = false)
    private Instant dateDernierMessage;

    @Column(nullable = false, length = LONGUEUR_APERCU)
    private String apercu;

    @Column(name = "lu_par_auteur")
    private Instant luParAuteur;

    @Column(name = "lu_par_interesse")
    private Instant luParInteresse;

    protected Conversation() {
        // requis par JPA
    }

    private Conversation(Annonce annonce, String interesseId, String interessePseudo, Instant maintenant) {
        this.id = UUID.randomUUID();
        this.annonce = annonce;
        this.interesseId = interesseId;
        this.interessePseudo = interessePseudo;
        this.dateCreation = maintenant;
        this.dateDernierMessage = maintenant;
        this.apercu = "";
    }

    /**
     * Nouvelle conversation à propos d'une annonce publiée, ouverte par un autre membre que son auteur.
     *
     * @throws IllegalStateException si l'annonce n'est plus publiée ou si le membre en est l'auteur
     */
    public static Conversation ouvrir(Annonce annonce, String interesseId, String interessePseudo,
                                      Instant maintenant) {
        if (!annonce.estPubliee()) {
            throw new IllegalStateException("Annonce non publiée : " + annonce.getId());
        }
        if (annonce.estDe(interesseId)) {
            throw new IllegalStateException("L'auteur ne peut pas se contacter lui-même : " + annonce.getId());
        }
        return new Conversation(annonce, interesseId, interessePseudo, maintenant);
    }

    public boolean estParticipant(String membreId) {
        return annonce.estDe(membreId) || interesseId.equals(membreId);
    }

    /** On ne répond plus quand l'annonce est clôturée ou retirée ; le fil reste lisible. */
    public boolean estOuverte() {
        return annonce.estPubliee();
    }

    /**
     * Nouveau message d'un participant. Son auteur a, de fait, lu la conversation jusque-là.
     *
     * @throws IllegalStateException si la conversation est fermée ou si le membre n'y participe pas
     */
    public Message ecrire(String auteurId, String texte, Instant maintenant) {
        if (!estParticipant(auteurId)) {
            throw new IllegalStateException("Le membre ne participe pas à la conversation " + id);
        }
        if (!estOuverte()) {
            throw new IllegalStateException("Conversation fermée : " + id);
        }
        this.dateDernierMessage = maintenant;
        this.apercu = texte.length() <= LONGUEUR_APERCU ? texte : texte.substring(0, LONGUEUR_APERCU - 1) + "…";
        marquerLu(auteurId, maintenant);
        return new Message(id, auteurId, texte, maintenant);
    }

    /** Le participant a lu les messages envoyés jusqu'à cette date (jamais de retour en arrière). */
    public void marquerLu(String membreId, Instant jusqua) {
        if (annonce.estDe(membreId)) {
            luParAuteur = plusRecent(luParAuteur, jusqua);
        } else if (interesseId.equals(membreId)) {
            luParInteresse = plusRecent(luParInteresse, jusqua);
        }
    }

    /** Pseudo de l'autre participant, vu par ce membre. */
    public String correspondantDe(String membreId) {
        return annonce.estDe(membreId) ? interessePseudo : annonce.getAuteurPseudo();
    }

    /** Pseudo de l'auteur d'un message. */
    public String pseudoDe(String auteurId) {
        return annonce.estDe(auteurId) ? annonce.getAuteurPseudo() : interessePseudo;
    }

    private static Instant plusRecent(Instant actuel, Instant nouveau) {
        return actuel == null || nouveau.isAfter(actuel) ? nouveau : actuel;
    }

    public UUID getId() {
        return id;
    }

    public Annonce getAnnonce() {
        return annonce;
    }

    public String getInteresseId() {
        return interesseId;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public Instant getDateDernierMessage() {
        return dateDernierMessage;
    }

    public String getApercu() {
        return apercu;
    }

    public Instant getLuParAuteur() {
        return luParAuteur;
    }

    public Instant getLuParInteresse() {
        return luParInteresse;
    }
}
