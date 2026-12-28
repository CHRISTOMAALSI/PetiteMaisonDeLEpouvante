package com.petitemaison.catalogue.repository;

import jakarta.persistence.LockModeType;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface ProduitRepository extends JpaRepository<Produit, UUID> {

    Page<Produit> findAllByOrderByDateCreationDesc(Pageable page);

    Page<Produit> findByCategorieOrderByDateCreationDesc(Categorie categorie, Pageable page);

    /**
     * Lecture avec verrou (SELECT ... FOR UPDATE) : les réservations simultanées d'un même
     * produit passent l'une après l'autre, le stock ne peut pas être vendu deux fois (CA9.5).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Produit p where p.id = :id")
    Optional<Produit> trouverPourReservation(UUID id);
}
