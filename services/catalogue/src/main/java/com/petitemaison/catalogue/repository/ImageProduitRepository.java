package com.petitemaison.catalogue.repository;

import com.petitemaison.catalogue.model.ImageProduit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ImageProduitRepository extends JpaRepository<ImageProduit, UUID> {
}
