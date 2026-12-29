package com.petitemaison.troc.repository;

import com.petitemaison.troc.model.Conversation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByAnnonceIdAndInteresseId(UUID annonceId, String interesseId);

    @Query("select c from Conversation c join fetch c.annonce where c.id = :id")
    Optional<Conversation> trouverAvecAnnonce(@Param("id") UUID id);

    /** Conversations du membre, comme auteur de l'annonce ou comme intéressé, les plus récentes d'abord. */
    @Query("""
            select c from Conversation c join fetch c.annonce a
            where a.auteurId = :membre or c.interesseId = :membre
            order by c.dateDernierMessage desc""")
    List<Conversation> duMembre(@Param("membre") String membreId, Pageable page);

    /** Messages non lus du membre, par conversation : envoyés par l'autre après sa dernière lecture. */
    @Query("""
            select new com.petitemaison.troc.repository.NonLus(c.id, count(m))
            from Message m, Conversation c join c.annonce a
            where m.conversationId = c.id and m.auteurId <> :membre
              and (a.auteurId = :membre or c.interesseId = :membre)
              and m.dateEnvoi > coalesce(case when a.auteurId = :membre then c.luParAuteur
                                              else c.luParInteresse end, :origine)
            group by c.id""")
    List<NonLus> nonLusParConversation(@Param("membre") String membreId, @Param("origine") Instant origine);
}
