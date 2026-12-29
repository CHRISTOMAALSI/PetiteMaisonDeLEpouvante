package com.petitemaison.troc.repository;

import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AnnonceRepository extends JpaRepository<Annonce, UUID> {

    Page<Annonce> findByStatutOrderByDatePublicationDesc(StatutAnnonce statut, Pageable page);

    Page<Annonce> findByStatutAndCategorieOrderByDatePublicationDesc(StatutAnnonce statut, Categorie categorie,
                                                                     Pageable page);

    Page<Annonce> findByAuteurIdOrderByDatePublicationDesc(String auteurId, Pageable page);

    Optional<Annonce> findByIdAndStatut(UUID id, StatutAnnonce statut);

    /** CA13.4 : une photo n'est servie que si son annonce est dans ce statut (publiée). */
    boolean existsByImageIdAndStatut(UUID imageId, StatutAnnonce statut);
}
