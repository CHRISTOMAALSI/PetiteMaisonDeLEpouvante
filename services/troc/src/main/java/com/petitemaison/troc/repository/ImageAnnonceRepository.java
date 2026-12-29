package com.petitemaison.troc.repository;

import com.petitemaison.troc.model.ImageAnnonce;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ImageAnnonceRepository extends JpaRepository<ImageAnnonce, UUID> {
}
