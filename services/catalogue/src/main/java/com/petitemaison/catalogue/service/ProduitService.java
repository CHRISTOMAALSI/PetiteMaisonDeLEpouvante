package com.petitemaison.catalogue.service;

import com.petitemaison.catalogue.dto.PageResponse;
import com.petitemaison.catalogue.dto.ProduitRequest;
import com.petitemaison.catalogue.dto.ProduitResponse;
import com.petitemaison.catalogue.exception.ProduitIntrouvableException;
import com.petitemaison.catalogue.image.ImageTraitee;
import com.petitemaison.catalogue.image.TraitementImage;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.ImageProduit;
import com.petitemaison.catalogue.model.Produit;
import com.petitemaison.catalogue.repository.ImageProduitRepository;
import com.petitemaison.catalogue.repository.ProduitRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class ProduitService {

    public static final int TAILLE_PAR_DEFAUT = 20;
    public static final int TAILLE_MAX = 50;

    private final ProduitRepository produits;
    private final ImageProduitRepository images;
    private final TraitementImage traitement;
    private final Clock horloge;

    public ProduitService(ProduitRepository produits, ImageProduitRepository images, TraitementImage traitement,
                          Clock horloge) {
        this.produits = produits;
        this.images = images;
        this.traitement = traitement;
        this.horloge = horloge;
    }

    /** CA6.1 et CA6.2 : les plus récents d'abord, filtre facultatif. */
    @Transactional(readOnly = true)
    public PageResponse<ProduitResponse> lister(Categorie categorie, int page, int taille) {
        PageRequest demande = PageRequest.of(Math.max(page, 0), Math.clamp(taille, 1, TAILLE_MAX));
        Page<Produit> resultat = categorie == null
                ? produits.findAllByOrderByDateCreationDesc(demande)
                : produits.findByCategorieOrderByDateCreationDesc(categorie, demande);
        return new PageResponse<>(resultat.map(ProduitResponse::depuis).getContent(), resultat.getNumber(),
                resultat.getSize(), resultat.getTotalElements(), resultat.getTotalPages());
    }

    /** CA6.3 */
    @Transactional(readOnly = true)
    public ProduitResponse consulter(UUID id) {
        return ProduitResponse.depuis(trouver(id));
    }

    /** CA7.1 */
    @Transactional
    public ProduitResponse creer(ProduitRequest demande) {
        Produit produit = Produit.creer(demande.nom().strip(), demande.description().strip(), demande.categorie(),
                demande.prixCentimes(), demande.stock(), demande.exclusif(), demande.limiteParClient(),
                maintenant());
        return ProduitResponse.depuis(produits.save(produit));
    }

    /** CA7.3 */
    @Transactional
    public ProduitResponse reglerStock(UUID id, int stock) {
        Produit produit = trouver(id);
        produit.reglerStock(stock);
        return ProduitResponse.depuis(produit);
    }

    /**
     * CA7.4 : l'image est traitée (vérifiée, redressée, réduite, réencodée) avant d'être stockée.
     * Elle reçoit un nouvel identifiant, et l'ancienne est supprimée dans la même transaction.
     */
    @Transactional
    public ProduitResponse changerImage(UUID id, byte[] fichier) {
        Produit produit = trouver(id);
        ImageTraitee traitee = traitement.traiter(fichier);
        ImageProduit nouvelle = images.save(new ImageProduit(traitee.typeContenu(), traitee.contenu(), maintenant()));
        UUID ancienne = produit.getImageId();
        produit.changerImage(nouvelle.getId());
        produits.flush();
        if (ancienne != null) {
            images.deleteById(ancienne);
        }
        return ProduitResponse.depuis(produit);
    }

    /** CA6.4 */
    @Transactional(readOnly = true)
    public ImageProduit image(UUID imageId) {
        return images.findById(imageId).orElseThrow(() -> new ProduitIntrouvableException("Image", imageId));
    }

    private Produit trouver(UUID id) {
        return produits.findById(id).orElseThrow(() -> new ProduitIntrouvableException("Produit", id));
    }

    private Instant maintenant() {
        return Instant.now(horloge);
    }
}
