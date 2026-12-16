package com.petitemaison.notifications.service;

import com.petitemaison.notifications.model.Categorie;
import com.petitemaison.notifications.model.CentreInteret;
import com.petitemaison.notifications.repository.CentreInteretRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Centres d'intérêt d'un membre, identifié par son jeton (CA4.4). */
@Service
public class CentresInteretService {

    private final CentreInteretRepository repository;

    public CentresInteretService(CentreInteretRepository repository) {
        this.repository = repository;
    }

    /** CA4.1 : liste vide tant que le membre n'a rien choisi. */
    @Transactional(readOnly = true)
    public List<Categorie> lister(String membreId) {
        return repository.duMembre(membreId).stream()
                .map(CentreInteret::getCategorie)
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    /** CA4.2 : la nouvelle liste remplace la précédente, en une transaction. */
    @Transactional
    public List<Categorie> remplacer(String membreId, Set<Categorie> categories) {
        repository.supprimerDuMembre(membreId);
        repository.saveAll(categories.stream().map(categorie -> new CentreInteret(membreId, categorie)).toList());
        return lister(membreId);
    }
}
