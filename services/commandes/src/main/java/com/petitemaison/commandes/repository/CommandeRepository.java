package com.petitemaison.commandes.repository;

import com.petitemaison.commandes.model.Commande;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CommandeRepository extends JpaRepository<Commande, UUID> {

    Page<Commande> findByClientIdOrderByDateCreationDesc(String clientId, Pageable page);

    Optional<Commande> findByIdAndClientId(UUID id, String clientId);
}
