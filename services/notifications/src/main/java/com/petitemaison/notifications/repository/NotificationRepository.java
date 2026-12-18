package com.petitemaison.notifications.repository;

import com.petitemaison.notifications.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByMembreIdOrderByDateCreationDesc(String membreId, Pageable page);

    long countByMembreIdAndLueFalse(String membreId);

    /** Une notification n'est visible que par son destinataire (CA5.4). */
    Optional<Notification> findByIdAndMembreId(UUID id, String membreId);

    /**
     * Une notification par membre intéressé par la catégorie, sauf l'auteur (CA5.1 à CA5.3),
     * en une seule requête quel que soit le nombre de membres.
     * ON CONFLICT : un événement reçu deux fois ne crée pas de doublon (CA5.5).
     *
     * @return le nombre de notifications créées
     */
    @Modifying
    @Query(value = """
            INSERT INTO notification (id, membre_id, annonce_id, titre, categorie, lue, date_creation)
            SELECT gen_random_uuid(), ci.membre_id, :annonceId, :titre, :categorie, FALSE, :date
            FROM centre_interet ci
            WHERE ci.categorie = :categorie AND ci.membre_id <> :auteurId
            ON CONFLICT (membre_id, annonce_id) DO NOTHING
            """, nativeQuery = true)
    int notifierInteresses(@Param("annonceId") UUID annonceId, @Param("titre") String titre,
                           @Param("categorie") String categorie, @Param("auteurId") String auteurId,
                           @Param("date") Instant date);
}
