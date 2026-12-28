package com.petitemaison.catalogue.service;

import com.petitemaison.catalogue.evenement.CommandeCreee;
import com.petitemaison.catalogue.evenement.Outbox;
import com.petitemaison.catalogue.evenement.StockRefuse;
import com.petitemaison.catalogue.evenement.StockReserve;
import com.petitemaison.catalogue.model.MotifRefus;
import com.petitemaison.catalogue.model.Produit;
import com.petitemaison.catalogue.model.Reservation;
import com.petitemaison.catalogue.repository.ProduitRepository;
import com.petitemaison.catalogue.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Étape « réserver le stock » de la saga (US9, ADR 002). Tout se fait dans une transaction :
 * stock, décision et réponse dans l'outbox sont enregistrés ensemble ou pas du tout.
 */
@Service
public class ReservationService {

    private final ProduitRepository produits;
    private final ReservationRepository reservations;
    private final Outbox outbox;
    private final Clock horloge;

    public ReservationService(ProduitRepository produits, ReservationRepository reservations, Outbox outbox,
                              Clock horloge) {
        this.produits = produits;
        this.reservations = reservations;
        this.outbox = outbox;
        this.horloge = horloge;
    }

    /**
     * Réserve le stock de la commande, ou la refuse avec un motif.
     *
     * @return la décision prise, ou vide si cette commande a déjà été traitée (doublon, CA9.6)
     */
    @Transactional
    public Optional<Reservation> traiter(CommandeCreee commande) {
        // Verrou sur le produit d'abord : les commandes simultanées passent une par une (CA9.5)
        Optional<Produit> produit = produits.trouverPourReservation(commande.produitId());
        if (reservations.existsById(commande.commandeId())) {
            return Optional.empty();
        }
        Instant maintenant = Instant.now(horloge);
        if (produit.isEmpty()) {
            return Optional.of(refuser(commande, MotifRefus.PRODUIT_INCONNU, maintenant));
        }
        Produit p = produit.get();
        int dejaReserve = reservations.quantiteDejaReservee(commande.clientId(), commande.produitId());
        if (dejaReserve + commande.quantite() > p.getLimiteParClient()) {
            return Optional.of(refuser(commande, MotifRefus.LIMITE_PAR_CLIENT, maintenant));
        }
        if (!p.peutFournir(commande.quantite())) {
            return Optional.of(refuser(commande, MotifRefus.RUPTURE, maintenant));
        }
        p.reserver(commande.quantite());
        Reservation reservation = reservations.save(Reservation.acceptee(commande.commandeId(),
                commande.produitId(), commande.clientId(), commande.quantite(), maintenant));
        outbox.stockReserve(StockReserve.de(commande.commandeId(), p.getNom(), p.getPrixCentimes(),
                commande.quantite(), maintenant));
        return Optional.of(reservation);
    }

    private Reservation refuser(CommandeCreee commande, MotifRefus motif, Instant maintenant) {
        Reservation refus = reservations.save(Reservation.refusee(commande.commandeId(), commande.produitId(),
                commande.clientId(), commande.quantite(), motif, maintenant));
        outbox.stockRefuse(StockRefuse.de(commande.commandeId(), motif, maintenant));
        return refus;
    }
}
