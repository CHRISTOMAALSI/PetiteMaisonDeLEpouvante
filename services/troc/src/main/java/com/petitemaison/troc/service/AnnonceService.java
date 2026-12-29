package com.petitemaison.troc.service;

import com.petitemaison.troc.dto.AnnonceRequest;
import com.petitemaison.troc.dto.AnnonceResponse;
import com.petitemaison.troc.dto.MonAnnonceResponse;
import com.petitemaison.troc.dto.PageResponse;
import com.petitemaison.troc.evenement.AnnoncePubliee;
import com.petitemaison.troc.evenement.Outbox;
import com.petitemaison.troc.exception.AnnonceIntrouvableException;
import com.petitemaison.troc.exception.PasAuteurException;
import com.petitemaison.troc.image.ImageTraitee;
import com.petitemaison.troc.image.TraitementImage;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.ImageAnnonce;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.repository.AnnonceRepository;
import com.petitemaison.troc.repository.ImageAnnonceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class AnnonceService {

    public static final int TAILLE_PAR_DEFAUT = 20;
    public static final int TAILLE_MAX = 50;

    private final AnnonceRepository repository;
    private final ImageAnnonceRepository images;
    private final TraitementImage traitement;
    private final Outbox outbox;
    private final Clock horloge;

    public AnnonceService(AnnonceRepository repository, ImageAnnonceRepository images, TraitementImage traitement,
                          Outbox outbox, Clock horloge) {
        this.repository = repository;
        this.images = images;
        this.traitement = traitement;
        this.outbox = outbox;
        this.horloge = horloge;
    }

    /** CA1.1 et CA1.2 : annonces publiées, les plus récentes d'abord, filtre facultatif. */
    @Transactional(readOnly = true)
    public PageResponse<AnnonceResponse> lister(Categorie categorie, int page, int taille) {
        PageRequest demande = PageRequest.of(Math.max(page, 0), Math.clamp(taille, 1, TAILLE_MAX));
        Page<Annonce> resultat = categorie == null
                ? repository.findByStatutOrderByDatePublicationDesc(StatutAnnonce.PUBLIEE, demande)
                : repository.findByStatutAndCategorieOrderByDatePublicationDesc(StatutAnnonce.PUBLIEE, categorie,
                demande);
        return new PageResponse<>(resultat.map(AnnonceResponse::depuis).getContent(), resultat.getNumber(),
                resultat.getSize(), resultat.getTotalElements(), resultat.getTotalPages());
    }

    /** CA1.3 : une annonce retirée (ou clôturée) est invisible, comme une annonce inexistante. */
    @Transactional(readOnly = true)
    public AnnonceResponse consulter(UUID id) {
        return repository.findByIdAndStatut(id, StatutAnnonce.PUBLIEE)
                .map(AnnonceResponse::depuis)
                .orElseThrow(() -> new AnnonceIntrouvableException(id));
    }

    /**
     * CA2.1 : l'auteur est celui du JWT.
     * CA2.5 : l'événement AnnoncePubliee est enregistré dans la même transaction (outbox).
     */
    @Transactional
    public AnnonceResponse publier(AnnonceRequest demande, String auteurId, String auteurPseudo) {
        String recherche = demande.recherche() == null || demande.recherche().isBlank()
                ? null : demande.recherche().strip();
        Instant maintenant = maintenant();
        Annonce annonce = repository.save(Annonce.publier(demande.titre().strip(), demande.description().strip(),
                demande.categorie(), demande.type(), recherche, auteurId, auteurPseudo, maintenant));
        outbox.annoncePubliee(AnnoncePubliee.depuis(annonce), maintenant);
        return AnnonceResponse.depuis(annonce);
    }

    /** CA3.1 et CA3.3 : retrait tracé ; inexistante ou déjà retirée = 404. */
    @Transactional
    public void retirer(UUID id, String motif, String moderateurId) {
        Annonce annonce = repository.findByIdAndStatut(id, StatutAnnonce.PUBLIEE)
                .orElseThrow(() -> new AnnonceIntrouvableException(id));
        annonce.retirer(motif.strip(), moderateurId, maintenant());
    }

    /** CA12.1 : toutes les annonces de l'auteur, quel que soit leur statut, les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public PageResponse<MonAnnonceResponse> mesAnnonces(String auteurId, int page, int taille) {
        PageRequest demande = PageRequest.of(Math.max(page, 0), Math.clamp(taille, 1, TAILLE_MAX));
        Page<Annonce> resultat = repository.findByAuteurIdOrderByDatePublicationDesc(auteurId, demande);
        return new PageResponse<>(resultat.map(MonAnnonceResponse::depuis).getContent(), resultat.getNumber(),
                resultat.getSize(), resultat.getTotalElements(), resultat.getTotalPages());
    }

    /**
     * CA12.2 à CA12.4 : seul l'auteur clôture ; inexistante ou plus publiée = 404,
     * annonce d'un autre membre = 403.
     */
    @Transactional
    public void cloturer(UUID id, String membreId) {
        Annonce annonce = repository.findByIdAndStatut(id, StatutAnnonce.PUBLIEE)
                .orElseThrow(() -> new AnnonceIntrouvableException(id));
        if (!annonce.estDe(membreId)) {
            throw new PasAuteurException(id);
        }
        annonce.cloturer(maintenant());
    }

    /**
     * CA13.1 à CA13.3 : seul l'auteur ajoute ou remplace la photo d'une annonce publiée
     * (inexistante ou plus publiée = 404, annonce d'un autre membre = 403). Le fichier est
     * vérifié et réencodé avant tout enregistrement ; l'ancienne photo est supprimée.
     */
    @Transactional
    public AnnonceResponse changerPhoto(UUID id, String membreId, byte[] fichier) {
        Annonce annonce = repository.findByIdAndStatut(id, StatutAnnonce.PUBLIEE)
                .orElseThrow(() -> new AnnonceIntrouvableException(id));
        if (!annonce.estDe(membreId)) {
            throw new PasAuteurException(id);
        }
        ImageTraitee traitee = traitement.traiter(fichier);
        ImageAnnonce nouvelle = images.save(new ImageAnnonce(traitee.typeContenu(), traitee.contenu(), maintenant()));
        UUID ancienne = annonce.getImageId();
        annonce.changerPhoto(nouvelle.getId());
        repository.flush();
        if (ancienne != null) {
            images.deleteById(ancienne);
        }
        return AnnonceResponse.depuis(annonce);
    }

    /**
     * CA13.4 : la photo d'une annonce retirée par la modération ou clôturée n'est plus servie,
     * comme une photo inexistante. Elle reste en base avec l'annonce, pour la traçabilité.
     */
    @Transactional(readOnly = true)
    public ImageAnnonce photo(UUID imageId) {
        if (!repository.existsByImageIdAndStatut(imageId, StatutAnnonce.PUBLIEE)) {
            throw new AnnonceIntrouvableException("Photo", imageId);
        }
        return images.findById(imageId).orElseThrow(() -> new AnnonceIntrouvableException("Photo", imageId));
    }

    private Instant maintenant() {
        return Instant.now(horloge);
    }
}
