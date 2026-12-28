package com.petitemaison.catalogue.repository;

import com.petitemaison.catalogue.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    /** Quantité déjà réservée (acceptée) par ce client pour ce produit, toutes commandes confondues. */
    @Query("""
            select coalesce(sum(r.quantite), 0) from Reservation r
            where r.clientId = :clientId and r.produitId = :produitId and r.motifRefus is null
            """)
    int quantiteDejaReservee(String clientId, UUID produitId);
}
