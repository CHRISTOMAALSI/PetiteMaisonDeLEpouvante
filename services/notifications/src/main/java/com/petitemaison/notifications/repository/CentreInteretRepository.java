package com.petitemaison.notifications.repository;

import com.petitemaison.notifications.model.CentreInteret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CentreInteretRepository extends JpaRepository<CentreInteret, CentreInteret.Cle> {

    @Query("SELECT c FROM CentreInteret c WHERE c.cle.membreId = :membreId")
    List<CentreInteret> duMembre(@Param("membreId") String membreId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CentreInteret c WHERE c.cle.membreId = :membreId")
    void supprimerDuMembre(@Param("membreId") String membreId);
}
