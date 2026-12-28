package com.petitemaison.catalogue.repository;

import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.Produit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProduitRepository extends JpaRepository<Produit, UUID> {

    Page<Produit> findAllByOrderByDateCreationDesc(Pageable page);

    Page<Produit> findByCategorieOrderByDateCreationDesc(Categorie categorie, Pageable page);
}
